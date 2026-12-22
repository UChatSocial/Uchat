package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Crisp WhatsApp-style circular "P" emblem for Private View photos (dashed half-ring like View Once).
 */
@Composable
fun PrivateViewCircleBadge(
    active: Boolean,
    size: Dp = 26.dp,
    activeColor: Color = Color(0xFF25D366),
    inactiveColor: Color = Color.White.copy(alpha = 0.78f),
    opened: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ringColor = when {
        opened -> inactiveColor.copy(alpha = 0.45f)
        active -> activeColor
        else -> inactiveColor
    }
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = (size.toPx() * 0.085f).coerceAtLeast(1.8f)
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            if (active && !opened) {
                drawCircle(
                    color = activeColor,
                    radius = (this.size.minDimension - strokePx) / 2f
                )
            } else {
                // Solid left half + dashed right half (iconic view-once silhouette)
                drawArc(
                    color = ringColor,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -85f,
                    sweepAngle = 170f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(strokePx * 2.1f, strokePx * 1.9f), 0f)
                    )
                )
            }
        }
        if (!opened) {
            Text(
                text = "P",
                fontSize = (size.value * 0.50f).sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) Color(0xFF0B141A) else ringColor,
                lineHeight = (size.value * 0.52f).sp
            )
        }
    }
}

/**
 * Bottom popup sheet explaining UChat Private View Photo with crisp vector icons.
 */
@Composable
fun PrivateViewInfoSheetOverlay(
    safeBottomDp: Dp,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("private_view_info_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = Color(0xFF141C24),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = safeBottomDp + 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header handle & close button
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.24f))
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .testTag("private_view_sheet_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Private View info",
                            tint = Color.White.copy(alpha = 0.80f)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Hero vector illustration: Glowing P shield badge
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xFF25D366).copy(alpha = 0.28f),
                                    Color(0xFF25D366).copy(alpha = 0.06f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PrivateViewCircleBadge(
                        active = true,
                        size = 54.dp,
                        activeColor = Color(0xFF25D366)
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Private View Photo",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "This photo is available to view only once, giving you an extra layer of privacy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Spacer(Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PrivateViewSecurityPoint(
                        icon = Icons.Outlined.VisibilityOff,
                        tint = Color(0xFF25D366),
                        title = "Disappears after viewing",
                        subtitle = "Once you close the photo, it will disappear from the chat."
                    )
                    PrivateViewSecurityPoint(
                        icon = Icons.Outlined.Block,
                        tint = Color(0xFFFBBF24),
                        title = "Protected from sharing",
                        subtitle = "You can't share, forward, copy, or save this photo."
                    )
                    PrivateViewSecurityPoint(
                        icon = Icons.Outlined.NoPhotography,
                        tint = Color(0xFF38BDF8),
                        title = "Screenshot protection",
                        subtitle = "Screenshots and screen recordings are blocked on supported devices."
                    )
                }

                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF25D366),
                        contentColor = Color(0xFF0A1410)
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("private_view_sheet_confirm_btn")
                ) {
                    Text(
                        text = "OK",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivateViewSecurityPoint(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = tint.copy(alpha = 0.16f),
            shape = CircleShape,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.96f),
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f),
                lineHeight = 18.sp
            )
        }
    }
}

/**
 * WhatsApp-style Private View ("P") photo bubble shown inside a chat conversation.
 * - Unopened (sender & recipient): "Photo" on line 1, "Private View" directly below on line 2
 * - Opened: muted dashed P ring + "Opened" (non-clickable)
 */
@Composable
fun PrivateViewPhotoBubble(
    isMine: Boolean,
    isOpened: Boolean,
    contentColor: Color,
    subtleColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canOpen = !isMine && !isOpened
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (canOpen) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(if (isOpened) "private_photo_opened" else "private_photo_unopened"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        when {
            isOpened -> {
                PrivateViewCircleBadge(
                    active = false,
                    opened = true,
                    size = 28.dp,
                    inactiveColor = subtleColor
                )
                Text(
                    text = "Opened",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = subtleColor,
                    fontWeight = FontWeight.Medium
                )
            }
            else -> {
                PrivateViewCircleBadge(
                    active = !isMine,
                    size = 29.dp,
                    activeColor = accentColor,
                    inactiveColor = accentColor
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isMine) Icons.Filled.Photo else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = if (isMine) contentColor.copy(alpha = 0.88f) else accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Photo",
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "Private View",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isMine) subtleColor else accentColor
                    )
                }
            }
        }
    }
}
