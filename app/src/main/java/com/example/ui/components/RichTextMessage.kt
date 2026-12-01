package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
private val RICH_TAG_TOKEN_REGEX = Regex(
    """\[(/?)(b|i|u|s|color)(?:=(#[0-9A-Fa-f]{6}))?\]""",
    RegexOption.IGNORE_CASE
)

data class RichTextColorSwatch(
    val label: String,
    val hex: String,
    val color: Color
)

val RichTextColorPalette = listOf(
    RichTextColorSwatch("Red", "#EF4444", Color(0xFFEF4444)),
    RichTextColorSwatch("Orange", "#F97316", Color(0xFFF97316)),
    RichTextColorSwatch("Gold", "#EAB308", Color(0xFFEAB308)),
    RichTextColorSwatch("Green", "#22C55E", Color(0xFF22C55E)),
    RichTextColorSwatch("Teal", "#14B8A6", Color(0xFF14B8A6)),
    RichTextColorSwatch("Blue", "#1D9BF0", Color(0xFF1D9BF0)),
    RichTextColorSwatch("Indigo", "#6366F1", Color(0xFF6366F1)),
    RichTextColorSwatch("Purple", "#A855F7", Color(0xFFA855F7)),
    RichTextColorSwatch("Pink", "#EC4899", Color(0xFFEC4899))
)

/**
 * Safely parses UChat privileged rich-text tags ([b], [i], [u], [s], [color=#RRGGBB])
 * into a native Jetpack Compose [AnnotatedString].
 * Supports nested styles (e.g. bold + italic + underline + strikethrough + custom color).
 * Never executes arbitrary markup or HTML; invalid tags render safely as plain text.
 */
