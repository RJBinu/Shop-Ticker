package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AuditComputationResult
import com.example.domain.AuditPeriod
import com.example.domain.formatQuantityWithUnit
import com.example.ui.components.InteractiveTimelineChart
import com.example.ui.theme.AppIcons

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AuditOverviewCard(
    analytics: AuditComputationResult,
    period: AuditPeriod,
    periodOffset: Int,
    hapticsEnabled: Boolean,
    isDark: Boolean
) {
    var selectedBucketIndex by remember(period, periodOffset, analytics.timelineBuckets) {
        mutableStateOf<Int?>(null)
    }

    val gradientColors = listOf(
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.45f else 0.78f),
        if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest
    )

    val topCategoryStat = analytics.categoryBreakdown.firstOrNull()
    val comparison = analytics.periodComparison

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.38f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("audit_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AuditStatTile(
                    label = "Shopped",
                    value = "${analytics.totalEntries}",
                    icon = AppIcons.Checklist,
                    delta = comparison?.entriesDelta,
                    deltaPercent = comparison?.entriesDeltaPercent,
                    deltaContext = comparison?.previousLabel,
                    modifier = Modifier.weight(1f)
                )
                AuditStatTile(
                    label = "Unique",
                    value = "${analytics.uniqueItemCount}",
                    icon = AppIcons.Category,
                    delta = comparison?.uniqueItemsDelta,
                    deltaPercent = null,
                    deltaContext = comparison?.previousLabel,
                    modifier = Modifier.weight(1f)
                )
                AuditTopAisleTile(
                    label = "Top Aisle",
                    value = topCategoryStat?.category?.label ?: "—",
                    sharePercent = topCategoryStat?.let { (it.share * 100f).toInt() },
                    dotColor = topCategoryStat?.category?.dotColor,
                    accentBg = topCategoryStat?.category?.containerColor(isDark),
                    accentFg = topCategoryStat?.category?.contentColor(isDark),
                    isDark = isDark,
                    modifier = Modifier.weight(1f)
                )
            }

            analytics.topStaple?.let { staple ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.52f else 0.85f),
                    border = BorderStroke(
                        1.dp,
                        staple.category.dotColor.copy(alpha = if (isDark) 0.30f else 0.42f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_top_staple_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Bookmarks,
                            contentDescription = null,
                            tint = staple.category.dotColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Top staple",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = staple.itemName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = staple.category.containerColor(isDark)
                        ) {
                            Text(
                                text = "${staple.purchaseCount}× · ${formatQuantityWithUnit(staple.totalQuantity, staple.unit)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = staple.category.contentColor(isDark),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            if (analytics.unitTotals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Quantity totals by unit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        analytics.unitTotals.take(8).forEach { unitStat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.25f else 0.45f)
                                )
                            ) {
                                Text(
                                    text = formatQuantityWithUnit(
                                        unitStat.totalQuantity,
                                        unitStat.unit
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (analytics.timelineBuckets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val caption = when (period) {
                        AuditPeriod.WEEK -> "Daily activity"
                        AuditPeriod.MONTH -> "Weekly breakdown"
                        AuditPeriod.YEAR -> "Monthly breakdown"
                        AuditPeriod.ALL -> "Recent months"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (analytics.timelineBuckets.any { it.count > 0 }) {
                            Text(
                                text = "Tap bar to inspect",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    InteractiveTimelineChart(
                        buckets = analytics.timelineBuckets,
                        selectedBucketIndex = selectedBucketIndex,
                        onSelectBucket = { selectedBucketIndex = it },
                        hapticsEnabled = hapticsEnabled,
                        isDark = isDark
                    )
                }
            }
        }
    }
}

@Composable
private fun AuditStatTile(
    label: String,
    value: String,
    icon: ImageVector,
    delta: Int?,
    deltaPercent: Int?,
    deltaContext: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (delta != null) {
                DeltaTrendBadge(
                    delta = delta,
                    deltaPercent = deltaPercent,
                    contextHint = deltaContext
                )
            }
        }
    }
}

@Composable
private fun AuditTopAisleTile(
    label: String,
    value: String,
    sharePercent: Int?,
    dotColor: Color?,
    accentBg: Color?,
    accentFg: Color?,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val surfaceBg = if (accentBg != null) {
        lerp(
            MaterialTheme.colorScheme.surfaceContainerLowest,
            accentBg,
            if (isDark) 0.42f else 0.35f
        )
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surfaceBg,
        border = if (dotColor != null) {
            BorderStroke(1.dp, dotColor.copy(alpha = if (isDark) 0.35f else 0.45f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor ?: MaterialTheme.colorScheme.outline)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accentFg ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (sharePercent != null) {
                Text(
                    text = "$sharePercent% share",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DeltaTrendBadge(
    delta: Int,
    deltaPercent: Int?,
    contextHint: String?
) {
    val isUp = delta > 0
    val isDown = delta < 0
    val fgColor = when {
        isUp -> MaterialTheme.colorScheme.primary
        isDown -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val deltaPrefix = if (isUp) "+" else ""
    val text = buildString {
        append("$deltaPrefix$delta")
        if (deltaPercent != null && delta != 0) {
            append(" (${if (deltaPercent > 0) "+" else ""}$deltaPercent%)")
        } else if (!contextHint.isNullOrBlank()) {
            append(" vs prev")
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (isUp || isDown) {
            Icon(
                imageVector = if (isUp) AppIcons.TrendingUp else AppIcons.TrendingDown,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(12.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
