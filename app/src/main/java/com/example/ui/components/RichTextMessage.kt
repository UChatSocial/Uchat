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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
private val RICH_TAG_TOKEN_REGEX = Regex(
    """\[(/?)(b|i|u|s|color)(?:=(#[0-9A-Fa-f]{6}))?\]""",
    RegexOption.IGNORE_CASE
)
private val EMPTY_RICH_TAG_PAIR_REGEX = Regex(
    """\[(b|i|u|s)\]\s*\[/\1\]|\[color=#[0-9A-Fa-f]{6}\]\s*\[/color\]""",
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

private fun buildRichSpanStyle(
    boldDepth: Int,
    italicDepth: Int,
    underlineDepth: Int,
    strikeDepth: Int,
    colorStack: ArrayDeque<Color>
): SpanStyle {
    val decorations = mutableListOf<TextDecoration>()
    if (underlineDepth > 0) decorations.add(TextDecoration.Underline)
    if (strikeDepth > 0) decorations.add(TextDecoration.LineThrough)
    val decoration = when (decorations.size) {
        0 -> null
        1 -> decorations[0]
        else -> TextDecoration.combine(decorations)
    }
    return SpanStyle(
        // Use system SansSerif when bold so true Bold glyphs always render on every Android device
        fontFamily = if (boldDepth > 0) FontFamily.SansSerif else null,
        fontWeight = if (boldDepth > 0) FontWeight.Bold else null,
        fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
        textDecoration = decoration,
        color = colorStack.lastOrNull() ?: Color.Unspecified
    )
}

/**
 * Safely parses UChat privileged rich-text tags ([b], [i], [u], [s], [color=#RRGGBB])
 * into a native Jetpack Compose [AnnotatedString].
 * Supports nested styles (e.g. bold + italic + underline + strikethrough + custom color).
 */
fun parseRichMessageAnnotatedString(raw: String): AnnotatedString {
    if (raw.isEmpty() || !raw.contains('[')) return AnnotatedString(raw)

    var boldDepth = 0
    var italicDepth = 0
    var underlineDepth = 0
    var strikeDepth = 0
    val colorStack = ArrayDeque<Color>()

    return buildAnnotatedString {
        var cursor = 0
        for (match in RICH_TAG_TOKEN_REGEX.findAll(raw)) {
            val start = match.range.first
            val end = match.range.last + 1
            if (start > cursor) {
                val segment = raw.substring(cursor, start)
                val style = buildRichSpanStyle(boldDepth, italicDepth, underlineDepth, strikeDepth, colorStack)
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
            val style = buildRichSpanStyle(boldDepth, italicDepth, underlineDepth, strikeDepth, colorStack)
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
 * Live WYSIWYG [VisualTransformation] that hides raw formatting codes ([b], [/b], [i], [u], [s],
 * [color=#RRGGBB], [/color]) and renders all styles directly inside the input box.
 */
object RichTextVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || !raw.contains('[')) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val matches = RICH_TAG_TOKEN_REGEX.findAll(raw).toList()
        if (matches.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val origToTrans = IntArray(raw.length + 1)
        val transToOrigList = ArrayList<Int>(raw.length + 1)

        var boldDepth = 0
        var italicDepth = 0
        var underlineDepth = 0
        var strikeDepth = 0
        val colorStack = ArrayDeque<Color>()

        var visLen = 0
        var rawCursor = 0

        val transformed = buildAnnotatedString {
            for (idx in matches.indices) {
                val match = matches[idx]
                val tagStart = match.range.first
                val tagEnd = match.range.last + 1

                if (tagStart > rawCursor) {
                    val segment = raw.substring(rawCursor, tagStart)
                    val style = buildRichSpanStyle(boldDepth, italicDepth, underlineDepth, strikeDepth, colorStack)
                    for (i in rawCursor until tagStart) {
                        origToTrans[i] = visLen
                        transToOrigList.add(i)
                        visLen++
                    }
                    if (style != SpanStyle()) {
                        pushStyle(style)
                        append(segment)
                        pop()
                    } else {
                        append(segment)
                    }
                }

                // Tag characters themselves are invisible (collapsed to current visLen)
                for (i in tagStart until tagEnd) {
                    origToTrans[i] = visLen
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
                            runCatching { Color(android.graphics.Color.parseColor(colorArg)) }
                                .getOrNull()
                                ?.let { colorStack.addLast(it) }
                        }
                    }
                }
                rawCursor = tagEnd
            }

            if (rawCursor < raw.length) {
                val tail = raw.substring(rawCursor)
                val style = buildRichSpanStyle(boldDepth, italicDepth, underlineDepth, strikeDepth, colorStack)
                for (i in rawCursor until raw.length) {
                    origToTrans[i] = visLen
                    transToOrigList.add(i)
                    visLen++
                }
                if (style != SpanStyle()) {
                    pushStyle(style)
                    append(tail)
                    pop()
                } else {
                    append(tail)
                }
            }
        }

        origToTrans[raw.length] = visLen
        transToOrigList.add(raw.length)

        // If an empty open+close tag pair (e.g. [b][/b]) sits at a visible position,
        // map that transformed cursor offset directly inside the empty pair so typing is styled live!
        for (i in 0 until matches.lastIndex) {
            val openMatch = matches[i]
            val closeMatch = matches[i + 1]
            val openIsOpening = openMatch.groupValues[1].isEmpty()
            val closeIsClosing = closeMatch.groupValues[1] == "/"
            val sameTag = openMatch.groupValues[2].equals(closeMatch.groupValues[2], ignoreCase = true)
            val openEnd = openMatch.range.last + 1
            val closeStart = closeMatch.range.first
            if (openIsOpening && closeIsClosing && sameTag && openEnd == closeStart) {
                val visPos = origToTrans[openEnd].coerceIn(0, transToOrigList.lastIndex)
                transToOrigList[visPos] = openEnd
            }
        }

        val transToOrig = transToOrigList.toIntArray()
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, raw.length)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrig[offset.coerceIn(0, transToOrig.lastIndex)]
            }
        }

        return TransformedText(transformed, mapping)
    }
}

