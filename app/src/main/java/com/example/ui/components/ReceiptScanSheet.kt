package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ReceiptImageHelper
import com.example.data.AuditRecordEntity
import com.example.domain.CustomCategory
import com.example.domain.DayNameFormatter
import com.example.domain.ReconcileAction
import com.example.domain.ReconciledReceiptItem
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.ReceiptScanUiState
import com.example.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class ReviewFilter(val label: String) {
    ALL("All"),
    MATCHED("Matched"),
    CHANGES("Changes"),
    NEW("New"),
    SKIPPED("Skipped")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScanSheet(
    uiState: ReceiptScanUiState,
    activeWorkspaceName: String,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onImageSelected: (Uri) -> Unit,
    onRetryScan: () -> Unit,
    onRetake: () -> Unit,
    onMerchantNameChange: (String) -> Unit,
    onToggleItemIncluded: (Int) -> Unit,
    onUpdateItemPrice: (Int, String) -> Unit,
    onAssignAuditMatch: (Int, AuditRecordEntity?) -> Unit,
    onApplyReconciliation: () -> Unit,
    onDismiss: () -> Unit,
    onUpdateItemQuantity: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var matchingItemTarget by remember { mutableStateOf<ReconciledReceiptItem?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uriString = pendingCaptureUriString
        pendingCaptureUriString = null
        if (success && !uriString.isNullOrBlank()) {
            captureError = null
            onImageSelected(Uri.parse(uriString))
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            captureError = null
            onImageSelected(uri)
        }
    }

    val launchCamera: () -> Unit = {
        runCatching {
            val (uri, _) = ReceiptImageHelper.createCaptureUri(context)
            pendingCaptureUriString = uri.toString()
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingCaptureUriString = null
            captureError = err.localizedMessage ?: "Camera is not available on this device."
        }
    }

    val launchGallery: () -> Unit = {
        runCatching {
            pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure { err ->
            captureError = err.localizedMessage ?: "Photo picker is not available."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("receipt_scan_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (uiState is ReceiptScanUiState.Review) {
                        Modifier.fillMaxHeight(0.90f)
                    } else {
                        Modifier
                    }
                )
                .navigationBarsPadding()
        ) {
            // Sheet Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = AppIcons.DocumentScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (uiState) {
                            is ReceiptScanUiState.Review -> "Review & reconcile"
                            is ReceiptScanUiState.Scanning -> "Scanning receipt"
                            is ReceiptScanUiState.Error -> "Scan couldn't finish"
                            ReceiptScanUiState.Idle -> "Scan receipt"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Account: $activeWorkspaceName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("receipt_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close receipt scanner"
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 8.dp)
            )

            AnimatedContent(
                targetState = uiState,
                label = "receipt_scan_content",
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (uiState is ReceiptScanUiState.Review) Modifier.weight(1f) else Modifier
                    )
            ) { state ->
                when (state) {
                    ReceiptScanUiState.Idle -> {
                        ReceiptIdleContent(
                            captureError = captureError,
                            activeWorkspaceName = activeWorkspaceName,
                            onTakePhoto = launchCamera,
                            onPickPhoto = launchGallery
                        )
                    }

                    is ReceiptScanUiState.Scanning -> {
                        ReceiptScanningContent(state = state)
                    }

                    is ReceiptScanUiState.Error -> {
                        ReceiptErrorContent(
                            state = state,
                            onRetry = onRetryScan,
                            onTakeNew = launchCamera,
                            onPickPhoto = launchGallery
                        )
                    }

                    is ReceiptScanUiState.Review -> {
                        ReceiptReviewContent(
                            state = state,
                            currencySymbol = currencySymbol,
                            customCategories = customCategories,
                            isDark = isDark,
                            onMerchantNameChange = onMerchantNameChange,
                            onToggleItemIncluded = onToggleItemIncluded,
                            onUpdateItemPrice = onUpdateItemPrice,
                            onUpdateItemQuantity = onUpdateItemQuantity,
                            onOpenMatchPicker = { item -> matchingItemTarget = item },
                            onRetake = onRetake,
                            onApply = onApplyReconciliation
                        )
                    }
                }
            }
        }
    }

    val reviewState = uiState as? ReceiptScanUiState.Review
    val targetItem = matchingItemTarget
    if (reviewState != null && targetItem != null) {
        AuditMatchPickerDialog(
            receiptItem = targetItem,
            availableAudits = reviewState.availableAudits,
            currencySymbol = currencySymbol,
            onSelectAudit = { audit ->
                onAssignAuditMatch(targetItem.extracted.id, audit)
                matchingItemTarget = null
            },
            onDismiss = { matchingItemTarget = null }
        )
    }
}

