package com.example.ui.components

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily

private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
private val SIZE_TAG_ARG_REGEX = Regex("""^\d{1,2}$""")
private val FONT_TAG_ARG_REGEX = Regex("""^[a-z0-9_]{1,24}$""", RegexOption.IGNORE_CASE)
private val RICH_TAG_TOKEN_REGEX = Regex(
    """\[(/?)(b|i|u|s|sup|sub|color|size|font|link)(?:=(#[0-9A-Fa-f]{6}|[^\]\s]+))?\]""",
    RegexOption.IGNORE_CASE
)
private val RICH_OR_SPECIAL_TOKEN_REGEX = Regex(
    """\[(/?)(b|i|u|s|sup|sub|color|size|font|link)(?:=(#[0-9A-Fa-f]{6}|[^\]\s]+))?\]|\[ue:([a-z0-9_]+)\]""",
    RegexOption.IGNORE_CASE
)
private val EMPTY_RICH_TAG_PAIR_REGEX = Regex(
    """\[(b|i|u|s|sup|sub)\]\s*\[/\1\]|\[color=#[0-9A-Fa-f]{6}\]\s*\[/color\]|\[size=\d{1,2}\]\s*\[/size\]|\[font=[a-z0-9_]{1,24}\]\s*\[/font\]|\[link=[^\]\s]+\]\s*\[/link\]""",
    RegexOption.IGNORE_CASE
)

private const val ANNOTATION_LINK_TAG = "UCHAT_LINK"
private const val ANNOTATION_EMAIL_TAG = "UCHAT_EMAIL"

