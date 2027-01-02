package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.AuditBucket
import com.example.domain.CategoryAuditStat
import com.example.domain.CategorySpendStat
import com.example.domain.CurrencyFormatter
import com.example.domain.ItemPriceTrendStat
import com.example.ui.theme.AppIcons
import kotlin.math.roundToInt

@Composable
fun InteractiveTimelineChart(
    buckets: List<AuditBucket>,
    selectedBucketIndex: Int?,
    onSelectBucket: (Int?) -> Unit,
    hapticsEnabled: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val totalInChart = remember(buckets) { buckets.sumOf { it.count } }

    if (totalInChart == 0) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = if (isDark) 0.55f else 0.7f),
            modifier = modifier
                .fillMaxWidth()
                .testTag("audit_timeline_empty")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AppIcons.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "No activity recorded in this window yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val maxCount = remember(buckets) { (buckets.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1) }
    val peakIndex = remember(buckets) {
        buckets.indices.maxByOrNull { buckets[it].count } ?: -1
    }

    val animatedFractions = buckets.mapIndexed { idx, bucket ->
        val raw = if (bucket.count > 0) {
            (bucket.count.toFloat() / maxCount.toFloat()).coerceAtLeast(0.10f)
        } else {
            0.03f
        }
        val animated by animateFloatAsState(
            targetValue = raw,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "timeline_bar_$idx"
        )
        animated
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
    val emptyBarColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.42f)

    val selectedBucket = selectedBucketIndex?.takeIf { it in buckets.indices }?.let { buckets[it] }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(visible = selectedBucket != null) {
            selectedBucket?.let { bucket ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f),
                    border = BorderStroke(
                        1.dp,
                        (bucket.topCategory?.dotColor ?: primaryColor).copy(alpha = if (isDark) 0.45f else 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audit_timeline_callout")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(bucket.topCategory?.dotColor ?: primaryColor)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val itemWord = if (bucket.count == 1) "item" else "items"
                            Text(
                                text = "${bucket.label} · ${bucket.count} $itemWord",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val topLabel = bucket.topCategory?.let {
                                "Top aisle: ${it.label} (${bucket.topCategoryCount})"
                            } ?: "No shopped items in ${bucket.label}"
                            Text(
                                text = topLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onSelectBucket(null) },
                            modifier = Modifier.testTag("audit_timeline_callout_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear bar selection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Top numeric labels row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            buckets.forEachIndexed { idx, bucket ->
                val isSelected = selectedBucketIndex == idx
                val isPeak = idx == peakIndex && bucket.count > 0
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (bucket.count > 0) {
                        Text(
                            text = "${bucket.count}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected || isPeak) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> primaryColor
                                isPeak -> primaryColor
                                selectedBucketIndex != null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Interactive Canvas Bars + Trend Overlay
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(86.dp)
                .clip(RoundedCornerShape(10.dp))
                .semantics {
                    contentDescription = "Activity chart across ${buckets.size} periods, tap a column to inspect details"
                }
                .pointerInput(buckets, selectedBucketIndex, hapticsEnabled) {
                    detectTapGestures { tapOffset ->
                        if (buckets.isEmpty() || size.width <= 0) return@detectTapGestures
                        val colWidth = size.width.toFloat() / buckets.size.toFloat()
                        val tappedIndex = (tapOffset.x / colWidth).toInt().coerceIn(0, buckets.lastIndex)
                        if (hapticsEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectBucket(if (selectedBucketIndex == tappedIndex) null else tappedIndex)
                    }
                }
                .testTag("audit_timeline_canvas")
        ) {
            val colCount = buckets.size
            val colWidth = size.width / colCount.toFloat()
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)

            // Baseline + 50% dashed guide
            val midY = size.height * 0.5f
            drawLine(
                color = gridColor,
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height - 1.dp.toPx()),
                end = Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )

            val topCenters = mutableListOf<Offset>()
            val barCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val maxBarHeight = (size.height - 6.dp.toPx()).coerceAtLeast(12f)

            buckets.forEachIndexed { idx, bucket ->
                val frac = animatedFractions[idx]
                val barHeight = (maxBarHeight * frac).coerceAtLeast(3.dp.toPx())
                val barWidth = (colWidth * 0.54f).coerceIn(8.dp.toPx(), 28.dp.toPx())
                val barLeft = idx * colWidth + (colWidth - barWidth) / 2f
                val barTop = size.height - barHeight
                val isSelected = selectedBucketIndex == idx
                val isDimmed = selectedBucketIndex != null && !isSelected
                val isPeak = idx == peakIndex && bucket.count > 0

                if (bucket.count > 0) {
                    val accent = bucket.topCategory?.dotColor
                    val topColor = when {
                        isSelected && accent != null -> accent
                        isSelected -> primaryColor
                        isPeak -> primaryColor
                        else -> primaryColor.copy(alpha = 0.88f)
                    }.copy(alpha = if (isDimmed) 0.32f else 1f)

                    val bottomColor = when {
                        isSelected && accent != null -> accent.copy(alpha = 0.55f)
                        isSelected -> secondaryColor.copy(alpha = 0.72f)
                        else -> secondaryColor.copy(alpha = if (isDimmed) 0.22f else 0.62f)
                    }

                    if (isSelected) {
                        drawRoundRect(
                            color = topColor.copy(alpha = 0.16f),
                            topLeft = Offset(barLeft - 3.dp.toPx(), barTop - 3.dp.toPx()),
                            size = Size(barWidth + 6.dp.toPx(), barHeight + 3.dp.toPx()),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(topColor, bottomColor),
                            startY = barTop,
                            endY = size.height
                        ),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = barCorner
                    )
                } else {
                    drawRoundRect(
                        color = emptyBarColor.copy(alpha = if (isDimmed) 0.2f else 0.5f),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = barCorner
                    )
                }

                topCenters.add(Offset(barLeft + barWidth / 2f, barTop))
            }

            // Smooth Bezier trend line when 2+ points exist
            if (topCenters.size >= 2) {
                val linePath = Path().apply {
                    moveTo(topCenters.first().x, topCenters.first().y)
                    for (i in 0 until topCenters.lastIndex) {
                        val p0 = topCenters[i]
                        val p1 = topCenters[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = tertiaryColor.copy(alpha = if (isDark) 0.60f else 0.50f),
                    style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round)
                )
                topCenters.forEachIndexed { idx, centerPt ->
                    if (buckets[idx].count > 0) {
                        val isSelected = selectedBucketIndex == idx
                        drawCircle(
                            color = if (isSelected) primaryColor else tertiaryColor,
                            radius = if (isSelected) 4.dp.toPx() else 2.5.dp.toPx(),
                            center = centerPt
                        )
                    }
                }
            }
        }

        // Bottom axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            buckets.forEachIndexed { idx, bucket ->
                val isSelected = selectedBucketIndex == idx
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            primaryColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryBreakdownCard(
    stats: List<CategoryAuditStat>,
    selectedCategoryCode: String?,
    onSelectCategory: (String?) -> Unit,
    hapticsEnabled: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var showAllCategories by remember(stats.size) { mutableStateOf(false) }

    val selectedStat = remember(stats, selectedCategoryCode) {
        selectedCategoryCode?.let { code ->
            stats.firstOrNull { it.category.code.equals(code, ignoreCase = true) }
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = if (isDark) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        },
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("audit_category_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.Category,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Aisle breakdown",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (selectedStat != null) {
                                "Filtering by ${selectedStat.category.label} · tap row to reset"
                            } else {
                                "Tap any aisle row to filter"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedStat != null) {
                    TextButton(
                        onClick = { onSelectCategory(selectedStat.category.code) },
                        modifier = Modifier.testTag("audit_breakdown_clear_category")
                    ) {
                        Text("Show all")
                    }
                }
            }

            val visibleStats = if (showAllCategories) stats else stats.take(5)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                visibleStats.forEach { stat ->
                    val isSelected = selectedCategoryCode != null &&
                        stat.category.code.equals(selectedCategoryCode, ignoreCase = true)
                    AisleLegendRow(
                        stat = stat,
                        isSelected = isSelected,
                        hasSelection = selectedCategoryCode != null,
                        isDark = isDark,
                        onClick = {
                            if (hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectCategory(stat.category.code)
                        }
                    )
                }
                if (stats.size > 5) {
                    TextButton(
                        onClick = { showAllCategories = !showAllCategories },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("audit_toggle_all_categories")
                    ) {
                        Text(
                            if (showAllCategories) "Show top 5" else "Show all ${stats.size} aisles"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AisleLegendRow(
    stat: CategoryAuditStat,
    isSelected: Boolean,
    hasSelection: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val animatedShare by animateFloatAsState(
        targetValue = stat.share,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "legend_share_${stat.category.code}"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) {
            stat.category.containerColor(isDark).copy(alpha = if (isDark) 0.60f else 0.90f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(180),
        label = "legend_bg_${stat.category.code}"
    )
    val contentAlpha = if (hasSelection && !isSelected) 0.55f else 1f
    val pct = (stat.share * 100f).roundToInt()

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = if (isSelected) {
            BorderStroke(1.dp, stat.category.dotColor.copy(alpha = if (isDark) 0.65f else 0.8f))
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("audit_category_row_${stat.category.code}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(stat.category.dotColor.copy(alpha = contentAlpha))
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stat.category.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$pct% · ${stat.count}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isSelected) {
                            stat.category.contentColor(isDark)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.5f else 0.8f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedShare.coerceIn(0.03f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(stat.category.dotColor.copy(alpha = contentAlpha))
                    )
                }
            }
        }
    }
}

@Composable
fun SpendBreakdownCard(
    totalSpend: Double,
    pricedItemCount: Int,
    totalItemCount: Int,
    categorySpends: List<CategorySpendStat>,
    currencySymbol: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.4f else 1f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("audit_spend_breakdown_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Spending summary",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$pricedItemCount of $totalItemCount shopped items priced",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = CurrencyFormatter.format(totalSpend, currencySymbol),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("audit_total_spend_value")
                )
            }

            if (categorySpends.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categorySpends.take(6).forEach { stat ->
                        val animatedShare by animateFloatAsState(
                            targetValue = stat.share,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "spend_share_${stat.category.code}"
                        )
                        val pct = (stat.share * 100f).roundToInt()
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(stat.category.dotColor)
                                    )
                                    Text(
                                        text = stat.category.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${CurrencyFormatter.format(stat.totalSpend, currencySymbol)} · $pct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedShare.coerceIn(0.03f, 1f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(stat.category.dotColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PriceChangesCard(
    trends: List<ItemPriceTrendStat>,
    currencySymbol: String,
    isDark: Boolean,
    onItemClick: (ItemPriceTrendStat) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val maxPrice = remember(trends) {
        trends.maxOfOrNull { maxOf(it.latestPrice, it.previousPrice) }?.coerceAtLeast(0.01) ?: 1.0
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.4f else 1f)
        ),
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("audit_price_changes_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AppIcons.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Price changes",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Latest vs previous unit price on repeat items",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                trends.take(5).forEach { trend ->
                    val isIncrease = trend.delta > 0.0
                    val trendColor = if (isIncrease) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    val sign = if (isIncrease) "+" else ""
                    val latestRatio = (trend.latestPrice / maxPrice).toFloat().coerceIn(0.06f, 1f)
                    val prevRatio = (trend.previousPrice / maxPrice).toFloat().coerceIn(0.06f, 1f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onItemClick(trend) }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("audit_price_change_row_${trend.key}"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(trend.category.dotColor)
                                )
                                Text(
                                    text = "${trend.itemName} (${trend.unit})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = trendColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isIncrease) AppIcons.TrendingUp else AppIcons.TrendingDown,
                                        contentDescription = null,
                                        tint = trendColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "$sign${trend.deltaPercent}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = trendColor
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${CurrencyFormatter.format(trend.previousPrice, currencySymbol)} → ${CurrencyFormatter.format(trend.latestPrice, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "View history",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(prevRatio)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(latestRatio)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(trendColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


