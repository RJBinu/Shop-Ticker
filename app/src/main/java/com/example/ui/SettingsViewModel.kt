package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AccentPalette
import com.example.data.AppSettings
import com.example.data.AppUpdateManager
import com.example.data.BackupStatus
import com.example.data.CardCornerStyle
import com.example.data.CardDensity
import com.example.data.DayFormatStyle
import com.example.data.FontScaleOption
import com.example.data.GitHubReleaseInfo
import com.example.data.HomeLayoutMode
import com.example.data.InstallLaunchResult
import com.example.data.ItemSortOrder
import com.example.data.ListSortOrder
import com.example.data.NoteEntity
import com.example.data.RefreshRatePreference
import com.example.data.SettingsRepository
import com.example.data.ShoppingListWithItems
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.data.TintIntensity
import com.example.data.UpdateCheckState
import com.example.data.UpdateDownloadState
import com.example.data.WorkspaceCounts
import com.example.data.WorkspaceEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val shoppingRepository: ShoppingRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            shoppingRepository.ensureWorkspacesInitialized()
        }
    }

    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val backupStatus: StateFlow<BackupStatus> = shoppingRepository.backupStatus

    val workspaces: StateFlow<List<WorkspaceEntity>> = shoppingRepository.allWorkspaces
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeWorkspace: StateFlow<WorkspaceEntity?> = shoppingRepository.activeWorkspace
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    val workspaceCounts: StateFlow<Map<String, WorkspaceCounts>> = shoppingRepository.workspaceCounts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    val trashedLists: StateFlow<List<ShoppingListWithItems>> = shoppingRepository.trashedLists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val trashedNotes: StateFlow<List<NoteEntity>> = shoppingRepository.trashedNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateState: StateFlow<UpdateCheckState> = _updateState.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private var downloadJob: Job? = null

    fun setThemeMode(mode: ThemeMode) = launch { settingsRepository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = launch { settingsRepository.setDynamicColor(enabled) }
    fun setAccentPalette(palette: AccentPalette) = launch { settingsRepository.setAccentPalette(palette) }
    fun setFontScale(scale: FontScaleOption) = launch { settingsRepository.setFontScale(scale) }
    fun setCardDensity(density: CardDensity) = launch { settingsRepository.setCardDensity(density) }
    fun setCardCornerStyle(style: CardCornerStyle) = launch { settingsRepository.setCardCornerStyle(style) }

    fun setSubtleListColors(enabled: Boolean) = launch { settingsRepository.setSubtleListColors(enabled) }
    fun setSubtleItemColors(enabled: Boolean) = launch { settingsRepository.setSubtleItemColors(enabled) }
    fun setTintIntensity(intensity: TintIntensity) = launch { settingsRepository.setTintIntensity(intensity) }
    fun setShowCardBorders(enabled: Boolean) = launch { settingsRepository.setShowCardBorders(enabled) }
    fun setShowPreviewChips(enabled: Boolean) = launch { settingsRepository.setShowPreviewChips(enabled) }
    fun setShowProgressBars(enabled: Boolean) = launch { settingsRepository.setShowProgressBars(enabled) }
    fun setRefreshRatePreference(preference: RefreshRatePreference) = launch {
        settingsRepository.setRefreshRatePreference(preference)
    }

    fun setDayFormatStyle(style: DayFormatStyle) = launch { settingsRepository.setDayFormatStyle(style) }
    fun setListNamePrefix(prefix: String) = launch { settingsRepository.setListNamePrefix(prefix) }
    fun setShowCreatedTimestamp(enabled: Boolean) = launch { settingsRepository.setShowCreatedTimestamp(enabled) }
    fun setHomeLayoutMode(mode: HomeLayoutMode) = launch { settingsRepository.setHomeLayoutMode(mode) }
    fun setListSortOrder(order: ListSortOrder) = launch { settingsRepository.setListSortOrder(order) }

    fun setDefaultUnit(unit: String) = launch { settingsRepository.setDefaultUnit(unit) }
    fun setDefaultQuantity(quantity: Double) = launch { settingsRepository.setDefaultQuantity(quantity) }
    fun setTrailingNumberAsQuantity(enabled: Boolean) = launch {
        settingsRepository.setTrailingNumberAsQuantity(enabled)
    }
    fun setStripBulletsAndNumbers(enabled: Boolean) = launch {
        settingsRepository.setStripBulletsAndNumbers(enabled)
    }
    fun setAutoInferCategory(enabled: Boolean) = launch {
        settingsRepository.setAutoInferCategory(enabled)
    }
    fun setCopyIncludeQuantities(enabled: Boolean) = launch {
        settingsRepository.setCopyIncludeQuantities(enabled)
    }
    fun setCopyOnlyUnchecked(enabled: Boolean) = launch {
        settingsRepository.setCopyOnlyUnchecked(enabled)
    }

    fun setShowCategoryTags(enabled: Boolean) = launch { settingsRepository.setShowCategoryTags(enabled) }
    fun setShowCategoryFilterBar(enabled: Boolean) = launch {
        settingsRepository.setShowCategoryFilterBar(enabled)
    }
    fun setDefaultGroupByCategory(enabled: Boolean) = launch {
        settingsRepository.setDefaultGroupByCategory(enabled)
    }
    fun setItemSortOrder(order: ItemSortOrder) = launch { settingsRepository.setItemSortOrder(order) }
    fun setShowTickedSection(enabled: Boolean) = launch { settingsRepository.setShowTickedSection(enabled) }
    fun setCollapseTickedByDefault(enabled: Boolean) = launch {
        settingsRepository.setCollapseTickedByDefault(enabled)
    }
    fun setStrikeThroughTicked(enabled: Boolean) = launch {
        settingsRepository.setStrikeThroughTicked(enabled)
    }
    fun setHapticFeedback(enabled: Boolean) = launch { settingsRepository.setHapticFeedback(enabled) }
    fun setSwipeToDeleteEnabled(enabled: Boolean) = launch {
        settingsRepository.setSwipeToDeleteEnabled(enabled)
    }
    fun setConfirmBeforeClearTicked(enabled: Boolean) = launch {
        settingsRepository.setConfirmBeforeClearTicked(enabled)
    }
    fun setCurrencySymbol(symbol: String) = launch {
        settingsRepository.setCurrencySymbol(symbol)
    }

    fun addCustomCategory(label: String, colorIndex: Int) = launch {
        val created = settingsRepository.addCustomCategory(label, colorIndex)
        if (created != null) {
            _statusMessage.value = "Added category \"${created.label}\""
        }
    }

    fun updateCustomCategory(code: String, label: String, colorIndex: Int) = launch {
        settingsRepository.updateCustomCategory(code, label, colorIndex)
        _statusMessage.value = "Updated category"
    }

    fun deleteCustomCategory(code: String) = launch {
        settingsRepository.deleteCustomCategory(code)
        _statusMessage.value = "Deleted custom category"
    }

    fun setCategoryOrder(order: List<String>) = launch {
        settingsRepository.setCategoryOrder(order)
        _statusMessage.value = "Saved custom aisle order"
    }

    fun resetCategoryOrder() = launch {
        settingsRepository.resetCategoryOrder()
        _statusMessage.value = "Aisle order reset to default"
    }

    fun setAutoBackupEnabled(enabled: Boolean) = launch {
        settingsRepository.setAutoBackupEnabled(enabled)
        if (enabled) {
            shoppingRepository.runDailyAutoBackupIfDue()
        }
    }

    fun setAutoBackupFolder(uri: String, label: String) = launch {
        settingsRepository.setAutoBackupFolder(uri, label)
        shoppingRepository.runManualAutoBackupNow()
        _statusMessage.value = "Auto-backup folder set to $label"
    }

    fun clearAutoBackupFolder() = launch {
        settingsRepository.setAutoBackupFolder("", "")
        shoppingRepository.runManualAutoBackupNow()
        _statusMessage.value = "Using default Shop ticker/backups folder"
    }

    fun runBackupSnapshotNow() = launch {
        shoppingRepository.runManualAutoBackupNow()
        _statusMessage.value = "Saved backup snapshot"
    }

    fun restoreAutoBackup() = launch {
        shoppingRepository.restoreLatestLocalAutoBackup()
            .onSuccess { count ->
                _statusMessage.value = "Restored $count list${if (count == 1) "" else "s"} from auto-backup"
            }
            .onFailure { err ->
                _statusMessage.value = err.message ?: "No auto-backup available"
            }
    }

    fun resetAllSettings() = launch {
        settingsRepository.resetActiveProfileSettings()
        val wsName = activeWorkspace.value?.name
        _statusMessage.value = if (!wsName.isNullOrBlank()) {
            "Reset settings & customizations for $wsName"
        } else {
            "All settings reset to defaults"
        }
    }

    fun copySettingsFromWorkspace(sourceWorkspaceId: String) = launch {
        val targetId = activeWorkspace.value?.id
            ?: settings.value.activeWorkspaceId.takeIf { it.isNotBlank() }
            ?: return@launch
        if (sourceWorkspaceId == targetId) return@launch
        settingsRepository.copyProfileSettings(sourceWorkspaceId, targetId)
        val sourceName = workspaces.value.firstOrNull { it.id == sourceWorkspaceId }?.name ?: "profile"
        val targetName = activeWorkspace.value?.name ?: "this profile"
        _statusMessage.value = "Copied settings from $sourceName to $targetName"
    }

    fun switchWorkspace(workspaceId: String) = launch {
        shoppingRepository.switchWorkspace(workspaceId)
        val target = workspaces.value.firstOrNull { it.id == workspaceId }
        if (target != null) {
            _statusMessage.value = "Switched to ${target.name}"
        }
    }

    fun createWorkspace(name: String, iconKey: String, colorIndex: Int) = launch {
        val created = shoppingRepository.createWorkspace(
            name = name,
            iconKey = iconKey,
            colorIndex = colorIndex,
            switchToCreated = true
        )
        if (created != null) {
            _statusMessage.value = "Switched to ${created.name}"
        }
    }

    fun updateWorkspace(workspaceId: String, name: String, iconKey: String, colorIndex: Int) = launch {
        shoppingRepository.updateWorkspace(workspaceId, name, iconKey, colorIndex)
        _statusMessage.value = "Updated account \"${name.trim().take(32)}\""
    }

    fun deleteWorkspace(workspaceId: String) = launch {
        val deleted = shoppingRepository.deleteWorkspace(workspaceId)
        _statusMessage.value = if (deleted) {
            "Deleted account"
        } else {
            "Cannot delete the last remaining account"
        }
    }

    fun clearAllLists() = launch {
        val wsName = activeWorkspace.value?.name
        shoppingRepository.deleteAllLists()
        _statusMessage.value = if (!wsName.isNullOrBlank()) {
            "Cleared shopping lists in $wsName"
        } else {
            "All shopping lists cleared"
        }
    }

    fun restoreListFromTrash(list: ShoppingListWithItems) = launch {
        shoppingRepository.restoreListFromTrash(list.list.id)
        _statusMessage.value = "Restored \"${list.list.title}\""
    }

    fun permanentlyDeleteList(list: ShoppingListWithItems) = launch {
        shoppingRepository.permanentlyDeleteList(list.list.id)
        _statusMessage.value = "Permanently deleted \"${list.list.title}\""
    }

    fun emptyTrash() = launch {
        shoppingRepository.emptyTrash()
        _statusMessage.value = "Trash emptied"
    }

    fun restoreNoteFromTrash(note: NoteEntity) = launch {
        shoppingRepository.restoreNoteFromTrash(note.id)
        val label = note.header.ifBlank { "Untitled note" }
        _statusMessage.value = "Restored \"$label\""
    }

    fun permanentlyDeleteNote(note: NoteEntity) = launch {
        shoppingRepository.permanentlyDeleteNote(note.id)
        _statusMessage.value = "Permanently deleted note"
    }

    fun emptyNotesTrash() = launch {
        shoppingRepository.emptyNotesTrash()
        _statusMessage.value = "Notes trash emptied"
    }

    fun checkForUpdates(context: Context? = null) = launch {
        val appContext = context?.applicationContext
        downloadJob?.cancel()
        downloadJob = null
        _updateDownloadState.value = UpdateDownloadState.Idle

        val slug = AppUpdateManager.DEFAULT_REPO_SLUG
        _updateState.value = UpdateCheckState.Checking
        AppUpdateManager.fetchLatestRelease(
            repoSlug = slug,
            includePreReleases = AppUpdateManager.isTestBuild()
        )
            .onSuccess { release ->
                val currentVersion = BuildConfig.VERSION_NAME
                if (AppUpdateManager.isNewerVersion(release.tagName, currentVersion)) {
                    _updateState.value = UpdateCheckState.UpdateAvailable(
                        currentVersion = currentVersion,
                        release = release
                    )
                    if (appContext != null && release.apkDownloadUrl != null) {
                        startUpdateDownload(appContext, release)
                    }
                } else {
                    _updateState.value = UpdateCheckState.UpToDate(
                        currentVersion = currentVersion,
                        latestVersion = release.tagName,
                        releasePageUrl = release.releasePageUrl
                    )
                }
            }
            .onFailure { err ->
                _updateState.value = UpdateCheckState.Error(
                    message = err.message ?: "Unable to check for updates.",
                    releasePageUrl = AppUpdateManager.DEFAULT_RELEASES_URL
                )
            }
    }

    fun startUpdateDownload(context: Context, release: GitHubReleaseInfo) {
        val url = release.apkDownloadUrl ?: return
        val appContext = context.applicationContext
        val fileName = AppUpdateManager.sanitizeApkFileName(
            rawName = release.apkFileName.orEmpty(),
            tagName = release.tagName
        )

        // If this exact APK is already cached, go straight to ReadyToInstall
        val cached = AppUpdateManager.getCachedApkIfExists(
            context = appContext,
            fileName = fileName,
            expectedSizeBytes = release.apkSizeBytes
        )
        if (cached != null) {
            _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                apkFile = cached,
                fileName = fileName,
                sizeBytes = cached.length()
            )
            return
        }

        downloadJob?.cancel()
        _updateDownloadState.value = UpdateDownloadState.Downloading(
            progress = release.apkSizeBytes?.takeIf { it > 0L }?.let { 0f },
            downloadedBytes = 0L,
            totalBytes = release.apkSizeBytes
        )

        downloadJob = viewModelScope.launch {
            AppUpdateManager.downloadApk(
                context = appContext,
                downloadUrl = url,
                fileName = fileName,
                expectedSizeBytes = release.apkSizeBytes,
                onProgress = { progressState ->
                    _updateDownloadState.value = progressState
                }
            ).onSuccess { apkFile ->
                _updateDownloadState.value = UpdateDownloadState.ReadyToInstall(
                    apkFile = apkFile,
                    fileName = fileName,
                    sizeBytes = apkFile.length()
                )
                _statusMessage.value = "Update downloaded and ready to install"
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _updateDownloadState.value = UpdateDownloadState.Failed(
                    err.message ?: "Failed to download update."
                )
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _updateDownloadState.value = UpdateDownloadState.Idle
    }

    fun installDownloadedUpdate(context: Context) {
        val ready = _updateDownloadState.value as? UpdateDownloadState.ReadyToInstall ?: return
        when (val result = AppUpdateManager.installApk(context.applicationContext, ready.apkFile)) {
            InstallLaunchResult.Launched -> Unit
            InstallLaunchResult.NeedsPermission -> {
                _statusMessage.value = "Allow installing unknown apps, then tap Install Update again"
            }
            is InstallLaunchResult.Failed -> {
                _statusMessage.value = result.message
            }
        }
    }

    override fun onCleared() {
        downloadJob?.cancel()
        super.onCleared()
    }

    fun notifyStatus(message: String) {
        _statusMessage.value = message
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val shoppingRepository: ShoppingRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(settingsRepository, shoppingRepository) as T
        }
    }
}
