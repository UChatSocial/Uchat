package com.example.ui.components

import android.content.Context
import android.os.Build
import android.text.TextUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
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

data class EmojiEntry(
    val unicode: String,
    val skins: List<String>? = null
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
    EmojiCategorySpec(0, "Smileys and emotions", "😀"),
    EmojiCategorySpec(1, "People", "👋"),
    EmojiCategorySpec(3, "Animals and nature", "🐶"),
    EmojiCategorySpec(4, "Food and drink", "🍔"),
    EmojiCategorySpec(5, "Travel and places", "✈️"),
    EmojiCategorySpec(6, "Activities", "⚽"),
    EmojiCategorySpec(7, "Objects", "💡"),
    EmojiCategorySpec(8, "Symbols", "❤️"),
    EmojiCategorySpec(9, "Flags", "🏁")
)

private val EMOJIBASE_CDN_URLS = listOf(
    "https://cdn.jsdelivr.net/npm/emojibase-data@18.0.0/en/compact.json",
    "https://cdn.jsdelivr.net/npm/emojibase-data@latest/en/compact.json"
)

private const val EMOJI_CACHE_FILE = "emojibase_compact_v18.json"
private const val EMOJI_SKIN_PREFS = "uchat_emoji_skin_prefs"

sealed interface EmojiCatalogState {
    data object Loading : EmojiCatalogState
    data class Ready(val categories: List<EmojiCategory>) : EmojiCatalogState
    data class Error(val message: String) : EmojiCatalogState
}

object EmojiBaseRepository {
    private val _state = MutableStateFlow<EmojiCatalogState>(EmojiCatalogState.Loading)
    val state: StateFlow<EmojiCatalogState> = _state.asStateFlow()

    @Volatile
    private var isFetching = false

