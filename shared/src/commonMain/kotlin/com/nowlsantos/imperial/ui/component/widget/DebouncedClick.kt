package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.nowlsantos.imperial.platform.currentTimeMillis

private class ClickTimestampHolder(var lastClickMs: Long = 0L)

/**
 * ADVANCED DEBOUNCED CLICK MODIFIER (AGENTS.MD Compliant)
 * Extension modifier that suppresses rapid double-tapping, adversarial mashing,
 * and accidental multi-clicks while fully retaining standard clickable capabilities
 * (ripples, accessibility semantics, interaction source, indication, role).
 */
@Composable
fun Modifier.debouncedClick(
    debounceTimeMs: Long = 100L,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
    indication: Indication? = LocalIndication.current,
    onClick: () -> Unit
): Modifier {
    val timestampHolder = remember { ClickTimestampHolder() }
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }

    return this.clickable(
        interactionSource = resolvedInteractionSource,
        indication = indication,
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = role
    ) {
        val currentTime = currentTimeMillis()
        if (currentTime - timestampHolder.lastClickMs >= debounceTimeMs) {
            timestampHolder.lastClickMs = currentTime
            onClick()
        }
    }
}
