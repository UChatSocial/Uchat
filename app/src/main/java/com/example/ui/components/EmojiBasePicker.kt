package com.example.ui.components

import android.content.Context
import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EmojiFoodBeverage
import androidx.compose.material.icons.filled.EmojiNature
import androidx.compose.material.icons.filled.EmojiObjects
import androidx.compose.material.icons.filled.EmojiPeople
import androidx.compose.material.icons.filled.EmojiSymbols
import androidx.compose.material.icons.filled.EmojiTransportation
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.EmojiFoodBeverage
import androidx.compose.material.icons.outlined.EmojiPeople
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsBaseball
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.BreakIterator
import java.util.concurrent.atomic.AtomicBoolean

data class EmojiEntry(
    val unicode: String,
    val skins: List<String>? = null,
    val searchText: String = ""
)

data class EmojiCategory(
    val id: Int,
    val title: String,
    val iconEmoji: String,
    val emojis: List<EmojiEntry>
)

private data class EmojiCategorySpec(
    val id: Int,
    val title: String,
    val iconEmoji: String
)

private val EMOJI_CATEGORY_SPECS = listOf(
    EmojiCategorySpec(0, "Smileys & Emotion", "😀"),
    EmojiCategorySpec(1, "People & Body", "👋"),
    EmojiCategorySpec(3, "Animals & Nature", "🐶"),
    EmojiCategorySpec(4, "Food & Drink", "🍔"),
    EmojiCategorySpec(5, "Travel & Places", "✈️"),
    EmojiCategorySpec(6, "Activities", "⚽"),
    EmojiCategorySpec(7, "Objects", "💡"),
    EmojiCategorySpec(8, "Symbols", "❤️"),
    EmojiCategorySpec(9, "Country Flags", "🏳️")
)

private fun gboardCategoryIcon(categoryId: Int): ImageVector = when (categoryId) {
    0 -> Icons.Outlined.EmojiEmotions
    1 -> Icons.Outlined.EmojiPeople
    3 -> Icons.Outlined.Pets
    4 -> Icons.Outlined.EmojiFoodBeverage
    5 -> Icons.Outlined.DirectionsCar
    6 -> Icons.Outlined.SportsBaseball
    7 -> Icons.Outlined.Lightbulb
    8 -> Icons.Outlined.FavoriteBorder
    9 -> Icons.Outlined.Flag
    else -> Icons.Outlined.EmojiEmotions
}

private val EMOJIBASE_CDN_URLS = listOf(
    "https://cdn.jsdelivr.net/npm/emojibase-data@18.0.0/en/compact.json",
    "https://cdn.jsdelivr.net/npm/emojibase-data@latest/en/compact.json"
)

private const val EMOJI_CACHE_FILE = "emojibase_compact_v18_search.json"
private const val EMOJI_LEGACY_CACHE_FILE = "emojibase_compact_v18.json"
private const val EMOJI_SKIN_PREFS = "uchat_emoji_skin_prefs"
private const val EMOJI_RECENT_PREFS = "uchat_recent_emojis_prefs"
private const val EMOJI_RECENT_KEY = "recent_items_json"
private const val MAX_RECENT_EMOJIS = 32

private const val SECTION_RECENT = -100
private const val SECTION_FLASH = -3
private const val SECTION_NEON = -2
private const val SECTION_BIRTHDAY = -1

sealed interface EmojiCatalogState {
    data object Loading : EmojiCatalogState
    data class Ready(val categories: List<EmojiCategory>) : EmojiCatalogState
    data class Error(val message: String) : EmojiCatalogState
}

/**
 * Merges the bundled Gboard-style DefaultEmojiCatalog with online Emojibase metadata so:
 * - Every curated Gboard emoji appears immediately offline in exact order with skin tones.
 * - Emojibase search labels/tags enrich matching emojis and extra renderable emojis are appended.
 * - Zero duplicates exist within or across categories.
 */