fun parseRichMessageAnnotatedString(raw: String): AnnotatedString {
    if (raw.isEmpty() || !raw.contains('[')) return AnnotatedString(raw)

    var boldDepth = 0
    var italicDepth = 0
    var underlineDepth = 0
    var strikeDepth = 0
    val colorStack = ArrayDeque<Color>()

    fun currentSpanStyle(): SpanStyle {
        val decorations = mutableListOf<TextDecoration>()
        if (underlineDepth > 0) decorations.add(TextDecoration.Underline)
        if (strikeDepth > 0) decorations.add(TextDecoration.LineThrough)
        val decoration = when (decorations.size) {
            0 -> null
            1 -> decorations[0]
            else -> TextDecoration.combine(decorations)
        }
        return SpanStyle(
            fontWeight = if (boldDepth > 0) FontWeight.Bold else null,
            fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
            textDecoration = decoration,
            color = colorStack.lastOrNull() ?: Color.Unspecified
        )
    }

    return buildAnnotatedString {
        var cursor = 0
        for (match in RICH_TAG_TOKEN_REGEX.findAll(raw)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (start > cursor) {
                val segment = raw.substring(cursor, start)
                val style = currentSpanStyle()
                if (style != SpanStyle()) {
                    pushStyle(style)
                    append(segment)
                    pop()
                } else {
                    append(segment)
                }
            }

            val isClosing = match.groupValues[1] == "/"
            val tag = match.groupValues[2].lowercase()
            val colorArg = match.groupValues[3]

            when (tag) {
                "b" -> if (isClosing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth++
                "i" -> if (isClosing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth++
                "u" -> if (isClosing) underlineDepth = (underlineDepth - 1).coerceAtLeast(0) else underlineDepth++
                "s" -> if (isClosing) strikeDepth = (strikeDepth - 1).coerceAtLeast(0) else strikeDepth++
                "color" -> {
                    if (isClosing) {
                        if (colorStack.isNotEmpty()) colorStack.removeLast()
                    } else if (HEX_COLOR_REGEX.matches(colorArg)) {
                        runCatching {
                            Color(android.graphics.Color.parseColor(colorArg))
                        }.getOrNull()?.let { parsed ->
                            colorStack.addLast(parsed)
                        }
                    }
                }
            }
            cursor = end
        }
        if (cursor < raw.length) {
            val tail = raw.substring(cursor)
            val style = currentSpanStyle()
            if (style != SpanStyle()) {
                pushStyle(style)
                append(tail)
                pop()
            } else {
                append(tail)
            }
        }
    }
}

/**
 * Strips rich formatting tags for clean single-line previews (chat list, reply quotes, notifications).
 */
fun stripRichFormatting(raw: String): String {
    if (raw.isEmpty() || !raw.contains('[')) return raw
    return RICH_TAG_TOKEN_REGEX.replace(raw, "")
}

/**
 * Wraps the user's currently selected text inside [openTag]...[closeTag].
 * If no text is selected, inserts the tag pair at the cursor and places the cursor between them.
 */
fun applyRichTagToSelection(
    value: TextFieldValue,
    openTag: String,
    closeTag: String
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)

    if (start == end) {
        val inserted = text.substring(0, start) + openTag + closeTag + text.substring(end)
        val newCursor = (start + openTag.length).coerceAtMost(inserted.length)
        return TextFieldValue(
            text = inserted.take(4000),
            selection = TextRange(newCursor.coerceAtMost(4000))
        )
    }

    val selected = text.substring(start, end)
    // Toggle off if already wrapped with the exact same tags
    if (selected.startsWith(openTag) && selected.endsWith(closeTag) && selected.length >= openTag.length + closeTag.length) {
        val unwrapped = selected.removePrefix(openTag).removeSuffix(closeTag)
        val nextText = text.substring(0, start) + unwrapped + text.substring(end)
        return TextFieldValue(
            text = nextText,
            selection = TextRange(start, start + unwrapped.length)
        )
    }

    val wrapped = openTag + selected + closeTag
    val nextText = (text.substring(0, start) + wrapped + text.substring(end)).take(4000)
    val newEnd = (start + wrapped.length).coerceAtMost(nextText.length)
    return TextFieldValue(
        text = nextText,
        selection = TextRange(start.coerceAtMost(newEnd), newEnd)
    )
}

/**
 * Rich text formatting toolbar exclusively shown to UChat Admin and Affiliate accounts.
 * Supports Bold, Italic, Underline, Strikethrough, and Text Color on selected text (or at cursor),
 * plus a live styled preview when tags are present in the composer.
 */
@Composable
fun RichTextFormattingToolbar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    var showColorPalette by remember { mutableStateOf(false) }
    val hasSelection = !value.selection.collapsed
    val hasRichTags = remember(value.text) { RICH_TAG_TOKEN_REGEX.containsMatchIn(value.text) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("rich_text_formatting_toolbar")
    ) {
        if (hasRichTags) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preview:",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = OfficialVerifiedBlue
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = parseRichMessageAnnotatedString(value.text),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FormatActionChip(
                icon = Icons.Filled.FormatBold,
                label = "Bold",
                highlighted = hasSelection,
                testTag = "format_bold_btn",
                onClick = { onValueChange(applyRichTagToSelection(value, "[b]", "[/b]")) }
            )
            FormatActionChip(
                icon = Icons.Filled.FormatItalic,
                label = "Italic",
                highlighted = hasSelection,
                testTag = "format_italic_btn",
                onClick = { onValueChange(applyRichTagToSelection(value, "[i]", "[/i]")) }
            )
            FormatActionChip(
                icon = Icons.Filled.FormatUnderlined,
                label = "Underline",
                highlighted = hasSelection,
                testTag = "format_underline_btn",
                onClick = { onValueChange(applyRichTagToSelection(value, "[u]", "[/u]")) }
            )
            FormatActionChip(
                icon = Icons.Filled.FormatStrikethrough,
                label = "Strike",
                highlighted = hasSelection,
                testTag = "format_strike_btn",
                onClick = { onValueChange(applyRichTagToSelection(value, "[s]", "[/s]")) }
            )
            FormatActionChip(
                icon = Icons.Filled.Palette,
                label = "Color",
                highlighted = showColorPalette,
                testTag = "format_color_btn",
                onClick = { showColorPalette = !showColorPalette }
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = if (hasSelection) "Selected text ready" else "Select text to format",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasSelection) OfficialVerifiedBlue else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = showColorPalette) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RichTextColorPalette.forEach { swatch ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(swatch.color)
                            .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                            .clickable {
                                onValueChange(
                                    applyRichTagToSelection(
                                        value = value,
                                        openTag = "[color=${swatch.hex}]",
                                        closeTag = "[/color]"
                                    )
                                )
                                showColorPalette = false
                            }
                            .testTag("format_color_${swatch.label.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun FormatActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (highlighted) {
            OfficialVerifiedBlue.copy(alpha = 0.18f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .height(34.dp)
            .border(
                1.dp,
                if (highlighted) OfficialVerifiedBlue.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                RoundedCornerShape(10.dp)
            )
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) OfficialVerifiedBlue else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
