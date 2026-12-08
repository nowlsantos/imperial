package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.platform.exitPlatformApp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.exit_dialog_cancel
import com.nowlsantos.imperial.resources.exit_dialog_confirm
import com.nowlsantos.imperial.resources.exit_dialog_message
import com.nowlsantos.imperial.resources.exit_dialog_title
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import org.jetbrains.compose.resources.stringResource

@Composable
fun ShowExitDialog(
    onDismiss: () -> Unit
) {
    val colors = ImperialTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.modalBackground,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = stringResource(Res.string.exit_dialog_title),
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = colors.accentGoldBright
            )
        },
        text = {
            Text(
                text = stringResource(Res.string.exit_dialog_message),
                fontSize = 18.sp,
                color = colors.textPrimary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    exitPlatformApp()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGoldBright,
                    contentColor = colors.onAccentGold
                )
            ) {
                Text(stringResource(Res.string.exit_dialog_confirm))
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentGoldBright,
                    contentColor = colors.onAccentGold
                )
            ) {
                Text(stringResource(Res.string.exit_dialog_cancel))
            }
        }
    )
}
