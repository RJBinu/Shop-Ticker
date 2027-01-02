package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.PriceComparison
import com.example.domain.formatQuantityWithUnit
import com.example.ui.theme.AppIcons
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal fun formatReceiptMoney(symbol: String, value: Double): String =
    "$symbol${String.format(Locale.US, "%.2f", value)}"

internal fun formatEditableReceiptPrice(value: Double): String =
    String.format(Locale.US, "%.2f", value)

@Composable
internal fun PriceChangesSummaryBanner(
    increaseCount: Int,
    decreaseCount: Int,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onTapChanges: (() -> Unit)? = null
) {
    if (increaseCount == 0 && decreaseCount == 0) return

    val hasIncreases = increaseCount > 0
    val containerColor = if (hasIncreases) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.42f else 0.58f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.50f else 0.72f)
    }
    val contentColor = if (hasIncreases) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val summaryText = buildList {
        if (increaseCount > 0) add("$increaseCount higher")
        if (decreaseCount > 0) add("$decreaseCount lower")
    }.joinToString(" · ") + " vs last buy"

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onTapChanges != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onTapChanges)
                } else {
                    Modifier
                }
            )
            .testTag("receipt_price_changes_summary")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
            Icon(
                imageVector = if (hasIncreases) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = contentColor,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onTapChanges != null) {
                Text(
                    text = "View",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
internal fun PriceChangeAlertPill(
    comparison: PriceComparison,
    currencySymbol: String,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val previousText = formatReceiptMoney(currencySymbol, comparison.previousPrice)
    if (!comparison.isSignificantChange) {
        Text(
            text = "Same as last ($previousText)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val isUp = comparison.isIncrease
    val bgColor = if (isUp) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.55f else 0.78f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = if (isDark) 0.55f else 0.80f)
    }
    val fgColor = if (isUp) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val sign = if (isUp) "+" else "-"
    val absDelta = formatReceiptMoney(currencySymbol, abs(comparison.deltaAmount))
    val absPct = abs(comparison.percentChange).roundToInt()

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Icon(
                imageVector = if (isUp) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (isUp) "Price increased" else "Price decreased",
                tint = fgColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$sign$absDelta ($sign$absPct%) vs $previousText",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ReceiptQuantityStepper(
    quantity: Double,
    unit: String,
    itemName: String,
    onStep: (Int) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onStep(-1) }
                    .testTag("${testTagPrefix}_qty_minus")
            ) {
                Icon(
                    imageVector = AppIcons.Remove,
                    contentDescription = "Decrease $itemName quantity",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = formatQuantityWithUnit(quantity, unit),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onStep(1) }
                    .testTag("${testTagPrefix}_qty_plus")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Increase $itemName quantity",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
