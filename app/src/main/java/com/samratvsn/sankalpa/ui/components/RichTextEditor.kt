package com.samratvsn.sankalpa.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

enum class RichFormat { BOLD, ITALIC, UNDERLINE, STRIKE }

fun applyInlineFormat(value: TextFieldValue, format: RichFormat): TextFieldValue {
    val marker = when (format) {
        RichFormat.BOLD -> "**"
        RichFormat.ITALIC -> "*"
        RichFormat.UNDERLINE -> "__"
        RichFormat.STRIKE -> "~~"
    }
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(0, text.length)
    val selected = text.substring(start, end)

    val alreadyWrapped = start >= marker.length &&
        end + marker.length <= text.length &&
        text.substring(start - marker.length, start) == marker &&
        text.substring(end, end + marker.length) == marker

    if (alreadyWrapped) {
        val newText = text
            .removeRange(end, end + marker.length)
            .removeRange(start - marker.length, start)
        return value.copy(
            text = newText,
            selection = TextRange(start - marker.length, end - marker.length),
        )
    }

    val newText = text.replaceRange(start, end, marker + selected + marker)
    val newStart = start + marker.length
    val newEnd = newStart + selected.length
    return value.copy(
        text = newText,
        selection = if (selected.isEmpty()) TextRange(newStart, newStart) else TextRange(newStart, newEnd),
    )
}

fun applyHeadingFormat(value: TextFieldValue): TextFieldValue {
    val text = value.text
    val cursor = value.selection.min.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let {
        if (it == -1) 0 else it + 1
    }
    return if (text.startsWith("# ", lineStart)) {
        value.copy(
            text = text.removeRange(lineStart, lineStart + 2),
            selection = TextRange((cursor - 2).coerceAtLeast(lineStart)),
        )
    } else {
        value.copy(
            text = text.substring(0, lineStart) + "# " + text.substring(lineStart),
            selection = TextRange(cursor + 2),
        )
    }
}

@Composable
fun RichTextToolbar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ToolbarButton(
                label = "B",
                description = "Bold",
                labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            ) { onValueChange(applyInlineFormat(value, RichFormat.BOLD)) }
            ToolbarButton(
                label = "I",
                description = "Italic",
                labelStyle = MaterialTheme.typography.labelLarge.copy(fontStyle = FontStyle.Italic),
            ) { onValueChange(applyInlineFormat(value, RichFormat.ITALIC)) }
            ToolbarButton(
                label = "U",
                description = "Underline",
                labelStyle = MaterialTheme.typography.labelLarge.copy(textDecoration = TextDecoration.Underline),
            ) { onValueChange(applyInlineFormat(value, RichFormat.UNDERLINE)) }
            ToolbarButton(
                label = "H",
                description = "Heading",
                labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            ) { onValueChange(applyHeadingFormat(value)) }
        }
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    description: String,
    labelStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun RichTextEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 8,
) {
    androidx.compose.foundation.layout.Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp),
            placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.15f),
            minLines = minLines,
            shape = RoundedCornerShape(14.dp),
        )
    }
}