private fun mergeWithDefaultCatalog(onlineCategories: List<EmojiCategory>): List<EmojiCategory> {
    if (onlineCategories.isEmpty()) return DefaultEmojiCatalog.categories
    val onlineLookup = HashMap<String, EmojiEntry>()
    val onlineByGroup = HashMap<Int, List<EmojiEntry>>()
    for (cat in onlineCategories) {
        onlineByGroup[cat.id] = cat.emojis
        for (entry in cat.emojis) {
            val normKey = entry.unicode.replace("\uFE0F", "")
            onlineLookup.putIfAbsent(normKey, entry)
        }
    }
    val globalSeen = HashSet<String>()
    return DefaultEmojiCatalog.categories.map { baseCat ->
        val merged = ArrayList<EmojiEntry>(baseCat.emojis.size + 64)
        for (baseEntry in baseCat.emojis) {
            val normKey = baseEntry.unicode.replace("\uFE0F", "")
            if (!globalSeen.add(normKey)) continue
            val online = onlineLookup[normKey]
            val combinedSearch = buildString {
                if (online != null && online.searchText.isNotBlank()) {
                    append(online.searchText)
                    append(' ')
                }
                append(baseEntry.searchText)
            }.trim()
            val skins = when {
                !baseEntry.skins.isNullOrEmpty() -> baseEntry.skins
                online != null && !online.skins.isNullOrEmpty() -> online.skins
                else -> null
            }
            merged.add(
                baseEntry.copy(
                    skins = skins,
                    searchText = combinedSearch
                )
            )
        }
        val extras = onlineByGroup[baseCat.id].orEmpty()
        for (extra in extras) {
            val normKey = extra.unicode.replace("\uFE0F", "")
            if (globalSeen.add(normKey)) {
                merged.add(extra)
            }
        }
        baseCat.copy(emojis = merged)
    }
}

object EmojiBaseRepository {
    private val _state = MutableStateFlow<EmojiCatalogState>(EmojiCatalogState.Ready(DefaultEmojiCatalog.categories))
    val state: StateFlow<EmojiCatalogState> = _state.asStateFlow()

    private val _recentEmojis = MutableStateFlow<List<String>>(emptyList())
    val recentEmojis: StateFlow<List<String>> = _recentEmojis.asStateFlow()

    private val isFetching = AtomicBoolean(false)

    @Volatile
    private var fullCatalogLoaded = false

    @Volatile
    private var recentsLoaded = false

