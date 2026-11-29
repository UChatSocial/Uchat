package com.example.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val OfficialVerifiedBlue = Color(0xFF1D9BF0)

@Composable
fun VerifiedBlueBadge(
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescription: String = "Official verified channel"
) {
    Icon(
        imageVector = Icons.Filled.Verified,
        contentDescription = contentDescription,
        tint = OfficialVerifiedBlue,
        modifier = modifier.size(size)
    )
}
