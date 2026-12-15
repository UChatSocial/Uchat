package com.example.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.repeatCount
import java.io.File

data class AnimatedEmojiItem(
    val id: String,
    val emoji: String,
    val label: String,
    val assetPath: String
)

data class AnimatedEmojiPack(
    val id: String,
    val title: String,
    val previewAssetPath: String,
    val items: List<AnimatedEmojiItem>
)

/**
 * Shared Coil ImageLoader configured with native animated GIF decoding
 * (ImageDecoder on Android 9+ and GifDecoder on Android 7–8) so transparent
 * animated GIF emojis and remote KLIPY GIFs/Stickers loop smoothly everywhere.
 */
object UChatGifImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            val appCtx = context.applicationContext
            instance ?: ImageLoader.Builder(appCtx)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(appCtx.cacheDir, "coil_gif_cache"))
                        .maxSizeBytes(50L * 1024L * 1024L)
                        .build()
                }
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }
}

/**
 * Custom transparent animated GIF emoji pack for UChat.
 * All 15 animated emojis are bundled in assets/animated_emojis/ with
 * true alpha transparency and Background frame disposal.
 */
object UChatAnimatedEmojiPacks {
    private const val ASSET_BASE = "file:///android_asset/animated_emojis/"

    val packs: List<AnimatedEmojiPack> = listOf(
        AnimatedEmojiPack(
            id = "gif_emojis",
            title = "GIF Emojis",
            previewAssetPath = "${ASSET_BASE}emoji_01.gif",
            items = listOf(
                AnimatedEmojiItem("gif_emoji_01", "🥰", "In Love", "${ASSET_BASE}emoji_01.gif"),
                AnimatedEmojiItem("gif_emoji_02", "🤧", "Sneezing", "${ASSET_BASE}emoji_02.gif"),
                AnimatedEmojiItem("gif_emoji_03", "😂", "Laughing", "${ASSET_BASE}emoji_03.gif"),
                AnimatedEmojiItem("gif_emoji_04", "😡", "Angry", "${ASSET_BASE}emoji_04.gif"),
                AnimatedEmojiItem("gif_emoji_05", "🤯", "Mind Blown", "${ASSET_BASE}emoji_05.gif"),
                AnimatedEmojiItem("gif_emoji_06", "🤩", "Star Struck", "${ASSET_BASE}emoji_06.gif"),
                AnimatedEmojiItem("gif_emoji_07", "😍", "Heart Shades", "${ASSET_BASE}emoji_07.gif"),
                AnimatedEmojiItem("gif_emoji_08", "😰", "Anxious", "${ASSET_BASE}emoji_08.gif"),
                AnimatedEmojiItem("gif_emoji_09", "😇", "Angel", "${ASSET_BASE}emoji_09.gif"),
                AnimatedEmojiItem("gif_emoji_10", "😔", "Disappointed", "${ASSET_BASE}emoji_10.gif"),
                AnimatedEmojiItem("gif_emoji_11", "🤒", "Fever", "${ASSET_BASE}emoji_11.gif"),
                AnimatedEmojiItem("gif_emoji_12", "😊", "Happy Smile", "${ASSET_BASE}emoji_12.gif"),
                AnimatedEmojiItem("gif_emoji_13", "😉", "Wink", "${ASSET_BASE}emoji_13.gif"),
                AnimatedEmojiItem("gif_emoji_14", "👏", "Clapping", "${ASSET_BASE}emoji_14.gif"),
                AnimatedEmojiItem("gif_emoji_15", "😞", "Downcast", "${ASSET_BASE}emoji_15.gif")
            )
        )
    )

    val allItems: List<AnimatedEmojiItem> = packs.flatMap { it.items }

    private val byId: Map<String, AnimatedEmojiItem> = allItems.associateBy { it.id }
    private val byEmoji: Map<String, AnimatedEmojiItem> = allItems.associateBy { it.emoji }
    private val byAsset: Map<String, AnimatedEmojiItem> = allItems.associateBy { it.assetPath }

    fun findByIdOrEmoji(value: String?): AnimatedEmojiItem? {
        val clean = value?.trim() ?: return null
        return byId[clean] ?: byAsset[clean] ?: byEmoji[clean]
    }
}

/**
 * Renders a looping transparent animated GIF emoji seamlessly on a 100% transparent background.
 */
@Composable
fun AnimatedEmojiGlyph(
    item: AnimatedEmojiItem,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { UChatGifImageLoader.get(context) }
    val request = remember(context, item.assetPath) {
        ImageRequest.Builder(context)
            .data(item.assetPath)
            .repeatCount(-1)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .crossfade(false)
            .build()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .background(Color.Transparent)
    ) {
        AsyncImage(
            model = request,
            imageLoader = gifImageLoader,
            contentDescription = item.label,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .background(Color.Transparent)
        )
    }
}

/**
 * Renders a remote KLIPY animated GIF or transparent sticker URL smoothly using [UChatGifImageLoader].
 */
@Composable
fun KlipyAnimatedImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    onSuccessRatio: ((Float) -> Unit)? = null
) {
    val context = LocalContext.current
    val gifImageLoader = remember(context) { UChatGifImageLoader.get(context) }
    val request = remember(context, url) {
        ImageRequest.Builder(context)
            .data(url)
            .repeatCount(-1)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        imageLoader = gifImageLoader,
        contentDescription = contentDescription,
        contentScale = contentScale,
        onSuccess = { state ->
            val s = state.painter.intrinsicSize
            if (s.width > 0f && s.height > 0f) {
                onSuccessRatio?.invoke(s.width / s.height)
            }
        },
        modifier = modifier
    )
}