    fun ensureRecentsLoaded(context: Context) {
        if (recentsLoaded) return
        synchronized(this) {
            if (recentsLoaded) return
            val prefs = context.applicationContext.getSharedPreferences(EMOJI_RECENT_PREFS, Context.MODE_PRIVATE)
            val raw = prefs.getString(EMOJI_RECENT_KEY, null)
            val parsed = if (!raw.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(raw)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optString(i, "")
                            if (item.isNotBlank()) add(item)
                        }
                    }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            _recentEmojis.value = parsed.distinct().take(MAX_RECENT_EMOJIS)
            recentsLoaded = true
        }
    }

    fun recordRecentEmoji(context: Context, value: String) {
        if (value.isBlank()) return
        ensureRecentsLoaded(context)
        val updated = buildList {
            add(value)
            for (item in _recentEmojis.value) {
                if (item != value && size < MAX_RECENT_EMOJIS) {
                    add(item)
                }
            }
        }
        _recentEmojis.value = updated
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        context.applicationContext
            .getSharedPreferences(EMOJI_RECENT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(EMOJI_RECENT_KEY, arr.toString())
            .apply()
    }

    suspend fun ensureLoaded(context: Context, forceRetry: Boolean = false) {
        ensureRecentsLoaded(context)
        if (fullCatalogLoaded && !forceRetry) return
        if (!isFetching.compareAndSet(false, true)) return
        try {
            val appCtx = context.applicationContext
            val result = withContext(Dispatchers.IO) {
                val cacheFile = File(appCtx.filesDir, EMOJI_CACHE_FILE)
                if (!forceRetry && cacheFile.exists() && cacheFile.length() > 10_000L) {
                    runCatching {
                        val parsed = parseCompactJson(cacheFile.readText())
                        if (parsed.isNotEmpty()) {
                            fullCatalogLoaded = true
                            return@withContext mergeWithDefaultCatalog(parsed)
                        }
                    }
                }
                // Show legacy cached file instantaneously while downloading fresh searchable metadata
                val legacyFile = File(appCtx.filesDir, EMOJI_LEGACY_CACHE_FILE)
                if (!forceRetry && legacyFile.exists() && legacyFile.length() > 10_000L) {
                    runCatching {
                        val parsedLegacy = parseCompactJson(legacyFile.readText())
                        if (parsedLegacy.isNotEmpty()) {
                            _state.value = EmojiCatalogState.Ready(mergeWithDefaultCatalog(parsedLegacy))
                        }
                    }
                }
                for (cdnUrl in EMOJIBASE_CDN_URLS) {
                    val json = downloadText(cdnUrl) ?: continue
                    val parsed = runCatching { parseCompactJson(json) }.getOrNull()
                    if (!parsed.isNullOrEmpty()) {
                        runCatching { cacheFile.writeText(json) }
                        fullCatalogLoaded = true
                        return@withContext mergeWithDefaultCatalog(parsed)
                    }
                }
                if (cacheFile.exists() && cacheFile.length() > 0L) {
                    runCatching { parseCompactJson(cacheFile.readText()) }
                        .getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                        ?.let { mergeWithDefaultCatalog(it) }
                } else {
                    null
                }
            }
            if (!result.isNullOrEmpty()) {
                _state.value = EmojiCatalogState.Ready(result)
            }
        } finally {
            isFetching.set(false)
        }
    }

    fun loadSkinPrefs(context: Context): Map<String, String> {
        val prefs = context.getSharedPreferences(EMOJI_SKIN_PREFS, Context.MODE_PRIVATE)
        val out = mutableMapOf<String, String>()
        prefs.all.forEach { (k, v) ->
            if (v is String && v.isNotBlank()) out[k] = v
        }
        return out
    }

    fun saveSkinPref(context: Context, baseUnicode: String, selectedUnicode: String) {
        context.getSharedPreferences(EMOJI_SKIN_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(baseUnicode, selectedUnicode)
            .apply()
    }

    private fun downloadText(urlString: String): String? {
        return runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Filters out unrenderable/subdivision-tag/broken multi-line ZWJ emoji sequences that
     * render as stacked boxes or 3 wrapped lines on Android system fonts.
     */
    private fun isRenderableEmoji(unicode: String, paint: Paint): Boolean {
        if (unicode.isEmpty()) return false
        // Reject subdivision tag flags (e.g. U+E0067..U+E007F) which commonly show broken glyphs/bars
        var idx = 0
        while (idx < unicode.length) {
            val cp = unicode.codePointAt(idx)
            if (cp in 0xE0020..0xE007F) return false
            idx += Character.charCount(cp)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Only reject sequences whose font glyph is missing; guard OEM font-table quirks
            val supported = runCatching { paint.hasGlyph(unicode) }.getOrDefault(true)
            if (!supported) {
                return false
            }
        }
        return true
    }

    internal fun parseCompactJsonForTest(rawJson: String): List<EmojiCategory> = parseCompactJson(rawJson)

    private fun parseCompactJson(rawJson: String): List<EmojiCategory> {
        val array = JSONArray(rawJson)
        val grouped = LinkedHashMap<Int, MutableList<EmojiEntry>>(EMOJI_CATEGORY_SPECS.size)
        val seenByGroup = LinkedHashMap<Int, HashSet<String>>(EMOJI_CATEGORY_SPECS.size)
        for (spec in EMOJI_CATEGORY_SPECS) {
            grouped[spec.id] = ArrayList()
            seenByGroup[spec.id] = HashSet()
        }
        val glyphPaint = Paint().apply { textSize = 48f }
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val group = if (item.has("group") && !item.isNull("group")) item.optInt("group", -1) else -1
            val bucket = grouped[group] ?: continue
            val seen = seenByGroup[group] ?: continue
            val unicode = item.optString("unicode", "")
            if (unicode.isEmpty() || unicode in seen || !isRenderableEmoji(unicode, glyphPaint)) continue

            val label = item.optString("label", "")
            val tagsArr = item.optJSONArray("tags")
            val tagsText = if (tagsArr != null && tagsArr.length() > 0) {
                buildString {
                    for (t in 0 until tagsArr.length()) {
                        if (t > 0) append(' ')
                        append(tagsArr.optString(t, ""))
                    }
                }
            } else {
                ""
            }
            val searchText = "$label $tagsText".trim().lowercase()

            val skinsArr = item.optJSONArray("skins")
            val skins = if (skinsArr != null && skinsArr.length() > 0) {
                val unique = LinkedHashSet<String>()
                unique.add(unicode)
                for (j in 0 until skinsArr.length()) {
                    val skinObj = skinsArr.optJSONObject(j) ?: continue
                    val skinChar = skinObj.optString("unicode", "")
                    if (skinChar.isNotEmpty() && isRenderableEmoji(skinChar, glyphPaint)) {
                        unique.add(skinChar)
                    }
                }
                if (unique.size > 1) unique.toList() else null
            } else {
                null
            }
            seen.add(unicode)
            bucket.add(EmojiEntry(unicode = unicode, skins = skins, searchText = searchText))
        }
        return EMOJI_CATEGORY_SPECS.mapNotNull { spec ->
            val items = grouped[spec.id]
            if (items.isNullOrEmpty()) null
            else EmojiCategory(
                id = spec.id,
                title = spec.title,
                iconEmoji = spec.iconEmoji,
                emojis = items
            )
        }
    }
}

/**
 * Inserts a Unicode emoji or special animated emoji token (`[ue:<id>]`) at the current cursor.
 */
fun insertEmojiIntoTextField(value: TextFieldValue, emoji: String, maxLength: Int = 4000): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val next = text.substring(0, start) + emoji + text.substring(end)
    if (next.length > maxLength) return value
    val cursor = start + emoji.length
    return TextFieldValue(text = next, selection = TextRange(cursor))
}

/**
 * Deletes the selected range, a full `[ue:<id>]` animated emoji token if the cursor sits right
 * after it, or the single grapheme cluster before the cursor.
 */
