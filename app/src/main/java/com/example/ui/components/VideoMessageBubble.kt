package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.video.TransferDirection
import com.example.data.video.VideoTransferManager
import com.example.media.VideoMediaHelper
import java.io.File
import kotlin.math.ceil

/**
 * WhatsApp-style adaptive aspect-ratio video message bubble:
 * - Dynamically sizes width & height to match the video's natural ratio (tall 9:16, 1:1, wide 16:9)
 * - Sender can play the video anytime via the center Play button (even while uploading or after failure)
 * - Upload progress ring + cancel (X) sits neatly in the bottom-left corner with compact % • speed pill
 * - Recipient must download first with live speed, progress ring, Gallery save badge & 1h server cleanup chip
 * - Supports full-bleed rounded corner styling with an optional bottom-right overlayFooter for timestamp/ticks
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    cornerRadius: Dp = 14.dp,
    fillContainerWidth: Boolean = false,
    overlayFooter: (@Composable BoxScope.() -> Unit)? = null,
    onPlayVideo: (File) -> Unit,
    onDownloadVideo: () -> Unit,
    onCancelTransfer: () -> Unit,
    onRetryUpload: () -> Unit,
    onFetchRemoteSize: (String) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val transfers by VideoTransferManager.transfers.collectAsStateWithLifecycle()
    val remoteSizes by VideoTransferManager.remoteSizes.collectAsStateWithLifecycle()
    val serverExpiryMap by VideoTransferManager.serverExpiryMap.collectAsStateWithLifecycle()

    val activeTransfer = transfers[message.id]
    val cachedLocalFile = remember(message.localMediaPath) {
        message.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }
    var restoredFile by androidx.compose.runtime.remember(message.id) {
        androidx.compose.runtime.mutableStateOf<File?>(null)
    }
    val localFile = cachedLocalFile ?: restoredFile?.takeIf { it.exists() && it.length() > 0L }

    // If app cache copy is missing (e.g. after 1h server cleanup or cache clear), check Gallery copy!
    // Video stays playable in chat forever until the user actually deletes it from Gallery.
    LaunchedEffect(message.id, cachedLocalFile?.absolutePath) {
        if (cachedLocalFile == null) {
            val galleryUri = VideoTransferManager.getGalleryUri(context, message.id)
            if (!galleryUri.isNullOrBlank()) {
                val accessible = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    VideoMediaHelper.isGalleryUriAccessible(context, galleryUri)
                }
                if (accessible) {
                    val target = File(File(context.cacheDir, "uchat_gallery_cache").apply { mkdirs() }, "vid_${message.id.take(16)}.mp4")
                    if (!target.exists() || target.length() <= 0L) {
                        VideoMediaHelper.restoreVideoFromGallery(context, galleryUri, target)
                    }
                    if (target.exists() && target.length() > 0L) {
                        restoredFile = target
                    }
                } else {
                    // User deleted the video from Gallery — clear the stale reference
                    VideoTransferManager.clearGalleryUri(context, message.id)
                    restoredFile = null
                }
            }
        }
    }

    val thumbFile = remember(localFile?.absolutePath) {
        localFile?.let { VideoMediaHelper.thumbnailFileForVideo(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
    }
    val remoteUrl = message.mediaBase64?.takeIf { it.startsWith("http") }
    val isUploading = activeTransfer?.direction == TransferDirection.UPLOAD ||
        (isMine && message.syncStatus == "uploading" && remoteUrl == null)
    val isDownloading = activeTransfer?.direction == TransferDirection.DOWNLOAD
    val isUploadFailed = isMine && message.syncStatus == "failed" && !isUploading && remoteUrl == null && localFile != null

    LaunchedEffect(remoteUrl, localFile) {
        if (localFile == null && remoteUrl != null && remoteSizes[remoteUrl] == null) {
            onFetchRemoteSize(remoteUrl)
        }
    }

    // Read true upright aspect ratio (respects 90°/270° camera rotation)
    val naturalAspectRatio = remember(localFile?.absolutePath, thumbFile?.absolutePath) {
        localFile?.let { vf ->
            VideoMediaHelper.readUprightDimensions(vf)?.let { (w, h, _) ->
                (w.toFloat() / h.toFloat()).coerceIn(0.56f, 1.85f)
            }
        } ?: thumbFile?.let { file ->
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) {
                    (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.56f, 1.85f)
                } else null
            }.getOrNull()
        }
    }

    val bubbleWidthDp = remember(naturalAspectRatio, localFile != null) {
        when {
            localFile == null -> 264.dp
            naturalAspectRatio == null -> 252.dp
            naturalAspectRatio < 0.78f -> 236.dp // Tall portrait (e.g. 9:16)
            naturalAspectRatio <= 1.18f -> 252.dp // Square-ish
            else -> 296.dp // Landscape (e.g. 16:9)
        }
    }
    val bubbleHeightDp = remember(naturalAspectRatio, bubbleWidthDp, localFile != null) {
        if (localFile == null) {
            174.dp
        } else {
            val ratio = naturalAspectRatio ?: 1.33f
            (bubbleWidthDp / ratio).coerceIn(154.dp, 372.dp)
        }
    }

    val resolvedSizeBytes = localFile?.length()
        ?: message.mediaSizeBytes?.takeIf { it > 0L }
        ?: remoteUrl?.let { remoteSizes[it] }
        ?: 0L
    val sizeLabel = VideoMediaHelper.formatCompactSizeMb(resolvedSizeBytes)
    val durationLabel = VideoMediaHelper.formatVideoDuration(message.mediaDurationSec ?: 0L)
    val expiryAtMs = serverExpiryMap[message.id]
    val savedToGallery = remember(message.id, localFile?.absolutePath) {
        localFile != null && !isMine && VideoTransferManager.isSavedToGallery(context, message.id)
    }

    val shape = RoundedCornerShape(cornerRadius)

    val widthModifier = if (fillContainerWidth) {
        Modifier.fillMaxWidth()
    } else {
        Modifier.width(bubbleWidthDp)
    }

    Box(
        modifier = modifier
            .then(widthModifier)
            .height(bubbleHeightDp)
            .clip(shape)
            .background(Color(0xFF0E151C))
            .combinedClickable(
                onClick = {
                    when {
                        localFile != null -> onPlayVideo(localFile) // Sender & downloaded recipient can always play!
                        isDownloading -> onCancelTransfer()
                        remoteUrl != null -> onDownloadVideo()
                    }
                },
                onLongClick = onLongPress
            )
            .testTag("video_bubble_${message.id}")
    ) {
        // Poster thumbnail when local video is available
        if (thumbFile != null) {
            AsyncImage(
                model = thumbFile,
                contentDescription = message.mediaName ?: "Video thumbnail",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.28f),
                                0.24f to Color.Transparent,
                                0.68f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.64f)
                            )
                        )
                    )
            )
        } else {
            // Sleek dark gradient placeholder for undownloaded or expired video
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFF1A2632),
                                Color(0xFF0E161E),
                                Color(0xFF14212B)
                            )
                        )
                    )
            )
        }

        // Top-left minimal metadata pill (duration • size)
        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = buildString {
                        if ((message.mediaDurationSec ?: 0L) > 0L) append(durationLabel)
                        if (sizeLabel.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(sizeLabel)
                        }
                        if (isEmpty()) append("Video")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Top-right Saved to Gallery / 1h server expiry micro-chip for recipients
        if (savedToGallery && !isDownloading) {
            val remMin = expiryAtMs?.let {
                ceil(((it - System.currentTimeMillis()).coerceAtLeast(0L)) / 60_000.0).toInt()
            } ?: 0
            Surface(
                color = Color.Black.copy(alpha = 0.56f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (remMin > 0) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = Color(0xFF86EFAC),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "${remMin}m",
                            fontSize = 10.sp,
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "Gallery",
                            fontSize = 10.sp,
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Center primary action:
        // - Always Play button when localFile exists (sender can watch immediately even while uploading/failed!)
        // - Download / Cancel progress / Expired for recipient before download
        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            when {
                localFile != null -> {
                    Surface(
                        color = Color.Black.copy(alpha = 0.54f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(58.dp)
                            .clickable { onPlayVideo(localFile) }
                            .testTag("video_play_${message.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }

                isDownloading -> {
                    val progress = activeTransfer?.progress ?: 0f
                    val indeterminate = activeTransfer?.isIndeterminate == true || (activeTransfer?.totalBytes ?: 0L) <= 0L
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(62.dp)
                            .clickable(onClick = onCancelTransfer)
                            .testTag("video_cancel_download_${message.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (indeterminate) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color.White.copy(alpha = 0.25f),
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(54.dp)
                                )
                            } else {
                                CircularProgressIndicator(
                                    progress = { progress },
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = Color.White.copy(alpha = 0.25f),
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cancel video download",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                remoteUrl != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(60.dp)
                            .clickable(onClick = onDownloadVideo)
                            .testTag("video_download_${message.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = "Download video",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                else -> {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = "Video expired from server",
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom-left WhatsApp-style circular upload/retry control or recipient transfer metadata
        when {
            isUploading -> {
                val state = activeTransfer
                val progress = state?.progress ?: 0f
                val speedStr = VideoMediaHelper.formatTransferSpeed(state?.speedBytesPerSec ?: 0.0)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp, end = 78.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onCancelTransfer)
                            .testTag("video_cancel_upload_${message.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (state == null || progress <= 0.01f) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.28f),
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(38.dp)
                                )
                            } else {
                                CircularProgressIndicator(
                                    progress = { progress },
                                    color = Color.White,
                                    trackColor = Color.White.copy(alpha = 0.28f),
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Cancel video upload",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = buildString {
                                if (!state?.phaseLabel.isNullOrBlank()) {
                                    append(state!!.phaseLabel)
                                    if (state.totalBytes > 0L) append(" ${state.percent}%")
                                } else {
                                    if (state != null) append("${state.percent}%") else append("0%")
                                    if (speedStr.isNotBlank()) append(" • $speedStr")
                                }
                            },
                            fontSize = 10.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            isUploadFailed -> {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp, end = 78.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = Color(0xFFD32F2F).copy(alpha = 0.90f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onRetryUpload)
                            .testTag("video_retry_upload_${message.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Retry video upload",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.62f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Retry",
                            fontSize = 10.sp,
                            color = Color(0xFFFF8A80),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            isDownloading -> {
                val state = activeTransfer
                val speedStr = VideoMediaHelper.formatTransferSpeed(state?.speedBytesPerSec ?: 0.0)
                val gotStr = VideoMediaHelper.formatCompactSizeMb(state?.bytesTransferred ?: 0L)
                val totalStr = VideoMediaHelper.formatCompactSizeMb(state?.totalBytes ?: resolvedSizeBytes)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 10.dp, bottom = 8.dp, end = if (overlayFooter != null) 78.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = buildString {
                            append("Downloading")
                            if (state != null && !state.isIndeterminate) append(" ${state.percent}%")
                            if (speedStr.isNotBlank()) append(" • $speedStr")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (gotStr.isNotBlank() && totalStr.isNotBlank()) {
                            "$gotStr / $totalStr"
                        } else {
                            gotStr.ifBlank { "Starting..." }
                        },
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            localFile == null && remoteUrl != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 10.dp, bottom = 8.dp, end = if (overlayFooter != null) 78.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = message.mediaName?.takeIf { it.isNotBlank() } ?: "Video",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (sizeLabel.isNotBlank()) "Download ($sizeLabel) • Saves to Gallery" else "Tap to download • Saves to Gallery",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            localFile == null && remoteUrl == null -> {
                Text(
                    text = "Expired & removed from server",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 10.dp, bottom = 8.dp, end = if (overlayFooter != null) 78.dp else 10.dp)
                )
            }
        }

        // Optional WhatsApp-style bottom-right timestamp + ticks scrim overlay
        if (overlayFooter != null) {
            Spacer(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.56f))
                        )
                    )
            )
            overlayFooter()
        }
    }
}
