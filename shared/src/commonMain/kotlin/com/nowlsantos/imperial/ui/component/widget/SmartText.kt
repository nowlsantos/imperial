package com.nowlsantos.imperial.ui.component.widget

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowlsantos.imperial.resources.Res
import com.nowlsantos.imperial.resources.smart_text_bullet
import com.nowlsantos.imperial.resources.smart_text_numbered_format
import com.nowlsantos.imperial.ui.theme.ImperialTheme
import com.nowlsantos.imperial.ui.theme.sfTypography
import org.jetbrains.compose.resources.stringResource

private sealed interface SmartTextLine {
    data class Plain(val body: String) : SmartTextLine
    data class Bullet(val body: String) : SmartTextLine
    data class Numbered(val indexText: String, val body: String) : SmartTextLine
}

private fun parseSmartTextLines(text: String): List<SmartTextLine> {
    if (text.isEmpty()) return emptyList()
    val rawLines = text.split('\n')
    return ArrayList<SmartTextLine>(rawLines.size).apply {
        for (rawLine in rawLines) {
            val trimmed = rawLine.trim()
            val first = trimmed.firstOrNull()
            when {
                first == '-' || first == '*' || first == '•' -> {
                    add(SmartTextLine.Bullet(trimmed.substring(1).trim()))
                }
                first != null && first.isDigit() && (trimmed.getOrNull(1) == '.' || trimmed.getOrNull(1) == ')') -> {
                    add(
                        SmartTextLine.Numbered(
                            indexText = first.toString(),
                            body = trimmed.substring(2).trim()
                        )
                    )
                }
                else -> add(SmartTextLine.Plain(trimmed))
            }
        }
    }
}

/**
 * ELITE FORMATTER: Detects lists and applies high-end typography
 */
@Composable
fun SmartText(
    text: String,
    color: Color = ImperialTheme.colors.textPrimary,
    bodyStyle: TextStyle = sfTypography.titleMedium,
    listStyle: TextStyle = sfTypography.labelLarge
) {
    val parsedLines = remember(text) { parseSmartTextLines(text) }
    val bulletColor = ImperialTheme.colors.accentGoldBright
    val bulletSymbol = stringResource(Res.string.smart_text_bullet)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (line in parsedLines) {
            when (line) {
                is SmartTextLine.Bullet -> {
                    Row(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = bulletSymbol,
                            color = bulletColor,
                            style = listStyle,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = line.body,
                            color = color,
                            style = listStyle
                        )
                    }
                }

                is SmartTextLine.Numbered -> {
                    Row(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = stringResource(Res.string.smart_text_numbered_format, line.indexText),
                            color = bulletColor,
                            style = listStyle,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = line.body,
                            color = color,
                            style = listStyle
                        )
                    }
                }

                is SmartTextLine.Plain -> {
                    Text(
                        text = line.body,
                        color = color,
                        style = bodyStyle,
                        maxLines = Int.MAX_VALUE
                    )
                }
            }
        }
    }
}
