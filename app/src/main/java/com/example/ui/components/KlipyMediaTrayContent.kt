package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.klipy.KlipyClient
import com.example.data.klipy.KlipyMediaItem
import com.example.data.klipy.KlipyMediaKind
import com.example.ui.theme.LocalUChatColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val GifQuickCategories = listOf(
    "Trending", "Haha", "Love", "Congrats", "Sad", "Cool", "Dance", "Thanks"
)

private val StickerQuickCategories = listOf(
    "Trending", "Hello", "Love", "Haha", "Angry", "Cute", "Party"
)

private val GifTrendingFallbackQueries = listOf(
    "funny", "happy", "love", "reaction", "dance", "party",
    "cool", "wow", "cute", "excited", "laugh", "hello", "clap", "cat"
)

private val StickerTrendingFallbackQueries = listOf(
    "happy", "love", "cute", "funny", "hello", "party",
    "cat", "dance", "cool", "heart", "wow", "sad", "wink", "hug"
)

private fun prewarmThumbnails(context: Context, items: List<KlipyMediaItem>) {
    if (items.isEmpty()) return
    val appCtx = context.applicationContext
    val imageLoader = UChatGifImageLoader.get(appCtx)
    items.take(12).forEach { item ->
        val request = ImageRequest.Builder(appCtx)
            .data(item.previewUrl)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
        imageLoader.enqueue(request)
    }
}

