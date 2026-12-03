package com.nowlsantos.imperial.utils

import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.main_background
import com.nowlsantos.imperial.resources.top_language_icon
import com.nowlsantos.imperial.resources.top_message_icon
import com.nowlsantos.imperial.resources.top_myorders_icon
import com.nowlsantos.imperial.resources.top_penchat_icon
import org.jetbrains.compose.resources.DrawableResource

val drawableMap: Map<String, DrawableResource> = mapOf(
    "background_main" to Res.drawable.main_background,
    "language" to Res.drawable.top_language_icon,
    "my_orders" to Res.drawable.top_myorders_icon,
    "message" to Res.drawable.top_message_icon,
    "penchat" to Res.drawable.top_penchat_icon
)

fun getDrawableId(drawableName: String): DrawableResource? {
    return drawableMap[drawableName]
}