    suspend fun ensureLoaded(context: Context, forceRetry: Boolean = false) {
        val current = _state.value
        if (current is EmojiCatalogState.Ready && current.categories.isNotEmpty() && !forceRetry) return
        if (isFetching) return
        isFetching = true
        if (current !is EmojiCatalogState.Ready) {
            _state.value = EmojiCatalogState.Loading
        }
        try {
            val appCtx = context.applicationContext
            val result = withContext(Dispatchers.IO) {
                val cacheFile = File(appCtx.filesDir, EMOJI_CACHE_FILE)
                if (!forceRetry && cacheFile.exists() && cacheFile.length() > 10_000L) {
                    runCatching {
                        val parsed = parseCompactJson(cacheFile.readText())
                        if (parsed.isNotEmpty()) return@withContext parsed
                    }
                }
                for (cdnUrl in EMOJIBASE_CDN_URLS) {
                    val json = downloadText(cdnUrl) ?: continue
                    val parsed = runCatching { parseCompactJson(json) }.getOrNull()
                    if (!parsed.isNullOrEmpty()) {
                        runCatching { cacheFile.writeText(json) }
                        return@withContext parsed
                    }
                }
                // Last-resort cache read if retry failed offline
                if (cacheFile.exists() && cacheFile.length() > 0L) {
                    runCatching { parseCompactJson(cacheFile.readText()) }
                        .getOrNull()
                        ?.takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
            _state.value = if (!result.isNullOrEmpty()) {
                EmojiCatalogState.Ready(result)
            } else {
                EmojiCatalogState.Error("Couldn't load emojis. Check your internet connection.")
            }
        } finally {
            isFetching = false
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

    private fun parseCompactJson(rawJson: String): List<EmojiCategory> {
        val array = JSONArray(rawJson)
        val grouped = LinkedHashMap<Int, MutableList<EmojiEntry>>(EMOJI_CATEGORY_SPECS.size)
        for (spec in EMOJI_CATEGORY_SPECS) {
            grouped[spec.id] = ArrayList()
        }
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val group = if (item.has("group") && !item.isNull("group")) item.optInt("group", -1) else -1
            val bucket = grouped[group] ?: continue
            val unicode = item.optString("unicode", "")
            if (unicode.isEmpty()) continue

            val skinsArr = item.optJSONArray("skins")
            val skins = if (skinsArr != null && skinsArr.length() > 0) {
                val unique = LinkedHashSet<String>()
                unique.add(unicode)
                for (j in 0 until skinsArr.length()) {
                    val skinObj = skinsArr.optJSONObject(j) ?: continue
                    val skinChar = skinObj.optString("unicode", "")
                    if (skinChar.isNotEmpty()) unique.add(skinChar)
                }
                if (unique.size > 1) unique.toList() else null
            } else {
                null
            }
            bucket.add(EmojiEntry(unicode = unicode, skins = skins))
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
 * Inserts a Unicode emoji at the current selection/cursor position inside a [TextFieldValue].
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
 * Deletes the selected range or the single grapheme cluster before the cursor (safely removes
 * compound ZWJ/flag/skin-tone emojis in one tap).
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

/**
 * Full Emojibase v18 Unicode Emoji picker with the 9 categories, 8-column responsive grid,
 * corner triangle indicator on emojis with skin-tone variants, and floating skin-tone selector.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiBasePicker(
    onEmojiSelected: (String) -> Unit,
    onBackspace: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val catalogState by EmojiBaseRepository.state.collectAsState()
    val gridState = rememberLazyGridState()
    val skinPrefs = remember(context) {
        mutableStateMapOf<String, String>().apply {
            putAll(EmojiBaseRepository.loadSkinPrefs(context))
        }
    }
    var activeSkinPopupKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        EmojiBaseRepository.ensureLoaded(context)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .testTag("emojibase_picker")
    ) {
        when (val state = catalogState) {
            is EmojiCatalogState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Loading emojis...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is EmojiCatalogState.Error -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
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
                val categories = state.categories
                val headerIndices = remember(categories) {
                    val map = LinkedHashMap<Int, Int>(categories.size)
                    var idx = 0
                    for (cat in categories) {
                        map[cat.id] = idx
                        idx += 1 + cat.emojis.size
                    }
                    map
                }

                val activeCategoryId by remember(categories, headerIndices) {
                    derivedStateOf {
                        val firstVisible = gridState.firstVisibleItemIndex
                        var activeId = categories.firstOrNull()?.id ?: 0
                        for (cat in categories) {
                            val hIdx = headerIndices[cat.id] ?: continue
                            if (firstVisible >= hIdx) {
                                activeId = cat.id
                            } else {
                                break
                            }
                        }
                        activeId
                    }
                }

                // Compact category jump strip (+ optional backspace button for chat composer)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        categories.forEach { cat ->
                            val selected = cat.id == activeCategoryId
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        else Color.Transparent
                                    )
                                    .clickable(onClickLabel = cat.title) {
                                        activeSkinPopupKey = null
                                        val targetIdx = headerIndices[cat.id] ?: 0
                                        scope.launch {
                                            gridState.scrollToItem(targetIdx)
                                        }
                                    }
                                    .testTag("emoji_cat_tab_${cat.id}")
                            ) {
                                Text(
                                    text = cat.iconEmoji,
                                    fontSize = 18.sp
                                )
                            }
                        }
                    }
                    if (onBackspace != null) {
                        IconButton(
                            onClick = onBackspace,
                            modifier = Modifier.testTag("emoji_picker_backspace_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = LocalUChatColors.current.divider.copy(alpha = 0.6f))

                val triangleColor = if (LocalUChatColors.current.isDarkTheme) {
                    Color.White.copy(alpha = 0.34f)
                } else {
                    Color(0xFFC4C7CC)
                }
                val gapPx = remember(density) { with(density) { 8.dp.roundToPx() } }
                val marginPx = remember(density) { with(density) { 8.dp.roundToPx() } }
                val popupPositionProvider = remember(gapPx, marginPx) {
                    SkinTonePopupPositionProvider(gapPx = gapPx, marginPx = marginPx)
                }

                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(8),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("emojibase_grid")
                ) {
                    categories.forEach { cat ->
                        item(
                            key = "header_${cat.id}",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = cat.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 4.dp, top = 10.dp, bottom = 6.dp)
                            )
                        }
                        items(
                            items = cat.emojis,
                            key = { entry -> "${cat.id}_${entry.unicode}" }
                        ) { entry ->
                            val itemKey = "${cat.id}_${entry.unicode}"
                            val hasSkins = !entry.skins.isNullOrEmpty() && entry.skins.size > 1
                            val displayedChar = skinPrefs[entry.unicode] ?: entry.unicode
                            val popupOpen = activeSkinPopupKey == itemKey && hasSkins

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (popupOpen) MaterialTheme.colorScheme.surfaceVariant
                                        else Color.Transparent
                                    )
                                    .drawBehind {
                                        if (hasSkins) {
                                            val triSize = 5.dp.toPx()
                                            val pad = 3.dp.toPx()
                                            val path = Path().apply {
                                                moveTo(size.width - pad, size.height - pad)
                                                lineTo(size.width - pad - triSize, size.height - pad)
                                                lineTo(size.width - pad, size.height - pad - triSize)
                                                close()
                                            }
                                            drawPath(path = path, color = triangleColor)
                                        }
                                    }
                                    .combinedClickable(
                                        role = Role.Button,
                                        onClick = {
                                            if (hasSkins) {
                                                activeSkinPopupKey = if (popupOpen) null else itemKey
                                            } else {
                                                activeSkinPopupKey = null
                                                onEmojiSelected(displayedChar)
                                            }
                                        },
                                        onLongClick = if (hasSkins) {
                                            { activeSkinPopupKey = itemKey }
                                        } else {
                                            null
                                        }
                                    )
                            ) {
                                Text(
                                    text = displayedChar,
                                    fontSize = 25.sp,
                                    textAlign = TextAlign.Center
                                )

                                if (popupOpen && entry.skins != null) {
                                    Popup(
                                        popupPositionProvider = popupPositionProvider,
                                        onDismissRequest = { activeSkinPopupKey = null },
                                        properties = PopupProperties(focusable = true)
                                    ) {
                                        val cols = entry.skins.size.coerceAtMost(6)
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            shadowElevation = 10.dp,
                                            modifier = Modifier
                                                .widthIn(max = (cols * 44 + 12).dp)
                                                .testTag("emoji_skin_tone_popup")
                                        ) {
                                            val rows = entry.skins.chunked(cols)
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
                                                                        onEmojiSelected(variant)
                                                                    }
                                                            ) {
                                                                Text(
                                                                    text = variant,
                                                                    fontSize = 26.sp,
                                                                    textAlign = TextAlign.Center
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
    }
}