@Composable
private fun ReceiptIdleContent(
    captureError: String?,
    activeWorkspaceName: String,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Icon(
                    imageVector = AppIcons.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Extract prices automatically",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Snap or pick a receipt photo. Gemini extracts item prices and matches them against your $activeWorkspaceName audit history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        if (!captureError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = captureError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = onTakePhoto,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("scan_take_photo_button")
        ) {
            Icon(
                imageVector = AppIcons.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Take receipt photo")
        }

        OutlinedButton(
            onClick = onPickPhoto,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("scan_pick_gallery_button")
        ) {
            Icon(
                imageVector = AppIcons.PhotoLibrary,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Choose from gallery")
        }
    }
}

@Composable
private fun ReceiptScanningContent(state: ReceiptScanUiState.Scanning) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        if (state.previewBitmap != null) {
            Image(
                bitmap = state.previewBitmap.asImageBitmap(),
                contentDescription = "Receipt photo preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(34.dp))
            }
        }
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
        )
        Text(
            text = state.statusLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Keep this sheet open for a few seconds.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ReceiptErrorContent(
    state: ReceiptScanUiState.Error,
    onRetry: () -> Unit,
    onTakeNew: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }
        if (state.previewBitmap != null) {
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("receipt_retry_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Try again")
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onTakeNew,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Retake")
            }
            OutlinedButton(
                onClick = onPickPhoto,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text("Gallery")
            }
        }
    }
}