private val AUTO_LINK_REGEX = Regex(
    """(?i)(mailto:[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24})|([a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24})|(https?://[\w\-._~:/?#\[\]@!$&'()*+,;=%]+)|(www\.[\w\-._~:/?#\[\]@!$&'()*+,;=%]+)|((?<![@\w/.\-])(?:[a-z0-9](?:[a-z0-9\-]{0,61}[a-z0-9])?\.)+(?:dev|app|com|org|net|io|co|in|ai|me|xyz|info|biz|site|online|store|shop|blog|tech|pro|cloud|page|pages|live|tv|gg|ly|to|cc|uk|us|ca|au|de|fr|jp|edu|gov|mil|int|club|space|fun|top|vip|link|click|world|studio|design|digital|media|network|news|social|chat|web)(?:/[\w\-._~:/?#\[\]@!$&'()*+,;=%]*)?\b)"""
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

val OutfitFontFamily = FontFamily(Font(R.font.outfit, FontWeight.Normal))

data class RichTextFontOption(
    val key: String,
    val label: String,
    val family: FontFamily
)

val RichTextFontOptions = listOf(
    RichTextFontOption("default", "Default", FontFamily.Default),
    RichTextFontOption("sans", "Sans", FontFamily.SansSerif),
    RichTextFontOption("serif", "Serif", FontFamily.Serif),
    RichTextFontOption("mono", "Mono", FontFamily.Monospace),
    RichTextFontOption("cursive", "Cursive", FontFamily.Cursive),
    RichTextFontOption("outfit", "Outfit", OutfitFontFamily),
    RichTextFontOption("space", "Space", SpaceGroteskFontFamily),
    RichTextFontOption("jakarta", "Jakarta", PlusJakartaSansFontFamily)
)

val RichTextSizePresets = listOf(12, 14, 16, 18, 22, 26, 30, 36)

fun resolveRichTextFontFamily(key: String): FontFamily? {
    val norm = key.trim().lowercase()
    return RichTextFontOptions.firstOrNull { it.key == norm }?.family
}

private fun isSafeCustomLinkTarget(raw: String): Boolean {
    val t = raw.trim()
    if (t.isBlank()) return false
    if (t.startsWith("mailto:", ignoreCase = true) || UChatBrowserController.isBareEmail(t)) return true
    return UChatBrowserController.normalizeWebUrl(t) != null
}

private fun buildRichSpanStyle(
    boldDepth: Int,
    italicDepth: Int,
    underlineDepth: Int,
    strikeDepth: Int,
    supDepth: Int,
    subDepth: Int,
    colorStack: ArrayDeque<Color>,
    sizeStack: ArrayDeque<Int>,
    fontStack: ArrayDeque<FontFamily>,
    hasCustomLink: Boolean
): SpanStyle {
    val decorations = mutableListOf<TextDecoration>()
    if (underlineDepth > 0 || hasCustomLink) decorations.add(TextDecoration.Underline)
    if (strikeDepth > 0) decorations.add(TextDecoration.LineThrough)
    val decoration = when (decorations.size) {
        0 -> null
        1 -> decorations[0]
        else -> TextDecoration.combine(decorations)
    }
    val explicitSize = sizeStack.lastOrNull()?.coerceIn(10, 42)
    val isScript = supDepth > 0 || subDepth > 0
    val resolvedFontSize = when {
        explicitSize != null && isScript -> (explicitSize * 0.72f).coerceAtLeast(9f).sp
        explicitSize != null -> explicitSize.sp
        isScript -> 11.sp
        else -> androidx.compose.ui.unit.TextUnit.Unspecified
    }
    val resolvedBaselineShift = when {
        supDepth > 0 -> BaselineShift.Superscript
        subDepth > 0 -> BaselineShift.Subscript
        else -> null
    }
    val resolvedFontFamily = when {
        fontStack.isNotEmpty() -> fontStack.last()
        boldDepth > 0 -> FontFamily.SansSerif
        else -> null
    }
    return SpanStyle(
        fontFamily = resolvedFontFamily,
        fontWeight = if (boldDepth > 0) FontWeight.Bold else null,
        fontStyle = if (italicDepth > 0) FontStyle.Italic else null,
        fontSize = resolvedFontSize,
        baselineShift = resolvedBaselineShift,
        textDecoration = decoration,
        color = when {
            colorStack.isNotEmpty() -> colorStack.last()
            hasCustomLink -> OfficialVerifiedBlue
            else -> Color.Unspecified
        }
    )
}

/**
 * Safely parses UChat privileged rich-text tags ([b], [i], [u], [s], [sup], [sub],
 * [size=N], [font=NAME], [color=#RRGGBB], [link=URL])
 * AND auto-detects raw website URLs and email addresses into a clickable [AnnotatedString].
 */
fun parseRichMessageAnnotatedString(raw: String): AnnotatedString {
    if (raw.isEmpty()) return AnnotatedString("")

    var boldDepth = 0
    var italicDepth = 0
    var underlineDepth = 0
    var strikeDepth = 0
    var supDepth = 0
    var subDepth = 0
    val colorStack = ArrayDeque<Color>()
    val sizeStack = ArrayDeque<Int>()
    val fontStack = ArrayDeque<FontFamily>()
    val linkStack = ArrayDeque<String>()

    fun AnnotatedString.Builder.appendPlainWithSpecialEmojis(plain: String, style: SpanStyle) {
        if (!plain.contains("[ue:")) {
            if (style != SpanStyle()) {
                pushStyle(style)
                append(plain)
                pop()
            } else {
                append(plain)
            }
            return
        }
        var c = 0
        for (m in SpecialEmojiCatalog.TOKEN_REGEX.findAll(plain)) {
            val id = m.groupValues[1]
            val def = SpecialEmojiCatalog.findById(id) ?: continue
            if (m.range.first > c) {
                val chunk = plain.substring(c, m.range.first)
                if (style != SpanStyle()) {
                    pushStyle(style)
                    append(chunk)
                    pop()
                } else {
                    append(chunk)
                }
            }
            appendInlineContent("ue:$id", def.fallbackText)
            c = m.range.last + 1
        }
        if (c < plain.length) {
            val tail = plain.substring(c)
            if (style != SpanStyle()) {
                pushStyle(style)
                append(tail)
                pop()
            } else {
                append(tail)
            }
        }
    }

    fun AnnotatedString.Builder.appendSegmentWithLinks(segment: String) {
        val activeCustomLink = linkStack.lastOrNull()
        val baseStyle = buildRichSpanStyle(
            boldDepth, italicDepth, underlineDepth, strikeDepth, supDepth, subDepth,
            colorStack, sizeStack, fontStack,
            hasCustomLink = activeCustomLink != null
        )
        if (activeCustomLink != null) {
            val isEmail = activeCustomLink.startsWith("mailto:", ignoreCase = true) ||
                UChatBrowserController.isBareEmail(activeCustomLink)
            val tag = if (isEmail) ANNOTATION_EMAIL_TAG else ANNOTATION_LINK_TAG
            pushStringAnnotation(tag = tag, annotation = activeCustomLink)
            appendPlainWithSpecialEmojis(segment, baseStyle)
            pop()
            return
        }

        // Auto-detect raw URLs & email addresses inside non-custom-link segments
        var localCursor = 0
        for (m in AUTO_LINK_REGEX.findAll(segment)) {
            val s = m.range.first
            val e = m.range.last + 1
            if (s > localCursor) {
                appendPlainWithSpecialEmojis(segment.substring(localCursor, s), baseStyle)
            }
            val token = m.value.trimEnd('.', ',', ';', ')', '!')
            val trailingLen = m.value.length - token.length
            val isMailto = m.groupValues[1].isNotEmpty()
            val isEmail = m.groupValues[2].isNotEmpty()
            val annTag = if (isMailto || isEmail) ANNOTATION_EMAIL_TAG else ANNOTATION_LINK_TAG
            val linkStyle = baseStyle.copy(
                color = if (colorStack.isNotEmpty()) colorStack.last() else OfficialVerifiedBlue,
                textDecoration = TextDecoration.Underline
            )
            pushStringAnnotation(tag = annTag, annotation = token)
            pushStyle(linkStyle)
            append(token)
            pop()
            pop()
            if (trailingLen > 0) {
                appendPlainWithSpecialEmojis(m.value.takeLast(trailingLen), baseStyle)
            }
            localCursor = e
        }
        if (localCursor < segment.length) {
            appendPlainWithSpecialEmojis(segment.substring(localCursor), baseStyle)
        }
    }

    return buildAnnotatedString {
        var cursor = 0
        if (raw.contains('[')) {
            for (match in RICH_TAG_TOKEN_REGEX.findAll(raw)) {
                val start = match.range.first
                val end = match.range.last + 1
                if (start > cursor) {
                    appendSegmentWithLinks(raw.substring(cursor, start))
                }
                val isClosing = match.groupValues[1] == "/"
                val tag = match.groupValues[2].lowercase()
                val arg = match.groupValues[3]

                when (tag) {
                    "b" -> if (isClosing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth++
                    "i" -> if (isClosing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth++
                    "u" -> if (isClosing) underlineDepth = (underlineDepth - 1).coerceAtLeast(0) else underlineDepth++
                    "s" -> if (isClosing) strikeDepth = (strikeDepth - 1).coerceAtLeast(0) else strikeDepth++
                    "sup" -> if (isClosing) supDepth = (supDepth - 1).coerceAtLeast(0) else supDepth++
                    "sub" -> if (isClosing) subDepth = (subDepth - 1).coerceAtLeast(0) else subDepth++
                    "color" -> {
                        if (isClosing) {
                            if (colorStack.isNotEmpty()) colorStack.removeLast()
                        } else if (HEX_COLOR_REGEX.matches(arg)) {
                            runCatching { Color(android.graphics.Color.parseColor(arg)) }
                                .getOrNull()?.let { colorStack.addLast(it) }
                        }
                    }
                    "size" -> {
                        if (isClosing) {
                            if (sizeStack.isNotEmpty()) sizeStack.removeLast()
                        } else if (SIZE_TAG_ARG_REGEX.matches(arg)) {
                            arg.toIntOrNull()?.coerceIn(10, 42)?.let { sizeStack.addLast(it) }
                        }
                    }
                    "font" -> {
                        if (isClosing) {
                            if (fontStack.isNotEmpty()) fontStack.removeLast()
                        } else if (FONT_TAG_ARG_REGEX.matches(arg)) {
                            resolveRichTextFontFamily(arg)?.let { fontStack.addLast(it) }
                        }
                    }
                    "link" -> {
                        if (isClosing) {
                            if (linkStack.isNotEmpty()) linkStack.removeLast()
                        } else if (isSafeCustomLinkTarget(arg)) {
                            linkStack.addLast(arg)
                        }
                    }
                }
                cursor = end
            }
        }
        if (cursor < raw.length) {
            appendSegmentWithLinks(raw.substring(cursor))
        }
    }
}

/**
 * Reusable link-clickable + WhatsApp-style expandable ("Read more" / "Show less") text for chat
 * bubbles, channel captions, and long captions.
 *
 * Strictly follows WhatsApp behavior:
 * - Collapsed limit defaults to 8 lines.
 * - Minimum threshold defaults to 500 visible characters (excluding rich-text markup tags).
 * - Messages with 500 characters or fewer never display "Read more", even across many newlines.
 * - Messages over 500 characters that fit within 8 rendered lines display in full with no toggle.
 * - Messages exceeding both 500 characters and 8 rendered lines truncate cleanly with a green
 *   "Read more" / "Show less" toggle and smooth expand/collapse animation.
 *
 * Web links open inside UChat's in-app browser; email addresses open the external email app.
 */
@Composable
fun ExpandableLinkableText(
    rawText: String,
    style: TextStyle,
    color: Color,
    collapsedMaxLines: Int = 8,
    collapseCharThreshold: Int = 500,
    textAlign: TextAlign = TextAlign.Start,
    onOpenUrl: ((String) -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    readMoreColor: Color = if (LocalUChatColors.current.isDarkTheme) Color(0xFF25D366) else Color(0xFF008069),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val annotated = remember(rawText) { parseRichMessageAnnotatedString(rawText) }
    val specialIds = remember(rawText) { SpecialEmojiCatalog.extractTokenIds(rawText) }
    val hasSpecialEmojis = specialIds.isNotEmpty()
    val isOnlySpecialBig = remember(rawText, specialIds) {
        hasSpecialEmojis &&
            SpecialEmojiCatalog.isOnlySpecialEmojis(rawText) &&
            SpecialEmojiCatalog.countSpecialEmojiOccurrences(rawText) <= 4
    }
    val resolvedStyle = remember(style, textAlign, isOnlySpecialBig) {
        if (isOnlySpecialBig) {
            style.copy(textAlign = textAlign, lineHeight = 52.sp)
        } else {
            style.copy(textAlign = textAlign)
        }
    }
    val plainLen = annotated.text.length
    val meetsCharThreshold = !isOnlySpecialBig && plainLen > collapseCharThreshold

    var expanded by remember(rawText) { mutableStateOf(false) }
    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    val inlineContent: Map<String, InlineTextContent> = if (hasSpecialEmojis) {
        val clockState = rememberSpecialEmojiClockState()
        val baseFontSp = if (style.fontSize.value.isNaN() || style.fontSize.value <= 0f) 15f else style.fontSize.value
        val placeholderSp = if (isOnlySpecialBig) 54.sp else maxOf(30f, baseFontSp * 1.74f).sp
        val drawDp = if (isOnlySpecialBig) 52.dp else maxOf(28f, baseFontSp * 1.64f).dp
        remember(specialIds, placeholderSp, drawDp) {
            specialIds.mapNotNull { id ->
                val def = SpecialEmojiCatalog.findById(id) ?: return@mapNotNull null
                "ue:$id" to InlineTextContent(
                    placeholder = Placeholder(
                        width = placeholderSp,
                        height = placeholderSp,
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                ) {
                    SpecialAnimatedEmoji(
                        def = def,
                        timeSecProvider = { clockState.value },
                        size = drawDp
                    )
                }
            }.toMap()
        }
    } else {
        emptyMap()
    }

    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity

        val measuredExceedsLines = remember(
            annotated,
            resolvedStyle,
            maxWidthPx,
            density.density,
            density.fontScale,
            collapsedMaxLines,
            meetsCharThreshold
        ) {
            if (!meetsCharThreshold) {
                false
            } else {
                runCatching {
                    val measured = textMeasurer.measure(
                        text = annotated,
                        style = resolvedStyle,
                        softWrap = true,
                        maxLines = collapsedMaxLines + 1,
                        overflow = TextOverflow.Clip,
                        constraints = Constraints(maxWidth = maxWidthPx)
                    )
                    measured.lineCount > collapsedMaxLines || measured.hasVisualOverflow
                }.getOrDefault(false)
            }
        }

        val canCollapse = meetsCharThreshold && measuredExceedsLines
        val isTruncated = canCollapse && !expanded

        Column(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        ) {
            Text(
                text = annotated,
                style = resolvedStyle,
                color = color,
                inlineContent = inlineContent,
                maxLines = if (isTruncated) collapsedMaxLines else Int.MAX_VALUE,
                overflow = if (isTruncated) TextOverflow.Ellipsis else TextOverflow.Clip,
                onTextLayout = { res ->
                    layoutResult = res
                },
                modifier = Modifier.pointerInput(annotated, onOpenUrl, onLongPress) {
                    detectTapGestures(
                        onLongPress = { onLongPress?.invoke() },
                        onTap = { tapOffset ->
                            val layout = layoutResult ?: return@detectTapGestures
                            val charIdx = layout.getOffsetForPosition(tapOffset)
                            val emailAnn = annotated.getStringAnnotations(ANNOTATION_EMAIL_TAG, charIdx, charIdx).firstOrNull()
                            if (emailAnn != null) {
                                UChatBrowserController.openEmailApp(context, emailAnn.item)
                                return@detectTapGestures
                            }
                            val linkAnn = annotated.getStringAnnotations(ANNOTATION_LINK_TAG, charIdx, charIdx).firstOrNull()
                            if (linkAnn != null) {
                                val target = linkAnn.item
                                if (onOpenUrl != null && !target.startsWith("mailto:", ignoreCase = true) && !UChatBrowserController.isBareEmail(target)) {
                                    onOpenUrl(target)
                                } else {
                                    UChatBrowserController.openSmartLink(context, target)
                                }
                            }
                        }
                    )
                }
            )
            if (canCollapse) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                        .testTag("caption_read_more_toggle")
                ) {
                    Text(
                        text = if (expanded) "Show less" else "Read more",
                        style = MaterialTheme.typography.labelLarge,
                        color = readMoreColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Renders live animated special emojis directly inside the composer message input box,
 * sized noticeably larger than surrounding plain text while letting touch events pass
 * through to the underlying text field for editing, selection, and keyboard handling.
 */
@Composable
fun InlineComposerRichText(
    rawText: String,
    color: Color,
    fontSizeSp: Float = 16f,
    specialPlaceholderSp: Float = 30f,
    specialDrawDp: Float = 29f,
    maxHeightDp: Int = 148,
    modifier: Modifier = Modifier
) {
    val annotated = remember(rawText) { parseRichMessageAnnotatedString(rawText) }
    val specialIds = remember(rawText) { SpecialEmojiCatalog.extractTokenIds(rawText) }
    val clockState = rememberSpecialEmojiClockState()
    val scrollState = rememberScrollState()

    val inlineContent: Map<String, InlineTextContent> = remember(specialIds, specialPlaceholderSp, specialDrawDp) {
        specialIds.mapNotNull { id ->
            val def = SpecialEmojiCatalog.findById(id) ?: return@mapNotNull null
            "ue:$id" to InlineTextContent(
                placeholder = Placeholder(
                    width = specialPlaceholderSp.sp,
                    height = specialPlaceholderSp.sp,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                )
            ) {
                SpecialAnimatedEmoji(
                    def = def,
                    timeSecProvider = { clockState.value },
                    size = specialDrawDp.dp
                )
            }
        }.toMap()
    }

    LaunchedEffect(rawText) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = maxHeightDp.dp)
            .verticalScroll(scrollState, enabled = false)
    ) {
        Text(
            text = annotated,
            color = color,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = fontSizeSp.sp,
                lineHeight = (specialPlaceholderSp + 2f).sp
            ),
            inlineContent = inlineContent
        )
    }
}

/**
 * Live WYSIWYG [VisualTransformation] that hides raw formatting codes ([b], [/b], [i], [u], [s],
 * [color=#RRGGBB], [/color], [link=URL], [/link]) AND converts special animated emoji tokens
 * ([ue:<id>]) into crisp readable glyphs inside the editable input box.
 */
object RichTextVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        filterInternal(text, hideAllText = false)
}

/**
 * Same offset mapping as [RichTextVisualTransformation], but renders every glyph fully
 * transparent so [InlineComposerRichText] overlays crisp animated special emojis without
 * colored fallback letters (`LGOOPQ`) bleeding underneath.
 */
object TransparentRichTextVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText =
        filterInternal(text, hideAllText = true)
}

private fun filterInternal(text: AnnotatedString, hideAllText: Boolean): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || !raw.contains('[')) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val matches = RICH_OR_SPECIAL_TOKEN_REGEX.findAll(raw).toList()
        if (matches.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val origToTrans = IntArray(raw.length + 1)
        val transToOrigList = ArrayList<Int>(raw.length + 1)

        var boldDepth = 0
        var italicDepth = 0
        var underlineDepth = 0
        var strikeDepth = 0
        var supDepth = 0
        var subDepth = 0
        val colorStack = ArrayDeque<Color>()
        val sizeStack = ArrayDeque<Int>()
        val fontStack = ArrayDeque<FontFamily>()
        var linkDepth = 0

        var visLen = 0
        var rawCursor = 0

        val transformed = buildAnnotatedString {
            for (idx in matches.indices) {
                val match = matches[idx]
                val tagStart = match.range.first
                val tagEnd = match.range.last + 1

                if (tagStart > rawCursor) {
                    val segment = raw.substring(rawCursor, tagStart)
                    val style = buildRichSpanStyle(
                        boldDepth, italicDepth, underlineDepth, strikeDepth, supDepth, subDepth,
                        colorStack, sizeStack, fontStack,
                        hasCustomLink = linkDepth > 0
                    )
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

                val specialId = match.groupValues[4]
                if (specialId.isNotEmpty()) {
                    val def = SpecialEmojiCatalog.findById(specialId.lowercase())
                    if (def != null) {
                        val replacement = def.fallbackText
                        val startVis = visLen
                        val tokenStyle = if (hideAllText) {
                            SpanStyle(color = Color.Transparent)
                        } else {
                            when (def.kind) {
                                SpecialEmojiKind.FLASH_LETTER -> SpanStyle(
                                    color = Color(0xFF0084FF),
                                    fontWeight = FontWeight.Bold
                                )
                                SpecialEmojiKind.NEON_LETTER -> SpanStyle(
                                    color = def.neonPalette?.outer ?: Color(0xFFFF2E93),
                                    fontWeight = FontWeight.Bold
                                )
                                SpecialEmojiKind.CANDLE_NUMBER -> SpanStyle(
                                    color = def.candlePalette?.rim ?: Color(0xFFE84393),
                                    fontWeight = FontWeight.Bold
                                )
                                SpecialEmojiKind.BIRTHDAY_ICON -> SpanStyle()
                            }
                        }
                        for (i in tagStart until tagEnd) {
                            origToTrans[i] = if (i == tagStart) startVis else startVis + replacement.length
                        }
                        for (cIdx in replacement.indices) {
                            transToOrigList.add(if (cIdx == 0) tagStart else tagEnd)
                            visLen++
                        }
                        if (tokenStyle != SpanStyle()) {
                            pushStyle(tokenStyle)
                            append(replacement)
                            pop()
                        } else {
                            append(replacement)
                        }
                    } else {
                        val literal = match.value
                        for (i in tagStart until tagEnd) {
                            origToTrans[i] = visLen
                            transToOrigList.add(i)
                            visLen++
                        }
                        append(literal)
                    }
                    rawCursor = tagEnd
                    continue
                }

                for (i in tagStart until tagEnd) {
                    origToTrans[i] = visLen
                }

                val isClosing = match.groupValues[1] == "/"
                val tag = match.groupValues[2].lowercase()
                val arg = match.groupValues[3]
                when (tag) {
                    "b" -> if (isClosing) boldDepth = (boldDepth - 1).coerceAtLeast(0) else boldDepth++
                    "i" -> if (isClosing) italicDepth = (italicDepth - 1).coerceAtLeast(0) else italicDepth++
                    "u" -> if (isClosing) underlineDepth = (underlineDepth - 1).coerceAtLeast(0) else underlineDepth++
                    "s" -> if (isClosing) strikeDepth = (strikeDepth - 1).coerceAtLeast(0) else strikeDepth++
                    "sup" -> if (isClosing) supDepth = (supDepth - 1).coerceAtLeast(0) else supDepth++
                    "sub" -> if (isClosing) subDepth = (subDepth - 1).coerceAtLeast(0) else subDepth++
                    "color" -> {
                        if (isClosing) {
                            if (colorStack.isNotEmpty()) colorStack.removeLast()
                        } else if (HEX_COLOR_REGEX.matches(arg)) {
                            runCatching { Color(android.graphics.Color.parseColor(arg)) }
                                .getOrNull()?.let { colorStack.addLast(it) }
                        }
                    }
                    "size" -> {
                        if (isClosing) {
                            if (sizeStack.isNotEmpty()) sizeStack.removeLast()
                        } else if (SIZE_TAG_ARG_REGEX.matches(arg)) {
                            arg.toIntOrNull()?.coerceIn(10, 42)?.let { sizeStack.addLast(it) }
                        }
                    }
                    "font" -> {
                        if (isClosing) {
                            if (fontStack.isNotEmpty()) fontStack.removeLast()
                        } else if (FONT_TAG_ARG_REGEX.matches(arg)) {
                            resolveRichTextFontFamily(arg)?.let { fontStack.addLast(it) }
                        }
                    }
                    "link" -> {
                        if (isClosing) linkDepth = (linkDepth - 1).coerceAtLeast(0)
                        else if (isSafeCustomLinkTarget(arg)) linkDepth++
                    }
                }
                rawCursor = tagEnd
            }

            if (rawCursor < raw.length) {
                val tail = raw.substring(rawCursor)
                val style = buildRichSpanStyle(
                    boldDepth, italicDepth, underlineDepth, strikeDepth, supDepth, subDepth,
                    colorStack, sizeStack, fontStack,
                    hasCustomLink = linkDepth > 0
                )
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

        for (i in 0 until matches.lastIndex) {
            val openMatch = matches[i]
            val closeMatch = matches[i + 1]
            if (openMatch.groupValues[4].isNotEmpty() || closeMatch.groupValues[4].isNotEmpty()) continue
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
            override fun originalToTransformed(offset: Int): Int =
                origToTrans[offset.coerceIn(0, raw.length)]

            override fun transformedToOriginal(offset: Int): Int =
                transToOrig[offset.coerceIn(0, transToOrig.lastIndex)]
        }

        val finalAnnotated = if (hideAllText) {
            buildAnnotatedString {
                pushStyle(SpanStyle(color = Color.Transparent))
                append(transformed.text)
                pop()
            }
        } else {
            transformed
        }

        return TransformedText(finalAnnotated, mapping)
    }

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

fun stripRichFormatting(raw: String): String {
    if (raw.isEmpty() || !raw.contains('[')) return raw
    return SpecialEmojiCatalog.replaceTokensWithFallback(RICH_TAG_TOKEN_REGEX.replace(raw, ""))
}

private data class EnclosingTagSpan(
    val openStart: Int,
    val openEnd: Int,
    val closeStart: Int,
    val closeEnd: Int,
    val arg: String
)

private fun extractTagNameFromOpenTag(openTag: String): String {
    val stripped = openTag.trim().removePrefix("[").removeSuffix("]")
    return stripped.substringBefore('=').lowercase()
}

/**
 * Finds the innermost balanced [tagName]...[/tagName] pair enclosing or overlapping
 * the given selection [selStart, selEnd] (works for both collapsed cursors and selections).
 */
private fun findEnclosingTagSpan(
    text: String,
    selStart: Int,
    selEnd: Int,
    tagName: String
): EnclosingTagSpan? {
    if (text.isEmpty() || !text.contains('[')) return null
    val target = tagName.lowercase()
    val stack = ArrayDeque<Triple<Int, Int, String>>()
    var best: EnclosingTagSpan? = null

    for (match in RICH_TAG_TOKEN_REGEX.findAll(text)) {
        val isClosing = match.groupValues[1] == "/"
        val tag = match.groupValues[2].lowercase()
        if (tag != target) continue
        val mStart = match.range.first
        val mEnd = match.range.last + 1
        if (!isClosing) {
            stack.addLast(Triple(mStart, mEnd, match.groupValues[3]))
        } else if (stack.isNotEmpty()) {
            val (oStart, oEnd, arg) = stack.removeLast()
            val containsRange = if (selStart == selEnd) {
                selStart in oStart..mEnd
            } else {
                oStart <= selStart && selEnd <= mEnd
            }
            if (containsRange) {
                if (best == null || (mEnd - oStart) < (best.closeEnd - best.openStart)) {
                    best = EnclosingTagSpan(oStart, oEnd, mStart, mEnd, arg)
                }
            }
        }
    }
    return best
}

private fun removeEnclosingSpan(value: TextFieldValue, span: EnclosingTagSpan): TextFieldValue {
    val text = value.text
    val openLen = span.openEnd - span.openStart
    val closeLen = span.closeEnd - span.closeStart
    val nextText = text.removeRange(span.closeStart, span.closeEnd)
        .removeRange(span.openStart, span.openEnd)

    fun shift(offset: Int): Int = when {
        offset <= span.openStart -> offset
        offset <= span.openEnd -> span.openStart
        offset <= span.closeStart -> offset - openLen
        offset <= span.closeEnd -> span.closeStart - openLen
        else -> offset - openLen - closeLen
    }.coerceIn(0, nextText.length)

    return TextFieldValue(
        text = nextText,
        selection = TextRange(shift(value.selection.min), shift(value.selection.max))
    )
}

fun applyRichTagToSelection(
    value: TextFieldValue,
    openTag: String,
    closeTag: String
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val tagName = extractTagNameFromOpenTag(openTag)

    // 1. If cursor/selection is inside or wrapping a matching [tag]...[/tag], revoke/unwrap or replace arg cleanly!
    val enclosing = findEnclosingTagSpan(text, start, end, tagName)
    if (enclosing != null) {
        val isParameterized = tagName == "color" || tagName == "size" || tagName == "font"
        val isSameArg = !isParameterized || openTag.equals("[$tagName=${enclosing.arg}]", ignoreCase = true)
        if (isSameArg) {
            return removeEnclosingSpan(value, enclosing)
        }
        // Switching directly to a different color/size/font replaces the enclosing tag cleanly
        val nextText = text.substring(0, enclosing.openStart) +
            openTag +
            text.substring(enclosing.openEnd, enclosing.closeStart) +
            closeTag +
            text.substring(enclosing.closeEnd)
        val delta = openTag.length - (enclosing.openEnd - enclosing.openStart)
        val newStart = (start + delta).coerceIn(0, nextText.length)
        val newEnd = (end + delta).coerceIn(newStart, nextText.length)
        return TextFieldValue(text = nextText.take(4000), selection = TextRange(newStart, newEnd))
    }

    // 2. If collapsed cursor is not inside this tag, insert an empty pair ready to type into
    if (start == end) {
        val inserted = text.substring(0, start) + openTag + closeTag + text.substring(end)
        val newCursor = (start + openTag.length).coerceAtMost(inserted.length)
        return TextFieldValue(
            text = inserted.take(4000),
            selection = TextRange(newCursor.coerceAtMost(4000))
        )
    }

    val selected = text.substring(start, end)

    // 3. If the selected range itself contains matching open/close tags, strip them (toggle off)
    val innerTagRegex = Regex("""\[/?${Regex.escape(tagName)}(?:=[^\]\n]{1,300})?\]""", RegexOption.IGNORE_CASE)
    if (innerTagRegex.containsMatchIn(selected)) {
        val unwrapped = innerTagRegex.replace(selected, "")
        val nextText = text.substring(0, start) + unwrapped + text.substring(end)
        return TextFieldValue(
            text = nextText,
            selection = TextRange(start, start + unwrapped.length)
        )
    }

    // 4. Otherwise wrap the selected text cleanly
    val wrapped = openTag + selected + closeTag
    val nextText = (text.substring(0, start) + wrapped + text.substring(end)).take(4000)
    val newStart = (start + openTag.length).coerceAtMost(nextText.length)
    val newEnd = (newStart + selected.length).coerceAtMost(nextText.length)
    return TextFieldValue(
        text = nextText,
        selection = TextRange(newStart, newEnd)
    )
}

private enum class ActiveFormatPanel { NONE, COLOR, SIZE, FONT }

/**
 * Rich text formatting toolbar shown to UChat Admin, Affiliates, and Channel Owners.
 * Includes Bold, Italic, Underline, Strikethrough, Superscript, Subscript, Text Size,
 * Font Family, Color, Add/Remove Link, and an optional close (X) button.
 */
@Composable
fun RichTextFormattingToolbar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
    onClose: (() -> Unit)? = null
) {
    var activePanel by remember { mutableStateOf(ActiveFormatPanel.NONE) }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var linkDisplayText by remember { mutableStateOf("") }
    var linkUrlInput by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }
    var editingLinkSpan by remember { mutableStateOf<EnclosingTagSpan?>(null) }

    val hasSelection = !value.selection.collapsed
    val selStart = value.selection.min.coerceIn(0, value.text.length)
    val selEnd = value.selection.max.coerceIn(selStart, value.text.length)

    val isBoldActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "b") != null }
    val isItalicActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "i") != null }
    val isUnderlineActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "u") != null }
    val isStrikeActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "s") != null }
    val isSupActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "sup") != null }
    val isSubActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "sub") != null }
    val activeSizeSpan = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "size") }
    val activeFontSpan = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "font") }
    val activeLinkSpan = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "link") }
    val isColorActive = remember(value.text, selStart, selEnd) { findEnclosingTagSpan(value.text, selStart, selEnd, "color") != null }
    val hintTextColor = if (darkSurface) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
    val activeAnyStyle = isBoldActive || isItalicActive || isUnderlineActive || isStrikeActive || isSupActive || isSubActive || activeSizeSpan != null || activeFontSpan != null || isColorActive

    val activeSizeLabel = activeSizeSpan?.arg?.let { "${it}pt" } ?: "Size"
    val activeFontLabel = activeFontSpan?.arg?.let { key ->
        RichTextFontOptions.firstOrNull { it.key.equals(key, ignoreCase = true) }?.label ?: "Font"
    } ?: "Font"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("rich_text_formatting_toolbar")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FormatActionChip(
                    icon = Icons.Filled.FormatBold,
                    label = if (isBoldActive) "Remove bold" else "Bold",
                    highlighted = isBoldActive,
                    darkSurface = darkSurface,
                    testTag = "format_bold_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[b]", "[/b]")) }
                )
                FormatActionChip(
                    icon = Icons.Filled.FormatItalic,
                    label = if (isItalicActive) "Remove italic" else "Italic",
                    highlighted = isItalicActive,
                    darkSurface = darkSurface,
                    testTag = "format_italic_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[i]", "[/i]")) }
                )
                FormatActionChip(
                    icon = Icons.Filled.FormatUnderlined,
                    label = if (isUnderlineActive) "Remove underline" else "Underline",
                    highlighted = isUnderlineActive,
                    darkSurface = darkSurface,
                    testTag = "format_underline_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[u]", "[/u]")) }
                )
                FormatActionChip(
                    icon = Icons.Filled.FormatStrikethrough,
                    label = if (isStrikeActive) "Remove strikethrough" else "Strike",
                    highlighted = isStrikeActive,
                    darkSurface = darkSurface,
                    testTag = "format_strike_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[s]", "[/s]")) }
                )
                FormatTextChip(
                    text = "x²",
                    contentDesc = if (isSupActive) "Remove superscript" else "Superscript / Power",
                    highlighted = isSupActive,
                    darkSurface = darkSurface,
                    testTag = "format_sup_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[sup]", "[/sup]")) }
                )
                FormatTextChip(
                    text = "x₂",
                    contentDesc = if (isSubActive) "Remove subscript" else "Subscript",
                    highlighted = isSubActive,
                    darkSurface = darkSurface,
                    testTag = "format_sub_btn",
                    onClick = { onValueChange(applyRichTagToSelection(value, "[sub]", "[/sub]")) }
                )
                FormatTextChip(
                    text = activeSizeLabel,
                    contentDesc = "Text size",
                    highlighted = activePanel == ActiveFormatPanel.SIZE || activeSizeSpan != null,
                    darkSurface = darkSurface,
                    testTag = "format_size_btn",
                    onClick = {
                        activePanel = if (activePanel == ActiveFormatPanel.SIZE) ActiveFormatPanel.NONE else ActiveFormatPanel.SIZE
                    }
                )
                FormatTextChip(
                    text = activeFontLabel,
                    contentDesc = "Font family",
                    highlighted = activePanel == ActiveFormatPanel.FONT || activeFontSpan != null,
                    darkSurface = darkSurface,
                    testTag = "format_font_btn",
                    onClick = {
                        activePanel = if (activePanel == ActiveFormatPanel.FONT) ActiveFormatPanel.NONE else ActiveFormatPanel.FONT
                    }
                )
                FormatActionChip(
                    icon = Icons.Filled.Link,
                    label = if (activeLinkSpan != null) "Edit link" else "Add link",
                    highlighted = activeLinkSpan != null || showAddLinkDialog,
                    darkSurface = darkSurface,
                    testTag = "format_add_link_btn",
                    onClick = {
                        editingLinkSpan = activeLinkSpan
                        if (activeLinkSpan != null) {
                            linkDisplayText = value.text.substring(activeLinkSpan.openEnd, activeLinkSpan.closeStart)
                            linkUrlInput = activeLinkSpan.arg
                        } else {
                            linkDisplayText = if (selStart < selEnd) value.text.substring(selStart, selEnd) else ""
                            linkUrlInput = ""
                        }
                        linkError = null
                        showAddLinkDialog = true
                    }
                )
                if (activeLinkSpan != null) {
                    FormatActionChip(
                        icon = Icons.Filled.LinkOff,
                        label = "Remove link",
                        highlighted = true,
                        darkSurface = darkSurface,
                        testTag = "format_remove_link_btn",
                        onClick = { onValueChange(removeEnclosingSpan(value, activeLinkSpan)) }
                    )
                }
                FormatActionChip(
                    icon = Icons.Filled.Palette,
                    label = "Color",
                    highlighted = activePanel == ActiveFormatPanel.COLOR || isColorActive,
                    darkSurface = darkSurface,
                    testTag = "format_color_btn",
                    onClick = {
                        activePanel = if (activePanel == ActiveFormatPanel.COLOR) ActiveFormatPanel.NONE else ActiveFormatPanel.COLOR
                    }
                )
            }
            if (onClose != null) {
                FormatActionChip(
                    icon = Icons.Filled.Close,
                    label = "Hide formatting options",
                    highlighted = false,
                    darkSurface = darkSurface,
                    testTag = "format_close_toolbar_btn",
                    onClick = {
                        activePanel = ActiveFormatPanel.NONE
                        onClose()
                    }
                )
            }
        }
        Text(
            text = when {
                activeLinkSpan != null -> "Tap unlink icon to remove link, or Link icon to edit"
                activePanel == ActiveFormatPanel.SIZE -> "Choose text size (matches exact size for receiver)"
                activePanel == ActiveFormatPanel.FONT -> "Choose a font family for your text"
                activeAnyStyle -> "Tap a highlighted style again to turn it off"
                hasSelection -> "Tap a style, size, font, or Link icon to apply"
                else -> "Select text to format, resize, change font, or add x² / x₂"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (hasSelection || activeLinkSpan != null || activeAnyStyle || activePanel != ActiveFormatPanel.NONE) {
                OfficialVerifiedBlue
            } else {
                hintTextColor
            },
            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
        )

        AnimatedVisibility(visible = activePanel == ActiveFormatPanel.COLOR) {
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
                                activePanel = ActiveFormatPanel.NONE
                            }
                            .testTag("format_color_${swatch.label.lowercase()}")
                    )
                }
            }
        }

        AnimatedVisibility(visible = activePanel == ActiveFormatPanel.SIZE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RichTextSizePresets.forEach { sizePt ->
                    val isSelected = activeSizeSpan?.arg?.toIntOrNull() == sizePt
                    FormatTextChip(
                        text = "$sizePt",
                        contentDesc = "Font size $sizePt",
                        highlighted = isSelected,
                        darkSurface = darkSurface,
                        testTag = "format_size_$sizePt",
                        onClick = {
                            onValueChange(
                                applyRichTagToSelection(
                                    value = value,
                                    openTag = "[size=$sizePt]",
                                    closeTag = "[/size]"
                                )
                            )
                            activePanel = ActiveFormatPanel.NONE
                        }
                    )
                }
                if (activeSizeSpan != null) {
                    FormatTextChip(
                        text = "Reset",
                        contentDesc = "Reset font size",
                        highlighted = true,
                        darkSurface = darkSurface,
                        testTag = "format_size_reset",
                        onClick = {
                            onValueChange(removeEnclosingSpan(value, activeSizeSpan))
                            activePanel = ActiveFormatPanel.NONE
                        }
                    )
                }
            }
        }

        AnimatedVisibility(visible = activePanel == ActiveFormatPanel.FONT) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RichTextFontOptions.forEach { fontOpt ->
                    val isSelected = activeFontSpan?.arg?.equals(fontOpt.key, ignoreCase = true) == true
                    FormatTextChip(
                        text = fontOpt.label,
                        contentDesc = "Font ${fontOpt.label}",
                        fontFamily = fontOpt.family,
                        highlighted = isSelected,
                        darkSurface = darkSurface,
                        testTag = "format_font_${fontOpt.key}",
                        onClick = {
                            onValueChange(
                                applyRichTagToSelection(
                                    value = value,
                                    openTag = "[font=${fontOpt.key}]",
                                    closeTag = "[/font]"
                                )
                            )
                            activePanel = ActiveFormatPanel.NONE
                        }
                    )
                }
            }
        }
    }

    if (showAddLinkDialog) {
        val currentEditSpan = editingLinkSpan
        AlertDialog(
            onDismissRequest = {
                showAddLinkDialog = false
                editingLinkSpan = null
            },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text(if (currentEditSpan != null) "Edit or Remove Link" else "Add Link", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = linkDisplayText,
                        onValueChange = { linkDisplayText = it.take(120) },
                        label = { Text("Text to display") },
                        placeholder = { Text("e.g. Visit now") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("add_link_label_input")
                    )
                    OutlinedTextField(
                        value = linkUrlInput,
                        onValueChange = {
                            linkUrlInput = it.take(500)
                            linkError = null
                        },
                        label = { Text("Website URL or Email") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        isError = linkError != null,
                        supportingText = linkError?.let { msg -> { Text(msg) } },
                        modifier = Modifier.fillMaxWidth().testTag("add_link_url_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rawUrl = linkUrlInput.trim()
                        val finalUrl = when {
                            rawUrl.startsWith("mailto:", ignoreCase = true) -> rawUrl
                            Patterns.EMAIL_ADDRESS.matcher(rawUrl).matches() -> "mailto:$rawUrl"
                            else -> UChatBrowserController.normalizeWebUrl(rawUrl)
                        }
                        if (finalUrl == null) {
                            linkError = "Enter a valid website URL or email address."
                            return@Button
                        }
                        val label = linkDisplayText.trim().ifBlank { rawUrl }
                        val openTag = "[link=$finalUrl]"
                        val closeTag = "[/link]"
                        val inserted = "$openTag$label$closeTag"
                        val replaceStart = currentEditSpan?.openStart ?: value.selection.min.coerceIn(0, value.text.length)
                        val replaceEnd = currentEditSpan?.closeEnd ?: value.selection.max.coerceIn(replaceStart, value.text.length)
                        val nextText = (value.text.substring(0, replaceStart) + inserted + value.text.substring(replaceEnd)).take(4000)
                        val nextCursor = (replaceStart + inserted.length).coerceAtMost(nextText.length)
                        onValueChange(TextFieldValue(text = nextText, selection = TextRange(nextCursor)))
                        showAddLinkDialog = false
                        editingLinkSpan = null
                    },
                    modifier = Modifier.testTag("add_link_confirm_btn")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (currentEditSpan != null) {
                        TextButton(
                            onClick = {
                                onValueChange(removeEnclosingSpan(value, currentEditSpan))
                                showAddLinkDialog = false
                                editingLinkSpan = null
                            },
                            modifier = Modifier.testTag("add_link_remove_btn")
                        ) {
                            Text("Remove Link", color = Color(0xFFEF4444))
                        }
                    }
                    TextButton(
                        onClick = {
                            showAddLinkDialog = false
                            editingLinkSpan = null
                        }
                    ) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}

@Composable
private fun FormatActionChip(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    darkSurface: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        highlighted -> OfficialVerifiedBlue.copy(alpha = 0.22f)
        darkSurface -> Color(0xFF232A30)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val strokeColor = when {
        highlighted -> OfficialVerifiedBlue.copy(alpha = 0.72f)
        darkSurface -> Color.White.copy(alpha = 0.20f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val iconTint = when {
        highlighted -> OfficialVerifiedBlue
        darkSurface -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .border(1.dp, strokeColor, RoundedCornerShape(10.dp))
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
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun FormatTextChip(
    text: String,
    contentDesc: String,
    highlighted: Boolean,
    darkSurface: Boolean = false,
    fontFamily: FontFamily? = null,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        highlighted -> OfficialVerifiedBlue.copy(alpha = 0.22f)
        darkSurface -> Color(0xFF232A30)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val strokeColor = when {
        highlighted -> OfficialVerifiedBlue.copy(alpha = 0.72f)
        darkSurface -> Color.White.copy(alpha = 0.20f)
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }
    val contentColor = when {
        highlighted -> OfficialVerifiedBlue
        darkSurface -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .border(1.dp, strokeColor, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClickLabel = contentDesc, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = text,
                color = contentColor,
                fontSize = 12.5.sp,
                fontWeight = if (highlighted) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = fontFamily,
                maxLines = 1
            )
        }
    }
}
