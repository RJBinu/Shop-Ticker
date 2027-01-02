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
import androidx.compose.material3.Switch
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
import com.example.data.ShoppingItemEntity
import com.example.domain.CustomCategory
import com.example.domain.ListReconcileAction
import com.example.domain.ReconciledListItem
import com.example.domain.ShoppingCategory
import com.example.domain.formatQuantityWithUnit
import com.example.ui.ListReceiptScanUiState
import com.example.ui.theme.AppIcons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class ListReviewFilter(val label: String) {
    ALL("All"),
    MATCHED("Matched"),
    CHANGES("Changes"),
    NEW("New"),
    SKIPPED("Skipped")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListReceiptScanSheet(
    uiState: ListReceiptScanUiState,
    listTitle: String,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onImageSelected: (Uri) -> Unit,
    onRetryScan: () -> Unit,
    onRetake: () -> Unit,
    onToggleMarkMatchedChecked: () -> Unit,
    onToggleItemIncluded: (Int) -> Unit,
    onUpdateItemPrice: (Int, String) -> Unit,
    onAssignListItemMatch: (Int, ShoppingItemEntity?) -> Unit,
    onApplyToList: () -> Unit,
    onDismiss: () -> Unit,
    onUpdateItemQuantity: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingCaptureUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var matchingItemTarget by remember { mutableStateOf<ReconciledListItem?>(null) }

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
        modifier = Modifier.testTag("list_receipt_scan_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (uiState is ListReceiptScanUiState.Review) {
                        Modifier.fillMaxHeight(0.90f)
                    } else {
                        Modifier
                    }
                )
                .navigationBarsPadding()
        ) {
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
                            is ListReceiptScanUiState.Review -> "Review & insert prices"
                            is ListReceiptScanUiState.Scanning -> "Scanning receipt"
                            is ListReceiptScanUiState.Error -> "Scan couldn't finish"
                            ListReceiptScanUiState.Idle -> "Scan receipt for prices"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = listTitle.ifBlank { "Shopping List" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("list_receipt_close_button")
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
                label = "list_receipt_scan_content",
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (uiState is ListReceiptScanUiState.Review) Modifier.weight(1f) else Modifier
                    )
            ) { state ->
                when (state) {
                    ListReceiptScanUiState.Idle -> {
                        ListReceiptIdleContent(
                            listTitle = listTitle,
                            captureError = captureError,
                            onTakePhoto = launchCamera,
                            onPickPhoto = launchGallery
                        )
                    }

                    is ListReceiptScanUiState.Scanning -> {
                        ListReceiptScanningContent(state = state)
                    }

                    is ListReceiptScanUiState.Error -> {
                        ListReceiptErrorContent(
                            state = state,
                            onRetry = onRetryScan,
                            onTakeNew = launchCamera,
                            onPickPhoto = launchGallery
                        )
                    }

                    is ListReceiptScanUiState.Review -> {
                        ListReceiptReviewContent(
                            state = state,
                            currencySymbol = currencySymbol,
                            customCategories = customCategories,
                            isDark = isDark,
                            onToggleMarkMatchedChecked = onToggleMarkMatchedChecked,
                            onToggleItemIncluded = onToggleItemIncluded,
                            onUpdateItemPrice = onUpdateItemPrice,
                            onUpdateItemQuantity = onUpdateItemQuantity,
                            onOpenMatchPicker = { item -> matchingItemTarget = item },
                            onRetake = onRetake,
                            onApply = onApplyToList
                        )
                    }
                }
            }
        }
    }

    val reviewState = uiState as? ListReceiptScanUiState.Review
    val targetItem = matchingItemTarget
    if (reviewState != null && targetItem != null) {
        ListItemMatchPickerDialog(
            receiptItem = targetItem,
            availableListItems = reviewState.availableListItems,
            currencySymbol = currencySymbol,
            onSelectItem = { item ->
                onAssignListItemMatch(targetItem.extracted.id, item)
                matchingItemTarget = null
            },
            onDismiss = { matchingItemTarget = null }
        )
    }
}