fun deletePreviousGrapheme(value: TextFieldValue): TextFieldValue {
    val text = value.text
    if (text.isEmpty()) return value
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    if (start != end) {
        val next = text.removeRange(start, end)
        return TextFieldValue(text = next, selection = TextRange(start))
    }
    if (start == 0) return value

    if (text[start - 1] == ']') {
        val tokenStart = text.lastIndexOf("[ue:", start - 1)
        if (tokenStart >= 0) {
            val candidate = text.substring(tokenStart, start)
            if (SpecialEmojiCatalog.isSpecialEmojiToken(candidate)) {
                val next = text.removeRange(tokenStart, start)
                return TextFieldValue(text = next, selection = TextRange(tokenStart))
            }
        }
    }

    val deleteFrom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val iter = android.icu.text.BreakIterator.getCharacterInstance()
        iter.setText(text)
        iter.preceding(start).takeIf { it != android.icu.text.BreakIterator.DONE } ?: (start - 1)
    } else {
        val iter = BreakIterator.getCharacterInstance()
        iter.setText(text)
        iter.preceding(start).takeIf { it != BreakIterator.DONE } ?: (start - 1)
    }
    val safeFrom = deleteFrom.coerceIn(0, start)
    val next = text.removeRange(safeFrom, start)
    return TextFieldValue(text = next, selection = TextRange(safeFrom))
}

private class SkinTonePopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = (anchorBounds.left + anchorBounds.width / 2 - popupContentSize.width / 2)
            .coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))
        val aboveY = anchorBounds.top - popupContentSize.height - gapPx
        val y = if (aboveY >= marginPx) {
            aboveY
        } else {
            (anchorBounds.bottom + gapPx)
                .coerceIn(marginPx, (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
        }
        return IntOffset(x, y)
    }
}

private val EMOJI_CELL_SHAPE = RoundedCornerShape(10.dp)
private val PREVIEW_BADGE_SHAPE = RoundedCornerShape(10.dp)
private val EMOJI_GLYPH_STYLE = TextStyle(
    fontSize = 25.sp,
    textAlign = TextAlign.Center,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)
