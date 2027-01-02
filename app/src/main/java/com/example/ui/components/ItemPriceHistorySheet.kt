package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AuditRecordEntity
import com.example.domain.CategoryInfo
import com.example.domain.CurrencyFormatter
import com.example.domain.DayNameFormatter
import com.example.domain.formatQuantityWithUnit
import com.example.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemPriceHistorySheet(
    itemName: String,
    unit: String,
    category: CategoryInfo,
    historyRecords: List<AuditRecordEntity>,
    currencySymbol: String,
    isDark: Boolean,
    onAddToList: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val chrono = remember(historyRecords) {
        historyRecords
            .filter { it.unitPrice != null && it.unitPrice.isFinite() && it.unitPrice >= 0.0 }
            .sortedWith(compareBy<AuditRecordEntity> { it.shoppedAt }.thenBy { it.id })
    }
    val newestFirst = remember(chrono) { chrono.asReversed() }
    val prices = remember(chrono) { chrono.mapNotNull { it.unitPrice } }
    val latestPrice = prices.lastOrNull()
    val avgPrice = if (prices.isNotEmpty()) prices.sum() / prices.size else null
    val minPrice = prices.minOrNull()
    val maxPrice = prices.maxOrNull()
    val overallDelta = if (prices.size >= 2) prices.last() - prices[prices.size - 2] else null

    val shortDateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("item_price_history_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(category.dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = itemName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        CategoryTag(category = category, isDark = isDark)
                    }
                    Text(
                        text = "${chrono.size} priced buy${if (chrono.size == 1) "" else "s"} · per $unit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (overallDelta != null && abs(overallDelta) >= 0.001) {
                    val isUp = overallDelta > 0
                    val deltaColor = if (isUp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    val sign = if (isUp) "+" else "-"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = deltaColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (isUp) AppIcons.TrendingUp else AppIcons.TrendingDown,
                                contentDescription = null,
                                tint = deltaColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$sign${CurrencyFormatter.format(abs(overallDelta), currencySymbol)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = deltaColor
                            )
                        }
                    }
                }
            }

            // Summary stat tiles
            if (latestPrice != null && avgPrice != null && minPrice != null && maxPrice != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PriceStatTile(
                        label = "Latest",
                        value = CurrencyFormatter.format(latestPrice, currencySymbol),
                        accent = MaterialTheme.colorScheme.primary,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    PriceStatTile(
                        label = "Average",
                        value = CurrencyFormatter.format(avgPrice, currencySymbol),
                        accent = MaterialTheme.colorScheme.secondary,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    PriceStatTile(
                        label = "Low",
                        value = CurrencyFormatter.format(minPrice, currencySymbol),
                        accent = MaterialTheme.colorScheme.primary,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                    PriceStatTile(
                        label = "High",
                        value = CurrencyFormatter.format(maxPrice, currencySymbol),
                        accent = MaterialTheme.colorScheme.error,
                        isDark = isDark,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Trend sparkline when 2+ price points exist
            if (chrono.size >= 2 && avgPrice != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.4f else 0.9f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("price_history_sparkline_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Price trend",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PriceSparklineChart(
                            prices = prices,
                            avgPrice = avgPrice,
                            lineColor = category.dotColor,
                            pointHighlightColor = MaterialTheme.colorScheme.primary,
                            avgLineColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(92.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = shortDateFmt.format(Date(chrono.first().shoppedAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Avg ${CurrencyFormatter.format(avgPrice, currencySymbol)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = shortDateFmt.format(Date(chrono.last().shoppedAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // History list
            if (newestFirst.isNotEmpty()) {
                Text(
                    text = "Purchase history",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDark) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.4f else 0.9f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        itemsIndexed(
                            items = newestFirst,
                            key = { _, rec -> "price_hist_${rec.id}" }
                        ) { index, record ->
                            val prevOlderPrice = newestFirst.getOrNull(index + 1)?.unitPrice
                            val currentPrice = record.unitPrice ?: 0.0
                            val rowDelta = if (prevOlderPrice != null) currentPrice - prevOlderPrice else null

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.listTitle.ifBlank { "Shopping List" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${DayNameFormatter.formatDateTimeSubtitle(record.shoppedAt)} · ${formatQuantityWithUnit(record.quantity, record.unit)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = CurrencyFormatter.format(currentPrice, currencySymbol),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (rowDelta != null && abs(rowDelta) >= 0.001) {
                                        val isUp = rowDelta > 0
                                        val sign = if (isUp) "+" else "-"
                                        Text(
                                            text = "$sign${CurrencyFormatter.format(abs(rowDelta), currencySymbol)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isUp) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            if (index < newestFirst.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "No priced purchases recorded for this item yet. Add a price in a list or scan a receipt to start tracking trends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FilledTonalButton(
                onClick = onAddToList,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("price_history_add_to_list_button")
            ) {
                Icon(
                    imageVector = AppIcons.AddShoppingCart,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add $itemName to a list")
            }
        }
    }
}

@Composable
private fun PriceStatTile(
    label: String,
    value: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (isDark) 0.14f else 0.09f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PriceSparklineChart(
    prices: List<Double>,
    avgPrice: Double,
    lineColor: Color,
    pointHighlightColor: Color,
    avgLineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics {
            contentDescription = "Unit price trend chart across ${prices.size} purchases"
        }
    ) {
        if (prices.size < 2) return@Canvas
        val padH = 10.dp.toPx()
        val padV = 10.dp.toPx()
        val drawW = (size.width - padH * 2f).coerceAtLeast(1f)
        val drawH = (size.height - padV * 2f).coerceAtLeast(1f)

        val minVal = prices.minOrNull() ?: 0.0
        val maxVal = prices.maxOrNull() ?: 1.0
        val span = (maxVal - minVal).takeIf { it > 0.0001 } ?: (maxVal.coerceAtLeast(1.0) * 0.25)
        val plotMin = if (maxVal - minVal > 0.0001) minVal - span * 0.12 else minVal - span * 0.5
        val plotMax = if (maxVal - minVal > 0.0001) maxVal + span * 0.12 else maxVal + span * 0.5
        val plotSpan = (plotMax - plotMin).coerceAtLeast(0.0001)

        fun yFor(price: Double): Float {
            val frac = ((price - plotMin) / plotSpan).toFloat().coerceIn(0f, 1f)
            return padV + drawH * (1f - frac)
        }

        // Dashed average line
        val avgY = yFor(avgPrice)
        drawLine(
            color = avgLineColor,
            start = Offset(padH, avgY),
            end = Offset(size.width - padH, avgY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
        )

        val points = prices.mapIndexed { idx, price ->
            val x = padH + (idx.toFloat() / prices.lastIndex.toFloat()) * drawW
            Offset(x, yFor(price))
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height - padV / 2f)
            lineTo(points.first().x, size.height - padV / 2f)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f)),
                startY = padV,
                endY = size.height
            )
        )

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        points.forEachIndexed { idx, pt ->
            val isLatest = idx == points.lastIndex
            if (isLatest) {
                drawCircle(
                    color = pointHighlightColor.copy(alpha = 0.22f),
                    radius = 7.dp.toPx(),
                    center = pt
                )
            }
            drawCircle(
                color = if (isLatest) pointHighlightColor else lineColor,
                radius = if (isLatest) 4.dp.toPx() else 3.dp.toPx(),
                center = pt
            )
        }
    }
}
