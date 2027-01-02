package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AuditRecordEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.CustomCategory
import com.example.domain.DayNameFormatter
import com.example.domain.GroupedAuditItem
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.components.CategoryTag
import com.example.ui.theme.AppIcons
import com.example.ui.theme.SubtlePalette
import kotlin.math.abs

@Composable
internal fun AuditEntryRow(
    record: AuditRecordEntity,
    customCategories: List<CustomCategory>,
    currencySymbol: String,
    isDark: Boolean,
    onClick: () -> Unit,
    onAddToList: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = remember(record.category, customCategories) {
        ShoppingCategory.resolve(record.category, customCategories)
    }
    val tone = remember(record.id, record.shoppedAt) {
        SubtlePalette.toneForItem(record.id, record.shoppedAt, 0)
    }
    val baseRowSurface = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val cardColor = remember(baseRowSurface, tone, isDark) {
        SubtlePalette.blendedSurface(
            baseSurface = baseRowSurface,
            tone = tone,
            isDark = isDark,
            ratio = 0.30f
        )
    }
    val formattedShoppedAt = remember(record.shoppedAt) {
        DayNameFormatter.formatDateTimeSubtitle(record.shoppedAt)
    }
    val formattedQty = remember(record.quantity, record.unit) {
        formatQuantityWithUnit(record.quantity, record.unit)
    }
    val formattedSpend = remember(record.totalSpend, currencySymbol) {
        record.totalSpend?.let { CurrencyFormatter.format(it, currencySymbol) }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(
            1.dp,
            category.dotColor.copy(alpha = if (isDark) 0.22f else 0.38f)
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("audit_entry_${record.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(category.dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = record.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CategoryTag(category = category, isDark = isDark)
                }
                val subtitle = if (formattedSpend != null) {
                    "${record.listTitle} · $formattedShoppedAt · $formattedSpend"
                } else {
                    "${record.listTitle} · $formattedShoppedAt"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = formattedQty,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            IconButton(
                onClick = onAddToList,
                modifier = Modifier.testTag("audit_add_entry_${record.id}")
            ) {
                Icon(
                    imageVector = AppIcons.AddShoppingCart,
                    contentDescription = "Add ${record.itemName} to a shopping list",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_audit_entry_${record.id}")
            ) {
                Icon(
                    imageVector = AppIcons.DeleteOutline,
                    contentDescription = "Delete audit entry",
                    tint = if (isDark) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
internal fun GroupedAuditRow(
    grouped: GroupedAuditItem,
    currencySymbol: String,
    isDark: Boolean,
    onClick: () -> Unit,
    onAddToList: () -> Unit,
    onOpenPriceHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lowestSurface = MaterialTheme.colorScheme.surfaceContainerLowest
    val rowBg = remember(grouped.category, isDark, lowestSurface) {
        if (isDark) {
            grouped.category.containerColor(true).copy(alpha = 0.25f)
        } else {
            lerp(
                lowestSurface,
                grouped.category.containerColor(false),
                0.42f
            )
        }
    }
    val formattedLastTime = remember(grouped.latestShoppedAt) {
        DayNameFormatter.formatBackupTime(grouped.latestShoppedAt)
    }
    val formattedTotalQty = remember(grouped.totalQuantity, grouped.unit) {
        formatQuantityWithUnit(grouped.totalQuantity, grouped.unit)
    }
    val priceHint = remember(grouped.lastUnitPrice, grouped.priceDelta, currencySymbol) {
        grouped.lastUnitPrice?.let { last ->
            val base = "Last ${CurrencyFormatter.format(last, currencySymbol)}"
            val delta = grouped.priceDelta
            if (delta != null && abs(delta) >= 0.001) {
                val sign = if (delta > 0) "+" else "-"
                "$base ($sign${CurrencyFormatter.format(abs(delta), currencySymbol)})"
            } else {
                base
            }
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = rowBg,
        border = BorderStroke(
            1.dp,
            grouped.category.dotColor.copy(alpha = if (isDark) 0.25f else 0.45f)
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("audit_grouped_${grouped.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(grouped.category.dotColor)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = grouped.itemName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CategoryTag(category = grouped.category, isDark = isDark)
                }
                val listsSummary = remember(grouped.listTitles) {
                    grouped.listTitles.take(2).joinToString(", ") +
                        if (grouped.listTitles.size > 2) " +${grouped.listTitles.size - 2}" else ""
                }
                Text(
                    text = "${grouped.purchaseCount}× bought · $listsSummary · Last $formattedLastTime",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (priceHint != null) {
                    val delta = grouped.priceDelta
                    val deltaColor = when {
                        delta != null && delta > 0.001 -> MaterialTheme.colorScheme.error
                        delta != null && delta < -0.001 -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = priceHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = deltaColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("audit_grouped_price_${grouped.key}")
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = formattedTotalQty,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            if (grouped.pricedCount > 0) {
                IconButton(
                    onClick = onOpenPriceHistory,
                    modifier = Modifier.testTag("audit_price_history_${grouped.key}")
                ) {
                    Icon(
                        imageVector = if (grouped.priceDelta != null && grouped.priceDelta < -0.001) {
                            AppIcons.TrendingDown
                        } else {
                            AppIcons.TrendingUp
                        },
                        contentDescription = "View price history for ${grouped.itemName}",
                        tint = when {
                            grouped.priceDelta != null && grouped.priceDelta > 0.001 -> MaterialTheme.colorScheme.error
                            grouped.priceDelta != null && grouped.priceDelta < -0.001 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            IconButton(
                onClick = onAddToList,
                modifier = Modifier.testTag("audit_add_grouped_${grouped.key}")
            ) {
                Icon(
                    imageVector = AppIcons.AddShoppingCart,
                    contentDescription = "Add ${grouped.itemName} to a shopping list",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