private val EMOJI_POPUP_GLYPH_STYLE = TextStyle(
    fontSize = 26.sp,
    textAlign = TextAlign.Center,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

@Composable
private fun UnicodeEmojiCell(
    emoji: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        BasicText(
            text = emoji,
            style = EMOJI_GLYPH_STYLE,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
private fun SpecialEmojiCell(
    def: SpecialEmojiDef,
    timeSecProvider: () -> Float,
    onClick: () -> Unit,
    sharedStrokePaint: Paint,
    sharedFillPaint: Paint,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .clickable(role = Role.Button, onClickLabel = def.label, onClick = onClick)
            .testTag("special_emoji_${def.id}")
    ) {
        SpecialAnimatedEmoji(
            def = def,
            timeSecProvider = timeSecProvider,
            size = 38.dp,
            sharedStrokePaint = sharedStrokePaint,
            sharedFillPaint = sharedFillPaint
        )
    }
}

/**
 * High-performance, zero-jank Telegram/Gboard-style Emoji picker:
 * - Draw-phase-only animation clock so all 129 special animated emojis animate at 60/120fps
 *   with ZERO LazyVerticalGrid recompositions per frame.
 * - Instant starter emojis + disk cache + MainActivity preloading.
 * - Filters broken multi-line/unsupported ZWJ & tag sequences and locks every Unicode emoji to 1 line.
 * - Supports transparent bottom inset padding so emojis visibly scroll behind the floating glass
 *   tab pill and transparent 3-button system navigation bar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiBasePicker(
    onEmojiSelected: (String) -> Unit,
    onBackspace: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    contentBottomPadding: Dp = 18.dp,
    showBackspaceInTopBar: Boolean = true,
    transparentBackground: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val isDark = LocalUChatColors.current.isDarkTheme
    val catalogState by EmojiBaseRepository.state.collectAsState()
    val recentItems by EmojiBaseRepository.recentEmojis.collectAsState()
    val gridState = rememberLazyGridState()
    val searchFocusRequester = remember { FocusRequester() }
    val clockState = rememberSpecialEmojiClockState()
    val lastIdleClock = remember { FloatArray(1) }
    // Freeze special emoji Canvas redraws while actively scrolling so 100% of frame budget drives silky scrolling
    val clockProvider = remember(clockState, gridState) {
        {
            if (gridState.isScrollInProgress) {
                lastIdleClock[0]
            } else {
                val now = clockState.value
                lastIdleClock[0] = now
                now
            }
        }
    }
    val sharedStrokePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
    }
    val sharedFillPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
            style = Paint.Style.FILL
        }
    }
    val sharedSkinTriPath = remember { Path() }

    val skinPrefs = remember(context) {
        mutableStateMapOf<String, String>().apply {
            putAll(EmojiBaseRepository.loadSkinPrefs(context))
        }
    }
    var activeSkinPopupKey by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }

    val trimmedQuery = searchQuery.trim().lowercase()
    val isSearching = trimmedQuery.isNotEmpty()

    LaunchedEffect(Unit) {
        EmojiBaseRepository.ensureRecentsLoaded(context)
        EmojiBaseRepository.ensureLoaded(context)
    }

    val emitEmoji: (String) -> Unit = remember(context, onEmojiSelected) {
        { value ->
            EmojiBaseRepository.recordRecentEmoji(context, value)
            onEmojiSelected(value)
        }
    }

    val containerBg = if (transparentBackground) Color.Transparent else MaterialTheme.colorScheme.surface
    val pillBg = if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.06f)
    val activeChipBg = if (isDark) Color(0xFFC2D7FF) else MaterialTheme.colorScheme.primaryContainer
    val activeChipTint = if (isDark) Color(0xFF0A2458) else MaterialTheme.colorScheme.onPrimaryContainer
    val inactiveIconTint = if (isDark) Color(0xFFB4BAC2) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(containerBg)
            .testTag("emojibase_picker")
    ) {
        val loadedCategories = remember(catalogState) {
            (catalogState as? EmojiCatalogState.Ready)?.categories?.distinctBy { it.id }.orEmpty()
        }
        val birthdayAll = remember { SpecialEmojiCatalog.candleNumbers + SpecialEmojiCatalog.birthdayIcons }

        val safeRecents = remember(recentItems) { recentItems.distinct() }
        val (headerIndices, totalGridItems) = remember(safeRecents, loadedCategories) {
            val map = LinkedHashMap<Int, Int>()
            var idx = 0
            if (safeRecents.isNotEmpty()) {
                map[SECTION_RECENT] = idx
                idx += 1 + safeRecents.size
            }
            for (cat in loadedCategories) {
                map[cat.id] = idx
                idx += 1 + cat.emojis.size
            }
            map[SECTION_FLASH] = idx
            idx += 1 + SpecialEmojiCatalog.flashLetters.size
            map[SECTION_NEON] = idx
            idx += 1 + SpecialEmojiCatalog.neonLetters.size
            map[SECTION_BIRTHDAY] = idx
            idx += 1 + birthdayAll.size
            map to idx
        }

        val activeSectionId by remember(safeRecents, headerIndices, loadedCategories) {
            derivedStateOf {
                val firstVisible = gridState.firstVisibleItemIndex
                var activeId = when {
                    safeRecents.isNotEmpty() -> SECTION_RECENT
                    loadedCategories.isNotEmpty() -> loadedCategories.first().id
                    else -> SECTION_FLASH
                }
                for ((secId, hIdx) in headerIndices) {
                    if (firstVisible >= hIdx) activeId = secId else break
                }
                activeId
            }
        }

        // Telegram-style 2-row header:
        // Row 1: [🕒] [ capsule: outlined category icons ] [ glowing blue Flash A ] [ Neon B ] [ Birthday 2 ]
        // Row 2: [ full-width rounded 🔍 Search bar ]
        val capsuleBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
        val searchPillBg = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.055f)
        val clockRingColor = if (isDark) Color.White.copy(alpha = 0.90f) else MaterialTheme.colorScheme.primary
        val activeCapsulePillBg = if (isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        val activeCapsuleIconTint = if (isDark) Color.White else MaterialTheme.colorScheme.primary
        val capsuleIconTint = if (isDark) Color(0xFF9EA4AD) else MaterialTheme.colorScheme.onSurfaceVariant

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Clock circle -> Special pack previews (exact Flash A, Neon B, Birthday 2) -> monochrome icon capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val recentSelected = activeSectionId == SECTION_RECENT
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (recentSelected) capsuleBg else Color.Transparent)
                        .then(
                            if (recentSelected) {
                                Modifier.border(1.25.dp, clockRingColor.copy(alpha = 0.55f), CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.Button, onClickLabel = "Recent emojis") {
                            activeSkinPopupKey = null
                            val target = (headerIndices[SECTION_RECENT] ?: 0).coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
                            scope.launch { runCatching { gridState.scrollToItem(target) } }
                        }
                        .testTag("emoji_cat_tab_recent")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Recent emojis",
                        tint = if (recentSelected) clockRingColor else capsuleIconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // Special pack previews placed directly after Recent (exact Flash A emoji with no blue square box, Neon B, Birthday 2)
                val specialTabSpecs = remember {
                    listOfNotNull(
                        SpecialEmojiCatalog.findById("fl_a")?.let { Triple(SECTION_FLASH, it, "Flash Letters") },
                        SpecialEmojiCatalog.findById("ne_b")?.let { Triple(SECTION_NEON, it, "Glowing Neon Letters") },
                        SpecialEmojiCatalog.findById("bd_2")?.let { Triple(SECTION_BIRTHDAY, it, "Birthday Collection") }
                    )
                }
                specialTabSpecs.forEach { (secId, previewDef, label) ->
                    val selected = activeSectionId == secId
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(PREVIEW_BADGE_SHAPE)
                            .background(if (selected) activeCapsulePillBg else Color.Transparent)
                            .then(
                                if (selected) {
                                    Modifier.border(1.dp, activeCapsuleIconTint.copy(alpha = 0.35f), PREVIEW_BADGE_SHAPE)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(role = Role.Button, onClickLabel = label) {
                                activeSkinPopupKey = null
                                val target = (headerIndices[secId] ?: 0).coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
                                scope.launch { runCatching { gridState.scrollToItem(target) } }
                            }
                            .testTag("emoji_cat_tab_special_$secId")
                    ) {
                        SpecialAnimatedEmoji(
                            def = previewDef,
                            timeSecProvider = clockProvider,
                            size = 28.dp,
                            sharedStrokePaint = sharedStrokePaint,
                            sharedFillPaint = sharedFillPaint
                        )
                    }
                }

                // Rounded capsule pill holding the clean monochrome outlined category icons
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(capsuleBg)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    loadedCategories.forEach { cat ->
                        val selected = cat.id == activeSectionId
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (selected) activeCapsulePillBg else Color.Transparent)
                                .clickable(role = Role.Button, onClickLabel = cat.title) {
                                    activeSkinPopupKey = null
                                    val targetIdx = (headerIndices[cat.id] ?: 0).coerceIn(0, (totalGridItems - 1).coerceAtLeast(0))
                                    scope.launch { runCatching { gridState.scrollToItem(targetIdx) } }
                                }
                                .testTag("emoji_cat_tab_${cat.id}")
                        ) {
                            Icon(
                                imageVector = gboardCategoryIcon(cat.id),
                                contentDescription = cat.title,
                                tint = if (selected) activeCapsuleIconTint else capsuleIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Row 2: Full-width Telegram-style rounded Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(searchPillBg)
                    .padding(horizontal = 12.dp)
                    .testTag("emoji_picker_search_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBackClick != null && (isSearching || searchFocused || showBackspaceInTopBar)) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (isDark) Color(0xFFE3E7EC) else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .size(19.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = "Back") {
                                activeSkinPopupKey = null
                                if (isSearching || searchFocused) {
                                    searchQuery = ""
                                    searchFocused = false
                                    focusManager.clearFocus()
                                } else {
                                    onBackClick()
                                }
                            }
                            .testTag("emoji_picker_back_btn")
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search emojis",
                        tint = capsuleIconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.weight(1f)
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search",
                            color = capsuleIconTint,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it.take(40) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
                            .onFocusChanged { searchFocused = it.isFocused }
                            .testTag("emoji_picker_search_input")
                    )
                }

                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = capsuleIconTint,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { searchQuery = "" }
                            .testTag("emoji_picker_search_clear")
                    )
                } else if (showBackspaceInTopBar && onBackspace != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Delete",
                        tint = capsuleIconTint,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .clickable { onBackspace() }
                            .testTag("emoji_picker_backspace_btn")
                    )
                }
            }
        }

        val triangleColor = if (isDark) {
            Color.White.copy(alpha = 0.28f)
        } else {
            Color(0xFFC4C7CC)
        }
        val gapPx = remember(density) { with(density) { 8.dp.roundToPx() } }
        val marginPx = remember(density) { with(density) { 8.dp.roundToPx() } }
        val popupPositionProvider = remember(gapPx, marginPx) {
            SkinTonePopupPositionProvider(gapPx = gapPx, marginPx = marginPx)
        }

        val filteredFlash = remember(trimmedQuery) {
            if (trimmedQuery.isEmpty()) SpecialEmojiCatalog.flashLetters
            else SpecialEmojiCatalog.flashLetters.filter {
                it.label.lowercase().contains(trimmedQuery) ||
                    it.keywords.lowercase().contains(trimmedQuery) ||
                    it.fallbackText.lowercase() == trimmedQuery
            }
        }
        val filteredNeon = remember(trimmedQuery) {
            if (trimmedQuery.isEmpty()) SpecialEmojiCatalog.neonLetters
            else SpecialEmojiCatalog.neonLetters.filter {
                it.label.lowercase().contains(trimmedQuery) ||
                    it.keywords.lowercase().contains(trimmedQuery) ||
                    it.fallbackText.lowercase() == trimmedQuery
            }
        }
        val filteredBirthday = remember(trimmedQuery, birthdayAll) {
            if (trimmedQuery.isEmpty()) birthdayAll
            else birthdayAll.filter {
                it.label.lowercase().contains(trimmedQuery) ||
                    it.keywords.lowercase().contains(trimmedQuery) ||
                    it.fallbackText == trimmedQuery
            }
        }
        val filteredCategories = remember(trimmedQuery, loadedCategories) {
            if (trimmedQuery.isEmpty()) {
                loadedCategories.map { cat -> cat.copy(emojis = cat.emojis.distinctBy { it.unicode }) }
            } else {
                loadedCategories.mapNotNull { cat ->
                    val matches = cat.emojis.filter {
                        it.searchText.contains(trimmedQuery) || it.unicode == trimmedQuery
                    }.distinctBy { it.unicode }
                    if (matches.isEmpty()) null else cat.copy(emojis = matches)
                }
            }
        }

        val flingDecay = rememberSplineBasedDecay<Float>()
        val boostedFlingBehavior = remember(flingDecay) {
            object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                    if (kotlin.math.abs(initialVelocity) <= 40f) return initialVelocity
                    val boostedVelocity = (initialVelocity * 1.65f).coerceIn(-18000f, 18000f)
                    var lastValue = 0f
                    var velocityLeft = boostedVelocity
                    AnimationState(
                        initialValue = 0f,
                        initialVelocity = boostedVelocity
                    ).animateDecay(flingDecay) {
                        val delta = value - lastValue
                        val consumed = scrollBy(delta)
                        lastValue = value
                        velocityLeft = velocity
                        if (kotlin.math.abs(delta - consumed) > 0.5f) {
                            cancelAnimation()
                        }
                    }
                    return velocityLeft
                }
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(8),
            flingBehavior = boostedFlingBehavior,
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 2.dp, bottom = contentBottomPadding),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("emojibase_grid")
        ) {
            // 1. Recently used
            if (!isSearching && safeRecents.isNotEmpty()) {
                item(
                    key = "header_recent",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header"
                ) {
                    SectionHeaderLabel("Recently used")
                }
                items(
                    items = safeRecents,
                    key = { "recent_$it" },
                    contentType = { if (SpecialEmojiCatalog.findByToken(it) != null) "special" else "unicode" }
                ) { itemValue ->
                    val specialDef = SpecialEmojiCatalog.findByToken(itemValue)
                    if (specialDef != null) {
                        SpecialEmojiCell(
                            def = specialDef,
                            timeSecProvider = clockProvider,
                            sharedStrokePaint = sharedStrokePaint,
                            sharedFillPaint = sharedFillPaint,
                            onClick = {
                                activeSkinPopupKey = null
                                emitEmoji(specialDef.token)
                            }
                        )
                    } else {
                        UnicodeEmojiCell(
                            emoji = itemValue,
                            onClick = {
                                activeSkinPopupKey = null
                                emitEmoji(itemValue)
                            }
                        )
                    }
                }
            }

            // 2. All 9 Gboard-style Unicode categories (Smileys & Emotion through Country Flags)
            when (val state = catalogState) {
                is EmojiCatalogState.Loading -> {
                    item(key = "unicode_loading", span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Loading all emojis...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is EmojiCatalogState.Error -> {
                    item(key = "unicode_error", span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    scope.launch { EmojiBaseRepository.ensureLoaded(context, forceRetry = true) }
                                }
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
                is EmojiCatalogState.Ready -> {
                    filteredCategories.forEach { cat ->
                        item(
                            key = "header_${cat.id}",
                            span = { GridItemSpan(maxLineSpan) },
                            contentType = "header"
                        ) {
                            SectionHeaderLabel(cat.title)
                        }
                        items(
                            items = cat.emojis,
                            key = { entry -> "${cat.id}_${entry.unicode}" },
                            contentType = { entry ->
                                if (!entry.skins.isNullOrEmpty() && entry.skins.size > 1) "unicode_skin" else "unicode"
                            }
                        ) { entry ->
                            val skins = entry.skins
                            val hasSkins = skins != null && skins.size > 1
                            if (!hasSkins) {
                                UnicodeEmojiCell(
                                    emoji = entry.unicode,
                                    onClick = {
                                        activeSkinPopupKey = null
                                        emitEmoji(entry.unicode)
                                    }
                                )
                            } else {
                                val itemKey = "${cat.id}_${entry.unicode}"
                                val displayedChar = skinPrefs[entry.unicode] ?: entry.unicode
                                val popupOpen = activeSkinPopupKey == itemKey

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .then(
                                            if (popupOpen) {
                                                Modifier
                                                    .clip(EMOJI_CELL_SHAPE)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .drawBehind {
                                            val triSize = 4.5.dp.toPx()
                                            val pad = 3.dp.toPx()
                                            sharedSkinTriPath.reset()
                                            sharedSkinTriPath.moveTo(size.width - pad, size.height - pad)
                                            sharedSkinTriPath.lineTo(size.width - pad - triSize, size.height - pad)
                                            sharedSkinTriPath.lineTo(size.width - pad, size.height - pad - triSize)
                                            sharedSkinTriPath.close()
                                            drawPath(path = sharedSkinTriPath, color = triangleColor)
                                        }
                                        .combinedClickable(
                                            role = Role.Button,
                                            onClick = {
                                                activeSkinPopupKey = if (popupOpen) null else itemKey
                                            },
                                            onLongClick = { activeSkinPopupKey = itemKey }
                                        )
                                ) {
                                    BasicText(
                                        text = displayedChar,
                                        style = EMOJI_GLYPH_STYLE,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip
                                    )

                                    if (popupOpen) {
                                        Popup(
                                            popupPositionProvider = popupPositionProvider,
                                            onDismissRequest = { activeSkinPopupKey = null },
                                            properties = PopupProperties(focusable = true)
                                        ) {
                                            val cols = skins.size.coerceAtMost(6)
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                shadowElevation = 10.dp,
                                                modifier = Modifier
                                                    .widthIn(max = (cols * 44 + 12).dp)
                                                    .testTag("emoji_skin_tone_popup")
                                            ) {
                                                val rows = skins.chunked(cols)
                                                Column(
                                                    modifier = Modifier.padding(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    rows.forEach { rowItems ->
                                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            rowItems.forEach { variant ->
                                                                val isActive = variant == displayedChar
                                                                Box(
                                                                    contentAlignment = Alignment.Center,
                                                                    modifier = Modifier
                                                                        .size(42.dp)
                                                                        .clip(RoundedCornerShape(10.dp))
                                                                        .background(
                                                                            if (isActive) {
                                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                                            } else {
                                                                                Color.Transparent
                                                                            }
                                                                        )
                                                                        .clickable {
                                                                            skinPrefs[entry.unicode] = variant
                                                                            EmojiBaseRepository.saveSkinPref(
                                                                                context,
                                                                                entry.unicode,
                                                                                variant
                                                                            )
                                                                            activeSkinPopupKey = null
                                                                            emitEmoji(variant)
                                                                        }
                                                                ) {
                                                                    BasicText(
                                                                        text = variant,
                                                                        style = EMOJI_POPUP_GLYPH_STYLE,
                                                                        maxLines = 1,
                                                                        softWrap = false,
                                                                        overflow = TextOverflow.Clip
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Special animated emojis placed below Country Flags: Flash Letters, Glowing Neon, Birthday Collection
            if (filteredFlash.isNotEmpty()) {
                item(
                    key = "header_flash",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header"
                ) {
                    SectionHeaderLabel("Flash Letters (A–Z)")
                }
                items(
                    items = filteredFlash,
                    key = { "fl_${it.id}" },
                    contentType = { "special" }
                ) { def ->
                    SpecialEmojiCell(
                        def = def,
                        timeSecProvider = clockProvider,
                        sharedStrokePaint = sharedStrokePaint,
                        sharedFillPaint = sharedFillPaint,
                        onClick = {
                            activeSkinPopupKey = null
                            emitEmoji(def.token)
                        }
                    )
                }
            }

            if (filteredNeon.isNotEmpty()) {
                item(
                    key = "header_neon",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header"
                ) {
                    SectionHeaderLabel("Glowing Neon Letters (A–Z)")
                }
                items(
                    items = filteredNeon,
                    key = { "ne_${it.id}" },
                    contentType = { "special" }
                ) { def ->
                    SpecialEmojiCell(
                        def = def,
                        timeSecProvider = clockProvider,
                        sharedStrokePaint = sharedStrokePaint,
                        sharedFillPaint = sharedFillPaint,
                        onClick = {
                            activeSkinPopupKey = null
                            emitEmoji(def.token)
                        }
                    )
                }
            }

            if (filteredBirthday.isNotEmpty()) {
                item(
                    key = "header_birthday",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "header"
                ) {
                    SectionHeaderLabel("Birthday Collection")
                }
                items(
                    items = filteredBirthday,
                    key = { "bd_${it.id}" },
                    contentType = { "special" }
                ) { def ->
                    SpecialEmojiCell(
                        def = def,
                        timeSecProvider = clockProvider,
                        sharedStrokePaint = sharedStrokePaint,
                        sharedFillPaint = sharedFillPaint,
                        onClick = {
                            activeSkinPopupKey = null
                            emitEmoji(def.token)
                        }
                    )
                }
            }

            if (isSearching && filteredFlash.isEmpty() && filteredNeon.isEmpty() && filteredBirthday.isEmpty() && filteredCategories.isEmpty()) {
                item(key = "no_search_results", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "No emojis found for \"$searchQuery\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeaderLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 4.dp)
    )
}