@Composable
fun KlipyMediaTrayContent(
    kind: KlipyMediaKind,
    customerId: String,
    onSelectItem: (KlipyMediaItem) -> Unit,
    contentBottomPadding: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val categories = if (kind == KlipyMediaKind.GIFS) GifQuickCategories else StickerQuickCategories
    val fallbackQueries = if (kind == KlipyMediaKind.GIFS) {
        GifTrendingFallbackQueries
    } else {
        StickerTrendingFallbackQueries
    }

    val initialCached = remember(kind) { KlipyClient.peekCachedTrending(kind) }

    var searchQuery by remember(kind) { mutableStateOf("") }
    var selectedCategory by remember(kind) { mutableStateOf("Trending") }
    var items by remember(kind) { mutableStateOf(initialCached?.items.orEmpty()) }
    var loadedQueryKey by remember(kind) { mutableStateOf(if (initialCached != null) "" else null as String?) }
    var currentPage by remember(kind) { mutableIntStateOf(initialCached?.currentPage ?: 1) }
    var hasNext by remember(kind) { mutableStateOf(initialCached?.hasNext ?: true) }
    var isLoading by remember(kind) { mutableStateOf(false) }
    var isLoadingMore by remember(kind) { mutableStateOf(false) }
    var errorMessage by remember(kind) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(kind) { mutableStateOf<String?>(null) }
    var retryToken by remember(kind) { mutableIntStateOf(0) }
    var loadMoreRetryTick by remember(kind) { mutableIntStateOf(0) }
    var activeFallbackIdx by remember(kind) { mutableIntStateOf(-1) }
    var fallbackExhausted by remember(kind) { mutableStateOf(false) }
    var consecutiveEmptyPages by remember(kind) { mutableIntStateOf(0) }

    val configured = remember { KlipyClient.isConfigured() }

    val effectiveQuery = remember(searchQuery, selectedCategory) {
        val typed = searchQuery.trim()
        when {
            typed.isNotEmpty() -> typed
            selectedCategory != "Trending" -> selectedCategory
            else -> ""
        }
    }

    // Initial load / query change (keeps cached Trending visible immediately with zero flash)
    LaunchedEffect(kind, effectiveQuery, retryToken, configured) {
        if (!configured) return@LaunchedEffect
        if (searchQuery.isNotBlank()) {
            delay(320L)
        }

        val queryChanged = loadedQueryKey != effectiveQuery
        if (queryChanged) {
            if (effectiveQuery.isBlank()) {
                val cached = KlipyClient.peekCachedTrending(kind)
                if (cached != null) {
                    items = cached.items
                    currentPage = cached.currentPage
                    hasNext = cached.hasNext
                } else {
                    items = emptyList()
                    currentPage = 1
                    hasNext = true
                }
            } else {
                items = emptyList()
                currentPage = 1
                hasNext = true
            }
        }

        activeFallbackIdx = -1
        fallbackExhausted = false
        consecutiveEmptyPages = 0
        loadMoreError = null
        errorMessage = null
        if (items.isEmpty()) {
            isLoading = true
        }

        val res = if (effectiveQuery.isBlank()) {
            KlipyClient.fetchTrending(kind = kind, customerId = customerId, page = 1, perPage = 24)
        } else {
            KlipyClient.search(kind = kind, query = effectiveQuery, customerId = customerId, page = 1, perPage = 24)
        }
        res.onSuccess { pageResult ->
            items = pageResult.items
            loadedQueryKey = effectiveQuery
            currentPage = pageResult.currentPage
            hasNext = pageResult.hasNext
            prewarmThumbnails(context, pageResult.items)
        }.onFailure { err ->
            if (items.isEmpty()) {
                errorMessage = err.message ?: "Unable to load ${kind.pathSegment}."
            }
        }
        isLoading = false
    }

    val gridState = rememberLazyGridState()

    // Continuous infinite pagination without cancellation-on-scroll or infinite spinner loops
    LaunchedEffect(kind, effectiveQuery, retryToken, configured) {
        if (!configured) return@LaunchedEffect
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            Triple(lastVisible, items.size, loadMoreRetryTick)
        }.collect { (lastVisible, totalCount, _) ->
            if (isLoading || isLoadingMore || totalCount == 0 || loadMoreError != null) return@collect
            val canContinue = hasNext || (effectiveQuery.isBlank() && !fallbackExhausted)
            if (!canContinue) return@collect

            val prefetchThreshold = (totalCount - 8).coerceAtLeast(0)
            if (lastVisible < prefetchThreshold) return@collect

            isLoadingMore = true
            try {
                // Loop up to 2 attempts if a page only contained duplicates, then pause or move to next fallback
                var attempts = 0
                while (attempts < 2) {
                    attempts++
                    val nextRes = when {
                        effectiveQuery.isNotBlank() -> {
                            if (!hasNext) break
                            val targetPage = currentPage + 1
                            KlipyClient.search(
                                kind = kind,
                                query = effectiveQuery,
                                customerId = customerId,
                                page = targetPage,
                                perPage = 24
                            ) to targetPage
                        }
                        activeFallbackIdx < 0 && hasNext -> {
                            val targetPage = currentPage + 1
                            KlipyClient.fetchTrending(
                                kind = kind,
                                customerId = customerId,
                                page = targetPage,
                                perPage = 24
                            ) to targetPage
                        }
                        hasNext && activeFallbackIdx in fallbackQueries.indices -> {
                            val targetPage = currentPage + 1
                            KlipyClient.search(
                                kind = kind,
                                query = fallbackQueries[activeFallbackIdx],
                                customerId = customerId,
                                page = targetPage,
                                perPage = 24
                            ) to targetPage
                        }
                        else -> {
                            // Trending or current fallback category reached its end -> move to next discovery query
                            val nextIdx = activeFallbackIdx + 1
                            if (nextIdx >= fallbackQueries.size) {
                                fallbackExhausted = true
                                hasNext = false
                                break
                            }
                            activeFallbackIdx = nextIdx
                            consecutiveEmptyPages = 0
                            KlipyClient.search(
                                kind = kind,
                                query = fallbackQueries[nextIdx],
                                customerId = customerId,
                                page = 1,
                                perPage = 24
                            ) to 1
                        }
                    }

                    val (res, requestedPage) = nextRes
                    var shouldStopAfterAttempt = true
                    res.onSuccess { pageResult ->
                        val existingIds = items.asSequence().map { it.id }.toHashSet()
                        val newItems = pageResult.items.filter { it.id !in existingIds }
                        currentPage = pageResult.currentPage.coerceAtLeast(requestedPage)
                        hasNext = pageResult.hasNext

                        if (newItems.isNotEmpty()) {
                            items = items + newItems
                            consecutiveEmptyPages = 0
                            prewarmThumbnails(context, newItems)
                            shouldStopAfterAttempt = true
                        } else {
                            consecutiveEmptyPages++
                            if (effectiveQuery.isBlank() && consecutiveEmptyPages >= 2) {
                                hasNext = false
                            } else if (effectiveQuery.isNotBlank() && consecutiveEmptyPages >= 3) {
                                hasNext = false
                            }
                            shouldStopAfterAttempt = !hasNext && effectiveQuery.isNotBlank()
                        }
                    }.onFailure { err ->
                        loadMoreError = err.message ?: "Tap to load more"
                        shouldStopAfterAttempt = true
                    }

                    if (shouldStopAfterAttempt || fallbackExhausted) break
                }
            } finally {
                isLoadingMore = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isDarkTray = LocalUChatColors.current.isDarkTheme
            Surface(
                color = if (isDarkTray) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.06f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(
                                    if (kind == KlipyMediaKind.GIFS) R.string.search_gifs_hint
                                    else R.string.search_stickers_hint
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(60) },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { keyboardController?.hide() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("klipy_search_input_${kind.pathSegment}")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Categories Row
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(categories, key = { it }) { chip ->
                val isSelected = searchQuery.isBlank() && selectedCategory == chip
                Surface(
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .border(
                            width = 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else LocalUChatColors.current.divider,
                            shape = RoundedCornerShape(50)
                        )
                        .clickable {
                            searchQuery = ""
                            selectedCategory = chip
                            scope.launch { gridState.scrollToItem(0) }
                        }
                        .testTag("klipy_category_${kind.pathSegment}_$chip")
                ) {
                    Text(
                        text = chip,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Grid / Status Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                !configured -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GifBox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "KLIPY GIFs & Stickers not configured",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Add your free KLIPY_API_KEY in AI Studio Secrets to browse trending GIFs and online stickers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                isLoading && items.isEmpty() -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                errorMessage != null && items.isEmpty() -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "Unable to connect to KLIPY.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { retryToken++ }) {
                            Text("Retry")
                        }
                    }
                }
                items.isEmpty() -> {
                    Text(
                        text = if (kind == KlipyMediaKind.GIFS) "No GIFs found" else "No stickers found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    val columns = if (kind == KlipyMediaKind.GIFS) 2 else 3
                    val aspect = if (kind == KlipyMediaKind.GIFS) 1.42f else 1f
                    val uniqueItems = remember(items) { items.distinctBy { it.id } }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("klipy_grid_${kind.pathSegment}"),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            top = 6.dp,
                            bottom = contentBottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uniqueItems, key = { it.id }) { mediaItem ->
                            val isGif = kind == KlipyMediaKind.GIFS
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(aspect)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isGif) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                        else Color.Transparent
                                    )
                                    .clickable(onClickLabel = "Send ${mediaItem.title.ifBlank { kind.pathSegment }}") {
                                        keyboardController?.hide()
                                        onSelectItem(mediaItem)
                                    }
                                    .testTag("klipy_item_${mediaItem.id}")
                            ) {
                                KlipyAnimatedImage(
                                    url = mediaItem.previewUrl,
                                    contentDescription = mediaItem.title.ifBlank { "KLIPY ${kind.pathSegment}" },
                                    contentScale = if (isGif) ContentScale.Crop else ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(if (isGif) 0.dp else 4.dp)
                                )
                            }
                        }
                        if (isLoadingMore) {
                            item(span = { GridItemSpan(columns) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                        } else if (loadMoreError != null) {
                            item(span = { GridItemSpan(columns) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    TextButton(
                                        onClick = {
                                            loadMoreError = null
                                            loadMoreRetryTick++
                                        },
                                        modifier = Modifier.testTag("klipy_load_more_retry_${kind.pathSegment}")
                                    ) {
                                        Text("Tap to retry")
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
