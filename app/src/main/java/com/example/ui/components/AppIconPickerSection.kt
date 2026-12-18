package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AppLogoBrandingManager
import com.example.ui.theme.LocalUChatColors
import com.example.ui.theme.UChatAppIcon

@Composable
fun AppIconPickerSection(
    selectedIcon: UChatAppIcon,
    syncAccentWithIcon: Boolean,
    onSelectIcon: (UChatAppIcon) -> Unit,
    onToggleSyncAccent: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val branding by AppLogoBrandingManager.branding.collectAsStateWithLifecycle()
    val hasCustomDefault = !branding.logoUrl.isNullOrBlank()
    val effectiveSubtitle = if (selectedIcon == UChatAppIcon.DEFAULT && hasCustomDefault) {
        branding.occasionLabel.ifBlank { "Special Edition" }
    } else {
        selectedIcon.subtitle
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("settings_app_icon_section")
    ) {
        // Active Logo Header Preview
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .border(
                        width = 1.5.dp,
                        color = selectedIcon.highlightColor.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(15.dp)
                    )
            ) {
                if (selectedIcon == UChatAppIcon.DEFAULT) {
                    UChatBrandLogo(
                        contentDescription = "Active UChat logo: ${selectedIcon.displayName}",
                        fallbackRes = selectedIcon.previewRes,
                        defaultScale = ContentScale.Crop,
                        customScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = selectedIcon.previewRes),
                        contentDescription = "Active UChat logo: ${selectedIcon.displayName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Logo & Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${selectedIcon.displayName} • $effectiveSubtitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = selectedIcon.highlightColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = selectedIcon.highlightColor.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50)
                )
            ) {
                Text(
                    text = "Active",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = selectedIcon.highlightColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3-Column Grid of All 7 App Icons (Default + 6 Custom Themes)
        val rows = UChatAppIcon.entries.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { option ->
                        AppIconOptionTile(
                            option = option,
                            selected = option == selectedIcon,
                            onClick = { onSelectIcon(option) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(3 - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = LocalUChatColors.current.divider)
        Spacer(Modifier.height(8.dp))

        // Optional Accent Sync Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleSyncAccent(!syncAccentWithIcon) }
                .padding(vertical = 4.dp)
                .testTag("settings_sync_icon_accent_row"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Match App Accent Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Automatically apply matching accent colors when switching logos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = syncAccentWithIcon,
                onCheckedChange = onToggleSyncAccent
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Updates both your Android home screen icon and in-app UChat logo. Some launchers take 1–2 seconds to refresh.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AppIconOptionTile(
    option: UChatAppIcon,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) option.highlightColor else MaterialTheme.colorScheme.outline,
        animationSpec = tween(220),
        label = "iconBorder"
    )
    val tileBg by animateColorAsState(
        targetValue = if (selected) {
            option.highlightColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "iconTileBg"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.04f else 1.0f,
        animationSpec = tween(200),
        label = "iconScale"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tileBg)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag("app_icon_${option.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .scale(iconScale),
            contentAlignment = Alignment.Center
        ) {
            if (option == UChatAppIcon.DEFAULT) {
                UChatBrandLogo(
                    contentDescription = "${option.displayName} app logo",
                    fallbackRes = option.previewRes,
                    defaultScale = ContentScale.Crop,
                    customScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (selected) 0.4f else 0.12f),
                            shape = RoundedCornerShape(16.dp)
                        )
                )
            } else {
                Image(
                    painter = painterResource(id = option.previewRes),
                    contentDescription = "${option.displayName} app logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = if (selected) 0.4f else 0.12f),
                            shape = RoundedCornerShape(16.dp)
                        )
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(option.highlightColor)
                        .border(1.5.dp, Color.Black, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = Color.Black,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = option.displayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
