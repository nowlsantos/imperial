package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.nowlsantos.imperial.platform.exitPlatformApp
import com.nowlsantos.imperial.ui.theme.DarkPen
import com.nowlsantos.imperial.ui.theme.GoldPen

@Composable
fun ShowExitDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.onPrimary,
        textContentColor = MaterialTheme.colorScheme.onBackground,
        title = {
            Text(
                text = "Exit Imperial?",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        },
        text = {
            Text(
                text = "Are you sure you want to close the app?",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    exitPlatformApp()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPen,
                    contentColor = DarkPen
                )
            ) {
                Text("Exit")
            }
        },
        dismissButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldPen,
                    contentColor = DarkPen
                )
            ) {
                Text("Cancel")
            }
        }
    )
}
