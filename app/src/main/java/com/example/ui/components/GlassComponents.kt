package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalUChatColors

/**
 * Transparent status bar overlay with a frosted black blur scrim so content across
 * all screens scrolls cleanly underneath while keeping system status icons crisp.
 */
@Composable
fun StatusBarBlurOverlay(
    modifier: Modifier = Modifier,
    extraFeatherHeight: Dp = 18.dp
) {
    // Only render the dark blur scrim in Dark Theme; keep Light Theme pure transparent with dark icons
    if (!LocalUChatColors.current.isDarkTheme) return

    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = statusBarHeight + extraFeatherHeight

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        // Blurred translucent black glass layer (API 31+ uses hardware blur, older uses smooth alpha scrim)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarHeight + 8.dp)
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(18.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    }
                )
                .background(Color.Black.copy(alpha = 0.42f))
        )
        // Smooth vertical translucent black feather scrim so scrolled options fade beneath the status bar
        val isHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = if (isHardwareBlur) 0.62f else 0.74f),
                        0.58f to Color.Black.copy(alpha = if (isHardwareBlur) 0.36f else 0.48f),
                        0.82f to Color.Black.copy(alpha = if (isHardwareBlur) 0.14f else 0.22f),
                        1.0f to Color.Transparent
                    )
                )
        )
    }
}

/**
 * Atmospheric glassmorphic backdrop with subtle ambient gradient orbs so translucent glass cards
 * have tangible depth in both Light Mode and Dark Mode.
 */
@Composable
fun GlassAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val primary = MaterialTheme.colorScheme.primary
    val baseBg = if (isDark) Color(0xFF07090E) else Color(0xFFF1F4F9)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Top-center subtle accent aura behind profile / header
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = if (isDark) 0.22f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.10f),
                    radius = w * 0.72f
                ),
                center = Offset(w * 0.5f, h * 0.10f),
                radius = w * 0.72f
            )
            // Mid-right cool violet glass glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7C4DFF).copy(alpha = if (isDark) 0.15f else 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.42f),
                    radius = w * 0.62f
                ),
                center = Offset(w * 0.88f, h * 0.42f),
                radius = w * 0.62f
            )
            // Bottom-left ocean cyan glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00B8D4).copy(alpha = if (isDark) 0.12f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.12f, h * 0.82f),
                    radius = w * 0.58f
                ),
                center = Offset(w * 0.12f, h * 0.82f),
                radius = w * 0.58f
            )
        }
        content()
    }
}

/**
 * Translucent glassmorphic card container with luminous glass rim border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    highlightColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1A1F2B).copy(alpha = 0.74f),
                Color(0xFF12161F).copy(alpha = 0.66f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.84f),
                Color(0xFFF6F8FC).copy(alpha = 0.72f)
            )
        )
    }
    val borderBrush = if (highlightColor != null) {
        Brush.verticalGradient(
            colors = listOf(
                highlightColor.copy(alpha = 0.62f),
                highlightColor.copy(alpha = 0.22f)
            )
        )
    } else if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.18f),
                Color.White.copy(alpha = 0.05f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color(0xFFCBD5E1).copy(alpha = 0.55f)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

/**
 * Colorful rounded-square icon badge matching the sleek Settings menu aesthetic.
 */
@Composable
fun GlassIconTile(
    icon: ImageVector,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        containerColor,
                        containerColor.copy(alpha = 0.82f)
                    )
                )
            )
            .border(
                width = 0.8.dp,
                color = Color.White.copy(alpha = 0.28f),
                shape = RoundedCornerShape(11.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun GlassDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 66.dp
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    HorizontalDivider(
        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f),
        modifier = modifier.padding(start = startIndent, end = 16.dp)
    )
}

/**
 * Frosted glass subpage top bar overlaid on scrolling content (content scrolls underneath).
 */
@Composable
fun GlassSubpageTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val isDark = LocalUChatColors.current.isDarkTheme
    val strings = LocalAppStrings.current
    val glassBrush = if (isDark) {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.35f to Color(0xFF0C1018).copy(alpha = 0.56f),
            1.0f to Color(0xFF0C1018).copy(alpha = 0.72f)
        )
    } else {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.35f to Color.White.copy(alpha = 0.62f),
            1.0f to Color.White.copy(alpha = 0.78f)
        )
    }
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(glassBrush)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f),
                modifier = Modifier.size(40.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("settings_subpage_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = strings.back,
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                content = trailing
            )
        }
        HorizontalDivider(color = dividerColor, thickness = 0.8.dp)
    }
}