@Composable
private fun ReceiptReviewContent(
    state: ReceiptScanUiState.Review,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onMerchantNameChange: (String) -> Unit,
    onToggleItemIncluded: (Int) -> Unit,
    onUpdateItemPrice: (Int, String) -> Unit,
    onUpdateItemQuantity: (Int, Int) -> Unit,
    onOpenMatchPicker: (ReconciledReceiptItem) -> Unit,
    onRetake: () -> Unit,
    onApply: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(ReviewFilter.ALL) }
    val filteredItems = remember(state.items, activeFilter) {
        when (activeFilter) {
            ReviewFilter.ALL -> state.items
            ReviewFilter.MATCHED -> state.items.filter { it.action == ReconcileAction.UPDATE_AUDIT }
            ReviewFilter.CHANGES -> state.items.filter {
                it.action != ReconcileAction.SKIP && it.priceComparison?.isSignificantChange == true
            }
            ReviewFilter.NEW -> state.items.filter { it.action == ReconcileAction.ADD_NEW }
            ReviewFilter.SKIPPED -> state.items.filter { it.action == ReconcileAction.SKIP }
        }
    }
    val receiptDateLabel = remember(state.receipt.receiptDateMs) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(state.receipt.receiptDateMs))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Summary banner
            item(key = "receipt_summary") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (state.previewBitmap != null) {
                                Image(
                                    bitmap = state.previewBitmap.asImageBitmap(),
                                    contentDescription = "Receipt thumbnail",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            OutlinedTextField(
                                value = state.merchantName,
                                onValueChange = onMerchantNameChange,
                                label = { Text("Store") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("receipt_merchant_input")
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Date: $receiptDateLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Items sum: ${formatMoney(currencySymbol, state.activeSum)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val receiptTotal = state.receipt.total
                        if (receiptTotal != null && receiptTotal > 0.0) {
                            val diff = state.activeSum - receiptTotal
                            val matchesClose = abs(diff) <= 0.05
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (matchesClose) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = "Receipt total: ${formatMoney(currencySymbol, receiptTotal)}" +
                                            (state.receipt.tax?.let { " (incl. tax ${formatMoney(currencySymbol, it)})" } ?: ""),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (matchesClose) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Totals match",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        val sign = if (diff > 0) "+" else "-"
                                        Text(
                                            text = "$sign${formatMoney(currencySymbol, abs(diff))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        PriceChangesSummaryBanner(
                            increaseCount = state.priceIncreaseCount,
                            decreaseCount = state.priceDecreaseCount,
                            isDark = isDark,
                            onTapChanges = if (state.priceChangeCount > 0) {
                                { activeFilter = ReviewFilter.CHANGES }
                            } else {
                                null
                            }
                        )
                    }
                }
            }

            if (!state.applyError.isNullOrBlank()) {
                item(key = "apply_error") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("receipt_apply_error")
                    ) {
                        Text(
                            text = state.applyError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Filter chips
            item(key = "filter_chips") {
                val counts = mapOf(
                    ReviewFilter.ALL to state.items.size,
                    ReviewFilter.MATCHED to state.matchedCount,
                    ReviewFilter.CHANGES to state.priceChangeCount,
                    ReviewFilter.NEW to state.newCount,
                    ReviewFilter.SKIPPED to state.skippedCount
                )
                val visibleFilters = remember(state.priceChangeCount, activeFilter) {
                    ReviewFilter.entries.filter {
                        it != ReviewFilter.CHANGES || state.priceChangeCount > 0 || activeFilter == ReviewFilter.CHANGES
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(visibleFilters) { filter ->
                        val count = counts[filter] ?: 0
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("receipt_filter_chip_${filter.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }

            items(
                items = filteredItems,
                key = { it.extracted.id }
            ) { entry ->
                ReceiptLineItemCard(
                    entry = entry,
                    currencySymbol = currencySymbol,
                    customCategories = customCategories,
                    isDark = isDark,
                    onToggleIncluded = { onToggleItemIncluded(entry.extracted.id) },
                    onUpdatePrice = { txt -> onUpdateItemPrice(entry.extracted.id, txt) },
                    onStepQuantity = { delta -> onUpdateItemQuantity(entry.extracted.id, delta) },
                    onOpenMatchPicker = { onOpenMatchPicker(entry) }
                )
            }
        }

        // Sticky bottom action bar
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    enabled = !state.isApplying,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("receipt_retake_button")
                ) {
                    Text("Rescan")
                }
                val activeCount = state.matchedCount + state.newCount
                val summaryLabel = buildString {
                    if (state.isApplying) {
                        append("Applying...")
                    } else if (activeCount == 0) {
                        append("Select items to apply")
                    } else {
                        val parts = buildList {
                            if (state.matchedCount > 0) add("Update ${state.matchedCount}")
                            if (state.newCount > 0) add("Add ${state.newCount}")
                        }
                        append(parts.joinToString(" · "))
                    }
                }
                Button(
                    onClick = onApply,
                    enabled = !state.isApplying && activeCount > 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("receipt_apply_button")
                ) {
                    if (state.isApplying) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = summaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ReceiptLineItemCard(
    entry: ReconciledReceiptItem,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onToggleIncluded: () -> Unit,
    onUpdatePrice: (String) -> Unit,
    onStepQuantity: (Int) -> Unit,
    onOpenMatchPicker: () -> Unit
) {
    val isSkipped = entry.action == ReconcileAction.SKIP
    val categoryInfo = remember(entry.extracted.categoryCode, customCategories) {
        ShoppingCategory.resolve(entry.extracted.categoryCode, customCategories)
    }
    var priceText by remember(entry.extracted.id) {
        mutableStateOf(formatEditablePrice(entry.extracted.unitPrice))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSkipped) {
            MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = 1.dp,
            color = when (entry.action) {
                ReconcileAction.UPDATE_AUDIT -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ReconcileAction.ADD_NEW -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                ReconcileAction.SKIP -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("receipt_item_card_${entry.extracted.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Checkbox(
                    checked = !isSkipped,
                    onCheckedChange = { onToggleIncluded() },
                    modifier = Modifier.testTag("receipt_item_checkbox_${entry.extracted.id}")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(categoryInfo.dotColor)
                        )
                        Text(
                            text = entry.extracted.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSkipped) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val lineSuffix = if (abs(entry.extracted.quantity - 1.0) > 0.001) {
                        " · Total ${formatMoney(currencySymbol, entry.effectiveLineTotal)}"
                    } else {
                        ""
                    }
                    Text(
                        text = formatQuantityWithUnit(entry.extracted.quantity, entry.extracted.unit) +
                            " · ${categoryInfo.label}$lineSuffix",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { next ->
                        priceText = next
                        onUpdatePrice(next)
                    },
                    enabled = !isSkipped,
                    prefix = { Text(currencySymbol) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .width(104.dp)
                        .testTag("receipt_item_price_input_${entry.extracted.id}")
                )
            }

            if (!isSkipped) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp)
                ) {
                    ReceiptQuantityStepper(
                        quantity = entry.extracted.quantity,
                        unit = entry.extracted.unit,
                        itemName = entry.extracted.name,
                        onStep = onStepQuantity,
                        testTagPrefix = "receipt_item_${entry.extracted.id}"
                    )
                    entry.priceComparison?.let { comparison ->
                        Spacer(modifier = Modifier.width(8.dp))
                        PriceChangeAlertPill(
                            comparison = comparison,
                            currencySymbol = currencySymbol,
                            isDark = isDark,
                            modifier = Modifier.testTag("receipt_item_price_alert_${entry.extracted.id}")
                        )
                    }
                }
                val matched = entry.matchedAudit
                val badgeBg = if (entry.action == ReconcileAction.UPDATE_AUDIT && matched != null) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.7f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.5f else 0.65f)
                }
                val badgeFg = if (entry.action == ReconcileAction.UPDATE_AUDIT && matched != null) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenMatchPicker)
                        .testTag("receipt_item_match_button_${entry.extracted.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (matched != null) AppIcons.Link else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(16.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            if (entry.action == ReconcileAction.UPDATE_AUDIT && matched != null) {
                                val oldPriceLabel = matched.unitPrice?.let {
                                    formatMoney(currencySymbol, it)
                                } ?: "unpriced"
                                Text(
                                    text = "Update: ${matched.itemName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${matched.listTitle} · $oldPriceLabel → ${formatMoney(currencySymbol, entry.extracted.unitPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "Add as new audit entry",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg
                                )
                            }
                        }
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuditMatchPickerDialog(
    receiptItem: ReconciledReceiptItem,
    availableAudits: List<AuditRecordEntity>,
    currencySymbol: String,
    onSelectAudit: (AuditRecordEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredAudits = remember(availableAudits, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            availableAudits.take(30)
        } else {
            availableAudits.filter {
                it.itemName.contains(trimmed, ignoreCase = true) ||
                    it.listTitle.contains(trimmed, ignoreCase = true)
            }.take(30)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Match \"${receiptItem.extracted.name}\"",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search audit history") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectAudit(null) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Add as new audit entry",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                ) {
                    items(filteredAudits, key = { it.id }) { audit ->
                        val isCurrent = receiptItem.matchedAudit?.id == audit.id
                        val dateText = DayNameFormatter.formatDateTimeSubtitle(audit.shoppedAt)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAudit(audit) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = audit.itemName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${audit.listTitle} · $dateText · " +
                                            (audit.unitPrice?.let { formatMoney(currencySymbol, it) } ?: "unpriced"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected match",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatMoney(symbol: String, value: Double): String =
    "$symbol${String.format(Locale.US, "%.2f", value)}"

private fun formatEditablePrice(value: Double): String =
    String.format(Locale.US, "%.2f", value)
