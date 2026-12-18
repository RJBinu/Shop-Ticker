package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.CategoryInfo
import com.example.domain.ShoppingCategory

@Composable
fun CategoryTag(
    category: ShoppingCategory,
    modifier: Modifier = Modifier,
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onClick: (() -> Unit)? = null
) {
    CategoryTag(
        category = category.toInfo(),
        modifier = modifier,
        isDark = isDark,
        onClick = onClick
    )
}

@Composable
fun CategoryTag(
    category: CategoryInfo,
    modifier: Modifier = Modifier,
    isDark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    onClick: (() -> Unit)? = null
) {
    val bgColor = category.containerColor(isDark)
    val fgColor = category.contentColor(isDark)
    val border = BorderStroke(
        width = 1.dp,
        color = category.dotColor.copy(alpha = if (isDark) 0.28f else 0.52f)
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            color = bgColor,
            border = border,
            modifier = modifier
        ) {
            CategoryTagContent(category = category, fgColor = fgColor)
        }
    } else {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = bgColor,
            border = border,
            modifier = modifier
        ) {
            CategoryTagContent(category = category, fgColor = fgColor)
        }
    }
}

@Composable
private fun CategoryTagContent(
    category: CategoryInfo,
    fgColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(category.dotColor)
        )
        Text(
            text = category.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor
        )
    }
}
