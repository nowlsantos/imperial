package com.nowlsantos.imperial

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.RedPen
import com.nowlsantos.imperial.ui.theme.sfTypography
import java.security.MessageDigest

private const val DIST_PREFS_NAME = "imperial_dist_gate"
private const val KEY_UNLOCK_TOKEN = "unlock_token"

private fun sha256Hex(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}

private fun expectedUnlockToken(): String =
    sha256Hex("${BuildConfig.VERSION_CODE}:${BuildConfig.DIST_PASSCODE_HASH}")

internal fun isBuildExpired(nowMillis: Long = System.currentTimeMillis()): Boolean {
    val expiry = BuildConfig.DIST_EXPIRATION_EPOCH_MS
    return expiry > 0L && nowMillis > expiry
}

private fun isPasscodeRequired(): Boolean = BuildConfig.DIST_PASSCODE_HASH.isNotEmpty()

private fun isPasscodeUnlocked(context: Context): Boolean {
    if (!isPasscodeRequired()) return true
    val saved = context.getSharedPreferences(DIST_PREFS_NAME, Context.MODE_PRIVATE)
        .getString(KEY_UNLOCK_TOKEN, null)
    return saved == expectedUnlockToken()
}

private fun markPasscodeUnlocked(context: Context) {
    context.getSharedPreferences(DIST_PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_UNLOCK_TOKEN, expectedUnlockToken())
        .apply()
}

internal fun isDistributionAuthorized(context: Context): Boolean =
    !isBuildExpired() && isPasscodeUnlocked(context)

@Composable
fun DistributionGate(
    resumeTick: Int,
    onUnlocked: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val expired = remember(resumeTick) { isBuildExpired() }
    var unlocked by remember { mutableStateOf(isPasscodeUnlocked(context)) }

    if (!expired && unlocked) {
        LaunchedEffect(Unit) {
            onUnlocked()
        }
        content()
        return
    }

    val colors = ImperialTheme.colors
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var passcodeInput by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val tryUnlock = {
        if (sha256Hex(passcodeInput.trim()) == BuildConfig.DIST_PASSCODE_HASH) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            markPasscodeUnlocked(context)
            showError = false
            unlocked = true
        } else {
            showError = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            shape = RoundedCornerShape(20.dp),
            color = colors.cardSurface,
            border = BorderStroke(1.dp, colors.accentGoldBright.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.dist_brand_title),
                    color = colors.accentGold,
                    fontFamily = sfTypography.titleMedium.fontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 18.sp,
                    letterSpacing = 2.5.sp,
                    textAlign = TextAlign.Center
                )

                if (expired) {
                    Text(
                        text = stringResource(R.string.dist_gate_expired_title),
                        style = sfTypography.titleLarge,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (BuildConfig.DIST_EXPIRATION_LABEL.isNotEmpty()) {
                            stringResource(R.string.dist_gate_expired_body, BuildConfig.DIST_EXPIRATION_LABEL)
                        } else {
                            stringResource(R.string.dist_gate_expired_body_no_date)
                        },
                        style = sfTypography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Text(
                        text = stringResource(R.string.dist_gate_title),
                        style = sfTypography.titleLarge,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.dist_gate_subtitle),
                        style = sfTypography.bodyMedium,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = passcodeInput,
                        onValueChange = {
                            passcodeInput = it
                            if (showError) showError = false
                        },
                        label = { Text(stringResource(R.string.dist_gate_passcode_label)) },
                        singleLine = true,
                        isError = showError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { tryUnlock() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accentGoldBright,
                            unfocusedBorderColor = colors.borderSubtle,
                            focusedLabelColor = colors.accentGoldBright,
                            unfocusedLabelColor = colors.textSecondary,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.accentGoldBright
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (showError) {
                        Text(
                            text = stringResource(R.string.dist_gate_invalid_passcode),
                            style = sfTypography.bodySmall,
                            color = RedPen,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = { tryUnlock() },
                        enabled = passcodeInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentGoldBright,
                            disabledContainerColor = colors.controlSurfaceInactive
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.dist_gate_unlock),
                            style = sfTypography.titleSmall,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (passcodeInput.isNotBlank()) colors.onAccentGold else colors.textMuted
                        )
                    }
                }
            }
        }
    }
}