/**
 * Cleans up orphaned empty formatting tag pairs (e.g. [b][/b]) left behind when a user
 * backspaces or deletes styled text, while preserving newly inserted toolbar tags.
 */
fun cleanupEmptyRichTagsOnDelete(
    previous: TextFieldValue,
    next: TextFieldValue,
    maxLength: Int = 4000
): TextFieldValue {
    val clampedText = if (next.text.length <= maxLength) next.text else next.text.take(maxLength)
    val clamped = if (clampedText.length == next.text.length) {
        next
    } else {
        next.copy(
            text = clampedText,
            selection = TextRange(
                next.selection.start.coerceIn(0, clampedText.length),
                next.selection.end.coerceIn(0, clampedText.length)
            )
        )
    }

    if (clamped.text.length >= previous.text.length || !clamped.text.contains('[')) {
        return clamped
    }

    var text = clamped.text
    var selStart = clamped.selection.start.coerceIn(0, text.length)
    var selEnd = clamped.selection.end.coerceIn(0, text.length)

    while (true) {
        val match = EMPTY_RICH_TAG_PAIR_REGEX.find(text) ?: break
        val rStart = match.range.first
        val rEnd = match.range.last + 1
        val removed = rEnd - rStart
        text = text.removeRange(rStart, rEnd)
        if (selStart > rStart) selStart = (selStart - removed).coerceAtLeast(rStart)
        if (selEnd > rStart) selEnd = (selEnd - removed).coerceAtLeast(rStart)
    }

    return clamped.copy(
        text = text,
        selection = TextRange(
            selStart.coerceIn(0, text.length),
            selEnd.coerceIn(0, text.length)
        )
    )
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
 * If no text is selected, inserts (or toggles off) the tag pair at the cursor so live typing is styled.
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
        // Toggle off if cursor is already sitting inside an empty matching tag pair
        val hasOpenBefore = start >= openTag.length && text.substring(start - openTag.length, start).equals(openTag, ignoreCase = true)
        val hasCloseAfter = start + closeTag.length <= text.length && text.substring(start, start + closeTag.length).equals(closeTag, ignoreCase = true)
        if (hasOpenBefore && hasCloseAfter) {
            val nextText = text.removeRange(start - openTag.length, start + closeTag.length)
            val newCursor = (start - openTag.length).coerceIn(0, nextText.length)
            return TextFieldValue(text = nextText, selection = TextRange(newCursor))
        }

        val inserted = text.substring(0, start) + openTag + closeTag + text.substring(end)
        val newCursor = (start + openTag.length).coerceAtMost(inserted.length)
        return TextFieldValue(
            text = inserted.take(4000),
            selection = TextRange(newCursor.coerceAtMost(4000))
        )
    }

    val selected = text.substring(start, end)
    // Toggle off if selection itself is wrapped OR immediately surrounded by the matching tags
    if (selected.startsWith(openTag, ignoreCase = true) &&
        selected.endsWith(closeTag, ignoreCase = true) &&
        selected.length >= openTag.length + closeTag.length
    ) {
        val unwrapped = selected.substring(openTag.length, selected.length - closeTag.length)
        val nextText = text.substring(0, start) + unwrapped + text.substring(end)
        return TextFieldValue(
            text = nextText,
            selection = TextRange(start, start + unwrapped.length)
        )
    }

    val surroundedBefore = start >= openTag.length && text.substring(start - openTag.length, start).equals(openTag, ignoreCase = true)
    val surroundedAfter = end + closeTag.length <= text.length && text.substring(end, end + closeTag.length).equals(closeTag, ignoreCase = true)
    if (surroundedBefore && surroundedAfter) {
        val nextText = text.substring(0, start - openTag.length) + selected + text.substring(end + closeTag.length)
        val newStart = start - openTag.length
        return TextFieldValue(
            text = nextText,
            selection = TextRange(newStart, newStart + selected.length)
        )
    }

    val wrapped = openTag + selected + closeTag
    val nextText = (text.substring(0, start) + wrapped + text.substring(end)).take(4000)
    val newStart = (start + openTag.length).coerceAtMost(nextText.length)
    val newEnd = (newStart + selected.length).coerceAtMost(nextText.length)
    return TextFieldValue(
        text = nextText,
        selection = TextRange(newStart, newEnd)
    )
}

/**
 * Rich text formatting toolbar shown to UChat Admin, Affiliates, and Channel Owners.
 * Formatting renders live directly inside the input field without any separate preview bar
 * or visible formatting codes.
 */
@Composable
fun RichTextFormattingToolbar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    var showColorPalette by remember { mutableStateOf(false) }
    val hasSelection = !value.selection.collapsed

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("rich_text_formatting_toolbar")
    ) {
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
        }
        Text(
            text = if (hasSelection) "Tap a style above to apply" else "Select text or tap a style to format",
            style = MaterialTheme.typography.labelSmall,
            color = if (hasSelection) OfficialVerifiedBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
        )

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
