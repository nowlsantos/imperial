package com.nowlsantos.imperial.speech.live

import com.nowlsantos.imperial.speech.config.GeminiToolDeclarations
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GeminiLiveProtocolTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun buildSetupMessage_targetsGeminiLive1_setsEnGbSpeechConfig_andOmitsLegacyThinkingFields() {
        val raw = GeminiLiveProtocol.buildSetupMessage(
            GeminiLiveModelConfig(
                systemInstruction = "You are Aris.",
                tools = GeminiToolDeclarations.ALL_DECLARATIONS
            )
        )

        val setup = json.parseToJsonElement(raw).jsonObject["setup"]!!.jsonObject
        assertEquals("models/gemini-live-1", setup["model"]!!.jsonPrimitive.content)

        val genConfig = setup["generationConfig"]!!.jsonObject
        assertFalse(genConfig.containsKey("thinkingConfig"))
        assertFalse(setup.containsKey("proactivity"))
        assertFalse(setup.containsKey("enable_affective_dialog"))
        assertEquals("AUDIO", genConfig["responseModalities"]!!.jsonArray[0].jsonPrimitive.content)

        val speechConfig = genConfig["speechConfig"]!!.jsonObject
        val voiceName = speechConfig["voiceConfig"]!!.jsonObject["prebuiltVoiceConfig"]!!
            .jsonObject["voiceName"]!!.jsonPrimitive.content
        assertEquals("Puck", voiceName)
        assertEquals("en-GB", speechConfig["languageCode"]!!.jsonPrimitive.content)

        val declarations = setup["tools"]!!.jsonArray[0].jsonObject["functionDeclarations"]!!.jsonArray
        assertEquals(GeminiToolDeclarations.ALL_DECLARATIONS.size, declarations.size)
    }

    @Test
    fun buildRealtimeAudioMessage_usesRealtimeInputAudioField() {
        val pcm = byteArrayOf(1, 2, 3, 4, 5, 6)
        val raw = GeminiLiveProtocol.buildRealtimeAudioMessage(pcm)
        val realtimeInput = json.parseToJsonElement(raw).jsonObject["realtimeInput"]!!.jsonObject

        assertFalse(realtimeInput.containsKey("mediaChunks"))
        val audio = realtimeInput["audio"]!!.jsonObject
        assertEquals("audio/pcm;rate=16000", audio["mimeType"]!!.jsonPrimitive.content)
        assertEquals(Base64.encode(pcm), audio["data"]!!.jsonPrimitive.content)
    }

    @Test
    fun buildClientTextMessage_respectsTurnCompleteFlag() {
        val silentUpdate = GeminiLiveProtocol.buildClientTextMessage("Screen changed", turnComplete = false)
        val silentObj = json.parseToJsonElement(silentUpdate).jsonObject["clientContent"]!!.jsonObject
        assertFalse(silentObj["turnComplete"]!!.jsonPrimitive.boolean)

        val greeting = GeminiLiveProtocol.buildClientTextMessage("Greet", turnComplete = true)
        val greetingObj = json.parseToJsonElement(greeting).jsonObject["clientContent"]!!.jsonObject
        assertTrue(greetingObj["turnComplete"]!!.jsonPrimitive.boolean)
    }

    @Test
    fun buildToolResponseMessage_preservesCallIdAndResult() {
        val raw = GeminiLiveProtocol.buildToolResponseMessage(
            listOf(LiveFunctionResponse(id = "call_42", name = "navigate_to", result = "Navigated to Spa"))
        )
        val responses = json.parseToJsonElement(raw).jsonObject["toolResponse"]!!.jsonObject["functionResponses"]!!.jsonArray
        assertEquals(1, responses.size)
        val first = responses[0].jsonObject
        assertEquals("call_42", first["id"]!!.jsonPrimitive.content)
        assertEquals("navigate_to", first["name"]!!.jsonPrimitive.content)
        assertEquals("Navigated to Spa", first["response"]!!.jsonObject["result"]!!.jsonPrimitive.content)
    }

    @Test
    fun parseServerEvent_handlesSetupComplete_Audio_ToolCall_andGoAway() {
        assertTrue(GeminiLiveProtocol.parseServerEvent("""{"setupComplete":{}}""") is LiveServerEvent.SetupComplete)

        val pcm = byteArrayOf(10, 20, 30, 40)
        val b64 = Base64.encode(pcm)
        val audioEvent = GeminiLiveProtocol.parseServerEvent(
            """
            {
              "serverContent": {
                "modelTurn": {
                  "parts": [
                    {"inlineData": {"mimeType": "audio/pcm;rate=24000", "data": "$b64"}}
                  ]
                },
                "turnComplete": true
              }
            }
            """.trimIndent()
        ) as LiveServerEvent.ServerContent
        assertEquals(1, audioEvent.audioChunks.size)
        assertContentEquals(pcm, audioEvent.audioChunks[0])
        assertTrue(audioEvent.turnComplete)
        assertFalse(audioEvent.interrupted)

        val toolEvent = GeminiLiveProtocol.parseServerEvent(
            """
            {
              "toolCall": {
                "functionCalls": [
                  {"id": "fc_1", "name": "navigate_to", "args": {"target": "Spa and Wellness"}}
                ]
              }
            }
            """.trimIndent()
        ) as LiveServerEvent.ToolCall
        assertEquals(1, toolEvent.functionCalls.size)
        assertEquals("fc_1", toolEvent.functionCalls[0].id)
        assertEquals("navigate_to", toolEvent.functionCalls[0].name)
        assertEquals("Spa and Wellness", toolEvent.functionCalls[0].args["target"]!!.jsonPrimitive.content)

        val goAwayEvent = GeminiLiveProtocol.parseServerEvent("""{"goAway":{"timeLeft":"10s"}}""") as LiveServerEvent.GoAway
        assertNotNull(goAwayEvent)
        assertEquals("10s", goAwayEvent.timeLeft)
    }

    @Test
    fun buildSetupMessage_includesSessionResumptionCompressionAndBargeInVad() {
        val freshRaw = GeminiLiveProtocol.buildSetupMessage(
            GeminiLiveModelConfig(systemInstruction = "You are Aris.")
        )
        val freshSetup = json.parseToJsonElement(freshRaw).jsonObject["setup"]!!.jsonObject
        val freshResumption = freshSetup["sessionResumption"]!!.jsonObject
        assertFalse(freshResumption.containsKey("handle"))
        assertTrue(freshSetup["contextWindowCompression"]!!.jsonObject.containsKey("slidingWindow"))

        val realtimeConfig = freshSetup["realtimeInputConfig"]!!.jsonObject
        assertEquals("START_OF_ACTIVITY_INTERRUPTS", realtimeConfig["activityHandling"]!!.jsonPrimitive.content)
        val vad = realtimeConfig["automaticActivityDetection"]!!.jsonObject
        assertFalse(vad["disabled"]!!.jsonPrimitive.boolean)
        assertEquals("START_SENSITIVITY_LOW", vad["startOfSpeechSensitivity"]!!.jsonPrimitive.content)
        assertEquals("END_SENSITIVITY_HIGH", vad["endOfSpeechSensitivity"]!!.jsonPrimitive.content)

        val resumedRaw = GeminiLiveProtocol.buildSetupMessage(
            GeminiLiveModelConfig(
                systemInstruction = "You are Aris.",
                sessionResumptionHandle = "handle_abc_123"
            )
        )
        val resumedSetup = json.parseToJsonElement(resumedRaw).jsonObject["setup"]!!.jsonObject
        assertEquals(
            "handle_abc_123",
            resumedSetup["sessionResumption"]!!.jsonObject["handle"]!!.jsonPrimitive.content
        )
    }

    @Test
    fun parseServerEvent_handlesSessionResumptionUpdate() {
        val resumableEvent = GeminiLiveProtocol.parseServerEvent(
            """{"sessionResumptionUpdate":{"newHandle":"tok_xyz_99","resumable":true}}"""
        ) as LiveServerEvent.SessionResumptionUpdate
        assertTrue(resumableEvent.resumable)
        assertEquals("tok_xyz_99", resumableEvent.newHandle)

        val nonResumableEvent = GeminiLiveProtocol.parseServerEvent(
            """{"sessionResumptionUpdate":{"resumable":false}}"""
        ) as LiveServerEvent.SessionResumptionUpdate
        assertFalse(nonResumableEvent.resumable)
        assertEquals(null, nonResumableEvent.newHandle)
    }
}