@Composable
private fun ListReceiptIdleContent(
    listTitle: String,
    captureError: String?,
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
                    text = "Fill item prices automatically",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Snap or pick your receipt after shopping. Gemini extracts each price and matches it to items in \"${listTitle.ifBlank { "this list" }}\".",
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
                .testTag("list_scan_take_photo_button")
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
                .testTag("list_scan_pick_gallery_button")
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
private fun ListReceiptScanningContent(state: ListReceiptScanUiState.Scanning) {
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
private fun ListReceiptErrorContent(
    state: ListReceiptScanUiState.Error,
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
                    .testTag("list_receipt_retry_button")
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
private fun ListReceiptReviewContent(
    state: ListReceiptScanUiState.Review,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onToggleMarkMatchedChecked: () -> Unit,
    onToggleItemIncluded: (Int) -> Unit,
    onUpdateItemPrice: (Int, String) -> Unit,
    onUpdateItemQuantity: (Int, Int) -> Unit,
    onOpenMatchPicker: (ReconciledListItem) -> Unit,
    onRetake: () -> Unit,
    onApply: () -> Unit
) {
    var activeFilter by remember { mutableStateOf(ListReviewFilter.ALL) }
    val filteredItems = remember(state.items, activeFilter) {
        when (activeFilter) {
            ListReviewFilter.ALL -> state.items
            ListReviewFilter.MATCHED -> state.items.filter { it.action == ListReconcileAction.UPDATE_ITEM }
            ListReviewFilter.CHANGES -> state.items.filter {
                it.action != ListReconcileAction.SKIP && it.priceComparison?.isSignificantChange == true
            }
            ListReviewFilter.NEW -> state.items.filter { it.action == ListReconcileAction.ADD_NEW }
            ListReviewFilter.SKIPPED -> state.items.filter { it.action == ListReconcileAction.SKIP }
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
            item(key = "list_receipt_summary") {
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
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.receipt.merchantName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$receiptDateLabel · ${state.matchedCount} matched · ${state.newCount} new",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatMoney(currencySymbol, state.activeSum),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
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
                                { activeFilter = ListReviewFilter.CHANGES }
                            } else {
                                null
                            }
                        )

                        if (state.uncheckedMatchedCount > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onToggleMarkMatchedChecked() }
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Check off matched items",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tick ${state.uncheckedMatchedCount} unchecked item${if (state.uncheckedMatchedCount == 1) "" else "s"} and log in audit history",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = state.markMatchedAsChecked,
                                    onCheckedChange = { onToggleMarkMatchedChecked() },
                                    modifier = Modifier.testTag("list_receipt_check_matched_switch")
                                )
                            }
                        }
                    }
                }
            }

            if (!state.applyError.isNullOrBlank()) {
                item(key = "list_apply_error") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("list_receipt_apply_error")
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

            item(key = "list_filter_chips") {
                val counts = mapOf(
                    ListReviewFilter.ALL to state.items.size,
                    ListReviewFilter.MATCHED to state.matchedCount,
                    ListReviewFilter.CHANGES to state.priceChangeCount,
                    ListReviewFilter.NEW to state.newCount,
                    ListReviewFilter.SKIPPED to state.skippedCount
                )
                val visibleFilters = remember(state.priceChangeCount, activeFilter) {
                    ListReviewFilter.entries.filter {
                        it != ListReviewFilter.CHANGES || state.priceChangeCount > 0 || activeFilter == ListReviewFilter.CHANGES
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
                                .testTag("list_receipt_filter_chip_${filter.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }

            items(
                items = filteredItems,
                key = { it.extracted.id }
            ) { entry ->
                ListReceiptLineItemCard(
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
                        .testTag("list_receipt_retake_button")
                ) {
                    Text("Rescan")
                }
                val activeCount = state.matchedCount + state.newCount
                val summaryLabel = buildString {
                    if (state.isApplying) {
                        append("Saving prices...")
                    } else if (activeCount == 0) {
                        append("Select items to apply")
                    } else {
                        val parts = buildList {
                            if (state.matchedCount > 0) add("Price ${state.matchedCount}")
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
                        .testTag("list_receipt_apply_button")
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
private fun ListReceiptLineItemCard(
    entry: ReconciledListItem,
    currencySymbol: String,
    customCategories: List<CustomCategory>,
    isDark: Boolean,
    onToggleIncluded: () -> Unit,
    onUpdatePrice: (String) -> Unit,
    onStepQuantity: (Int) -> Unit,
    onOpenMatchPicker: () -> Unit
) {
    val isSkipped = entry.action == ListReconcileAction.SKIP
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
                ListReconcileAction.UPDATE_ITEM -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                ListReconcileAction.ADD_NEW -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                ListReconcileAction.SKIP -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("list_receipt_item_card_${entry.extracted.id}")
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
                    modifier = Modifier.testTag("list_receipt_item_checkbox_${entry.extracted.id}")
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
                        .testTag("list_receipt_item_price_input_${entry.extracted.id}")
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
                        testTagPrefix = "list_receipt_item_${entry.extracted.id}"
                    )
                    entry.priceComparison?.let { comparison ->
                        Spacer(modifier = Modifier.width(8.dp))
                        PriceChangeAlertPill(
                            comparison = comparison,
                            currencySymbol = currencySymbol,
                            isDark = isDark,
                            modifier = Modifier.testTag("list_receipt_item_price_alert_${entry.extracted.id}")
                        )
                    }
                }
                val matched = entry.matchedItem
                val badgeBg = if (entry.action == ListReconcileAction.UPDATE_ITEM && matched != null) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.7f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.5f else 0.65f)
                }
                val badgeFg = if (entry.action == ListReconcileAction.UPDATE_ITEM && matched != null) {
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
                        .testTag("list_receipt_item_match_button_${entry.extracted.id}")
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
                            if (entry.action == ListReconcileAction.UPDATE_ITEM && matched != null) {
                                val oldPriceLabel = matched.unitPrice?.let {
                                    formatMoney(currencySymbol, it)
                                } ?: "unpriced"
                                val statusTag = if (matched.isChecked) "checked" else "unchecked"
                                Text(
                                    text = "Update: ${matched.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = badgeFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$statusTag · $oldPriceLabel → ${formatMoney(currencySymbol, entry.extracted.unitPrice)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "Add to list as bought",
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
private fun ListItemMatchPickerDialog(
    receiptItem: ReconciledListItem,
    availableListItems: List<ShoppingItemEntity>,
    currencySymbol: String,
    onSelectItem: (ShoppingItemEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filteredItems = remember(availableListItems, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            availableListItems
        } else {
            availableListItems.filter { it.name.contains(trimmed, ignoreCase = true) }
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
                    placeholder = { Text("Search items in this list") },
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
                        .clickable { onSelectItem(null) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Add to list as new bought item",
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
                    items(filteredItems, key = { it.id }) { listItem ->
                        val isCurrent = receiptItem.matchedItem?.id == listItem.id
                        val priceLabel = listItem.unitPrice?.let {
                            formatMoney(currencySymbol, it)
                        } ?: "unpriced"
                        val qtyLabel = formatQuantityWithUnit(listItem.quantity, listItem.unit)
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
                                .clickable { onSelectItem(listItem) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = listItem.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$qtyLabel · ${if (listItem.isChecked) "checked" else "unchecked"} · $priceLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected item",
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
