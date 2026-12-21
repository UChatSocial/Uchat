package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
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
 * WhatsApp/Telegram-style video message bubble supporting:
 * - Instant sender-only local preview with live upload icon, progress %, bytes, and speed
 * - Recipient mandatory download card with file size, live download speed, and progress ring
 * - Ready-to-play poster thumbnail with duration pill, play icon, Gallery saved badge & 1h expiry chip
 * - Failed upload retry state & expired server copy placeholder
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoMessageBubble(
    message: ChatMessage,
    isMine: Boolean,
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
    val localFile = remember(message.localMediaPath) {
        message.localMediaPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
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

    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier.widthIn(min = 216.dp, max = 264.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .clip(shape)
                .background(Color(0xFF111820))
                .combinedClickable(
                    onClick = {
                        when {
                            isUploading || isDownloading -> onCancelTransfer()
                            isUploadFailed -> onRetryUpload()
                            localFile != null -> onPlayVideo(localFile)
                            remoteUrl != null -> onDownloadVideo()
                        }
                    },
                    onLongClick = onLongPress
                )
                .testTag("video_bubble_${message.id}")
        ) {
            // Poster thumbnail when local file exists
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
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = if (isUploading || isUploadFailed) 0.56f else 0.18f),
                                    Color.Black.copy(alpha = 0.65f)
                                )
                            )
                        )
                )
            } else {
                // Sleek dark placeholder card before recipient downloads
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF18222C),
                                    Color(0xFF0F161D),
                                    Color(0xFF152028)
                                )
                            )
                        )
                )
            }

            // Top-left metadata pill (duration • size)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.62f),
                    shape = RoundedCornerShape(50)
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
            }

            // Center action control (Upload / Download / Cancel+Progress / Play / Retry / Expired)
            Box(
                modifier = Modifier.align(Alignment.Center),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isUploading -> {
                        val progress = activeTransfer?.progress ?: 0f
                        Surface(
                            color = Color.Black.copy(alpha = 0.66f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(62.dp)
                                .clickable(onClick = onCancelTransfer)
                                .testTag("video_cancel_upload_${message.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (activeTransfer == null || progress <= 0.01f) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = Color.White.copy(alpha = 0.25f),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(56.dp)
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        progress = { progress },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = Color.White.copy(alpha = 0.25f),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.CloudUpload,
                                    contentDescription = "Uploading video — tap to cancel",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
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
                                        modifier = Modifier.size(56.dp)
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        progress = { progress },
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = Color.White.copy(alpha = 0.25f),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(56.dp)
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

                    isUploadFailed -> {
                        Surface(
                            color = Color(0xFFD32F2F).copy(alpha = 0.88f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(58.dp)
                                .clickable(onClick = onRetryUpload)
                                .testTag("video_retry_upload_${message.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Retry video upload",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    localFile != null -> {
                        Surface(
                            color = Color.Black.copy(alpha = 0.58f),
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

            // Bottom live metadata overlay (uploading speed / downloading speed / status)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                when {
                    isUploading -> {
                        val state = activeTransfer
                        val speedStr = VideoMediaHelper.formatTransferSpeed(state?.speedBytesPerSec ?: 0.0)
                        val sentStr = VideoMediaHelper.formatCompactSizeMb(state?.bytesTransferred ?: 0L)
                        val totalStr = VideoMediaHelper.formatCompactSizeMb(state?.totalBytes ?: resolvedSizeBytes)
                        Text(
                            text = buildString {
                                append("Uploading")
                                if (state != null) append(" ${state.percent}%")
                                if (speedStr.isNotBlank()) append(" • $speedStr")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                if (sentStr.isNotBlank() && totalStr.isNotBlank()) append("$sentStr / $totalStr • ")
                                append("Visible only to you • Tap to cancel")
                            },
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    isDownloading -> {
                        val state = activeTransfer
                        val speedStr = VideoMediaHelper.formatTransferSpeed(state?.speedBytesPerSec ?: 0.0)
                        val gotStr = VideoMediaHelper.formatCompactSizeMb(state?.bytesTransferred ?: 0L)
                        val totalStr = VideoMediaHelper.formatCompactSizeMb(state?.totalBytes ?: resolvedSizeBytes)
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
                                "$gotStr / $totalStr • Tap to cancel"
                            } else {
                                "${gotStr.ifBlank { "Starting..." }} • Tap to cancel"
                            },
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    isUploadFailed -> {
                        Text(
                            text = "Upload failed • Tap to retry",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFF8A80),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    localFile == null && remoteUrl != null -> {
                        Text(
                            text = message.mediaName?.takeIf { it.isNotBlank() } ?: "Video",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (sizeLabel.isNotBlank()) {
                                "Tap to download ($sizeLabel) • Saves to Gallery"
                            } else {
                                "Tap to download • Saves to Gallery"
                            },
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    localFile == null && remoteUrl == null -> {
                        Text(
                            text = "Video expired & removed from server",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    savedToGallery -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Saved to Gallery",
                                fontSize = 10.sp,
                                color = Color(0xFF86EFAC),
                                fontWeight = FontWeight.Medium
                            )
                            if (expiryAtMs != null) {
                                val remMin = ceil(((expiryAtMs - System.currentTimeMillis()).coerceAtLeast(0L)) / 60_000.0).toInt()
                                if (remMin > 0) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Server delete in ${remMin}m",
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.78f)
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
