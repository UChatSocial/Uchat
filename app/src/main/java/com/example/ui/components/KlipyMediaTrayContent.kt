package com.example.ui.components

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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

@Composable
fun KlipyMediaTrayContent(
    kind: KlipyMediaKind,
    customerId: String,
    onSelectItem: (KlipyMediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val categories = if (kind == KlipyMediaKind.GIFS) GifQuickCategories else StickerQuickCategories

    var searchQuery by remember(kind) { mutableStateOf("") }
    var selectedCategory by remember(kind) { mutableStateOf("Trending") }
    var items by remember(kind) { mutableStateOf<List<KlipyMediaItem>>(emptyList()) }
    var currentPage by remember(kind) { mutableIntStateOf(1) }
    var hasNext by remember(kind) { mutableStateOf(false) }
    var isLoading by remember(kind) { mutableStateOf(false) }
    var isLoadingMore by remember(kind) { mutableStateOf(false) }
    var errorMessage by remember(kind) { mutableStateOf<String?>(null) }
    var retryToken by remember(kind) { mutableIntStateOf(0) }

    val configured = remember { KlipyClient.isConfigured() }

    val effectiveQuery = remember(searchQuery, selectedCategory) {
        val typed = searchQuery.trim()
        when {
            typed.isNotEmpty() -> typed
            selectedCategory != "Trending" -> selectedCategory
            else -> ""
        }
    }

    LaunchedEffect(kind, effectiveQuery, retryToken, configured) {
        if (!configured) return@LaunchedEffect
        if (searchQuery.isNotBlank()) {
            delay(360L)
        }
        isLoading = true
        errorMessage = null
        val res = if (effectiveQuery.isBlank()) {
            KlipyClient.fetchTrending(kind = kind, customerId = customerId, page = 1, perPage = 24)
        } else {
            KlipyClient.search(kind = kind, query = effectiveQuery, customerId = customerId, page = 1, perPage = 24)
        }
        res.onSuccess { pageResult ->
            items = pageResult.items
            currentPage = pageResult.currentPage
            hasNext = pageResult.hasNext
        }.onFailure { err ->
            if (items.isEmpty()) {
                errorMessage = err.message ?: "Unable to load ${kind.pathSegment}."
            }
        }
        isLoading = false
    }

    val gridState = rememberLazyGridState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            hasNext && !isLoading && !isLoadingMore && items.isNotEmpty() && lastVisible >= items.size - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (!shouldLoadMore || !configured) return@LaunchedEffect
        isLoadingMore = true
        val nextPage = currentPage + 1
        val res = if (effectiveQuery.isBlank()) {
            KlipyClient.fetchTrending(kind = kind, customerId = customerId, page = nextPage, perPage = 24)
        } else {
            KlipyClient.search(kind = kind, query = effectiveQuery, customerId = customerId, page = nextPage, perPage = 24)
        }
        res.onSuccess { pageResult ->
            val existingIds = items.asSequence().map { it.id }.toHashSet()
            val merged = items + pageResult.items.filter { it.id !in existingIds }
            items = merged
            currentPage = pageResult.currentPage
            hasNext = pageResult.hasNext
        }
        isLoadingMore = false
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Mandatory KLIPY Search Bar ("Search KLIPY") + Attribution
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .border(1.dp, LocalUChatColors.current.divider, RoundedCornerShape(50))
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
                                text = stringResource(R.string.search_klipy_hint),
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

            Text(
                text = stringResource(R.string.powered_by_klipy),
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium
            )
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
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("klipy_grid_${kind.pathSegment}"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.id }) { mediaItem ->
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
                        }
                    }
                }
            }
        }
    }
}
