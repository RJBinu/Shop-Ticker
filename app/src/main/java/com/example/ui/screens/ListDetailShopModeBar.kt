package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.ui.ListDetailUiState
import com.example.ui.theme.AppIcons

@Composable
internal fun ShopModeCartBar(
    uiState: ListDetailUiState,
    currencySymbol: String,
    isDark: Boolean,
    onExitShopMode: () -> Unit
) {
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "shop_mode_progress"
    )
    val remainingCount = (uiState.totalCount - uiState.checkedCount).coerceAtLeast(0)
    val isOverBudget = uiState.isOverBudget

    Surface(
        color = if (isOverBudget) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isDark) 0.55f else 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isOverBudget) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.35f else 0.75f)
            }
        ),
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("shop_mode_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AppIcons.LightMode,
                        contentDescription = null,
                        tint = if (isOverBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val headline = buildString {
                            append("Shop Mode · ${uiState.checkedCount}/${uiState.totalCount} in cart")
                            if (remainingCount == 0 && uiState.totalCount > 0) {
                                append(" · Done!")
                            }
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val spendDetail = when {
                            uiState.pricedItemCount > 0 && uiState.budget != null -> {
                                val cartText = "Cart ${CurrencyFormatter.format(uiState.checkedCost, currencySymbol)}"
                                val rem = uiState.remainingBudget ?: 0.0
                                val budgetText = if (isOverBudget) {
                                    "Over ${CurrencyFormatter.format(kotlin.math.abs(rem), currencySymbol)}"
                                } else {
                                    "${CurrencyFormatter.format(rem, currencySymbol)} left"
                                }
                                "$cartText · $budgetText"
                            }
                            uiState.pricedItemCount > 0 -> {
                                "In cart: ${CurrencyFormatter.format(uiState.checkedCost, currencySymbol)}"
                            }
                            else -> {
                                "$remainingCount left · Screen stays awake"
                            }
                        }
                        Text(
                            text = spendDetail,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverBudget) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("shop_mode_spend_label")
                        )
                    }
                }
                TextButton(
                    onClick = onExitShopMode,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("shop_mode_exit_button")
                ) {
                    Text("Exit")
                }
            }
        }
    }
}
