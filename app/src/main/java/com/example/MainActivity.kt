package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.data.AppDatabase
import com.example.data.AppSettings
import com.example.data.SettingsRepository
import com.example.data.ShoppingRepository
import com.example.data.ThemeMode
import com.example.data.cloud.CloudSyncRepository
import com.example.data.cloud.GoogleSignInResult
import com.example.data.cloud.attemptAutoSignIn
import com.example.data.cloud.authStateFlow
import com.example.data.cloud.resolveFirebaseAuthOrNull
import com.example.data.cloud.signInWithGoogleButton
import com.example.data.cloud.signOutGoogle
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.example.ui.AuditViewModel
import com.example.ui.CloudSyncUiState
import com.example.ui.CloudSyncViewModel
import com.example.ui.HighRefreshRateController
import com.example.ui.HomeViewModel
import com.example.ui.ListDetailViewModel
import com.example.ui.ListReceiptScanViewModel
import com.example.ui.NotesViewModel
import com.example.ui.ReceiptScanViewModel
import com.example.ui.SettingsViewModel
import com.example.ui.components.ListReceiptScanSheet
import com.example.ui.components.ReceiptScanSheet
import com.example.ui.screens.AuditScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ListDetailScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.DayCartTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROUTE_HOME = "home"
private const val ROUTE_DETAIL = "detail/{listId}"
private const val ROUTE_AUDIT = "audit"
private const val ROUTE_NOTE_EDITOR = "note/{noteId}"
private const val ROUTE_SETTINGS = "settings"

class MainActivity : ComponentActivity() {

    private var sharedTextState by mutableStateOf<String?>(null)

    private val refreshRateController: HighRefreshRateController by lazy {
        HighRefreshRateController(this)
    }

    private val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(applicationContext)
    }

    private val repository: ShoppingRepository by lazy {
        ShoppingRepository.getInstance(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        refreshRateController.apply()
        extractSharedText(intent)

        setContent {
            LaunchedEffect(Unit) {
                repository.ensureWorkspacesInitialized()
                settingsRepository.settings
                    .map { it.autoBackupEnabled }
                    .distinctUntilChanged()
                    .collect { enabled ->
                        if (enabled) {
                            repository.runDailyAutoBackupIfDue()
                        }
                    }
            }
            val loadedSettings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = null
            )
            val settingsLoaded = loadedSettings != null
            val settings = loadedSettings ?: AppSettings()
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.BLACK -> true
            }
            LaunchedEffect(isDarkTheme, settings.refreshRatePreference) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            AndroidColor.TRANSPARENT,
                            AndroidColor.TRANSPARENT
                        )
                    }
                )
                refreshRateController.apply(settings.refreshRatePreference)
            }
            val firebaseAuth = remember { resolveFirebaseAuthOrNull(this@MainActivity) }
            val appScope = rememberCoroutineScope()

            DayCartTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
                accentPalette = settings.accentPalette,
                fontScale = settings.fontScale.scale
            ) {
                if (firebaseAuth == null) {
                    DayCartApp(
                        repository = repository,
                        settingsRepository = settingsRepository,
                        settings = settings,
                        pendingSharedText = sharedTextState,
                        onClearPendingSharedText = { sharedTextState = null },
                        isLocalAccount = true,
                        isCloudSyncConfigured = false
                    )
                } else {
                    val authFlow = remember(firebaseAuth) { firebaseAuth.authStateFlow() }
                    val authUser: FirebaseUser? by authFlow
                        .collectAsStateWithLifecycle(initialValue = firebaseAuth.currentUser)
                    var isAutoSigningIn by remember(firebaseAuth) {
                        mutableStateOf(false)
                    }
                    var autoSignInAttempted by remember(firebaseAuth) {
                        mutableStateOf(false)
                    }
                    var initialAuthError by remember(firebaseAuth) {
                        mutableStateOf<String?>(null)
                    }

                    LaunchedEffect(firebaseAuth, settingsLoaded, settings.useLocalAccount) {
                        if (!settingsLoaded) return@LaunchedEffect
                        if (firebaseAuth.currentUser == null && !settings.useLocalAccount && !autoSignInAttempted) {
                            autoSignInAttempted = true
                            isAutoSigningIn = true
                            try {
                                attemptAutoSignIn(
                                    context = this@MainActivity,
                                    auth = firebaseAuth
                                )
                            } finally {
                                isAutoSigningIn = false
                            }
                        } else {
                            isAutoSigningIn = false
                        }
                    }

                    val signedInUser = authUser
                    if (signedInUser == null) {
                        if (settings.useLocalAccount) {
                            DayCartApp(
                                repository = repository,
                                settingsRepository = settingsRepository,
                                settings = settings,
                                pendingSharedText = sharedTextState,
                                onClearPendingSharedText = { sharedTextState = null },
                                onSyncNow = {
                                    appScope.launch {
                                        when (val result = signInWithGoogleButton(this@MainActivity, firebaseAuth)) {
                                            is GoogleSignInResult.Success -> {
                                                settingsRepository.setUseLocalAccount(false)
                                            }
                                            is GoogleSignInResult.Cancelled -> Unit
                                            is GoogleSignInResult.Error -> {
                                                initialAuthError = result.message
                                                settingsRepository.setUseLocalAccount(false)
                                            }
                                        }
                                    }
                                },
                                onSignOut = {
                                    appScope.launch {
                                        initialAuthError = null
                                        settingsRepository.setUseLocalAccount(false)
                                    }
                                },
                                isLocalAccount = true,
                                isCloudSyncConfigured = true
                            )
                        } else {
                            AuthScreen(
                                themeMode = settings.themeMode,
                                isAutoSigningIn = isAutoSigningIn,
                                initialError = initialAuthError,
                                onContinueWithLocalAccount = {
                                    appScope.launch {
                                        initialAuthError = null
                                        settingsRepository.setUseLocalAccount(true)
                                    }
                                }
                            )
                        }
                    } else {
                        key(signedInUser.uid) {
                            val dbId = remember { getString(R.string.firestore_database_id) }
                            val firestoreDb = remember(dbId) {
                                runCatching { FirebaseFirestore.getInstance(dbId) }.getOrNull()
                            }
                            if (firestoreDb == null) {
                                DayCartApp(
                                    repository = repository,
                                    settingsRepository = settingsRepository,
                                    settings = settings,
                                    pendingSharedText = sharedTextState,
                                    onClearPendingSharedText = { sharedTextState = null },
                                    userEmail = signedInUser.email,
                                    userDisplayName = signedInUser.displayName,
                                    onSignOut = {
                                        appScope.launch {
                                            signOutGoogle(applicationContext, firebaseAuth)
                                        }
                                    },
                                    isCloudSyncConfigured = false
                                )
                            } else {
                                val cloudSyncViewModel: CloudSyncViewModel = viewModel(
                                    key = signedInUser.uid,
                                    factory = viewModelFactory {
                                        initializer {
                                            val cloudRepo = CloudSyncRepository(
                                                db = firestoreDb,
                                                shoppingDao = AppDatabase.getInstance(applicationContext).shoppingDao(),
                                                settingsRepository = settingsRepository,
                                                context = applicationContext,
                                                auth = firebaseAuth
                                            )
                                            CloudSyncViewModel(
                                                repository = cloudRepo,
                                                currentUserId = signedInUser.uid
                                            )
                                        }
                                    }
                                )
                                val cloudSyncState by cloudSyncViewModel.uiState.collectAsStateWithLifecycle()

                                DayCartApp(
                                    repository = repository,
                                    settingsRepository = settingsRepository,
                                    settings = settings,
                                    pendingSharedText = sharedTextState,
                                    onClearPendingSharedText = { sharedTextState = null },
                                    cloudSyncState = cloudSyncState,
                                    userEmail = signedInUser.email,
                                    userDisplayName = signedInUser.displayName,
                                    onSyncNow = { cloudSyncViewModel.syncNow() },
                                    onSignOut = {
                                        appScope.launch {
                                            settingsRepository.setUseLocalAccount(false)
                                            signOutGoogle(applicationContext, firebaseAuth)
                                        }
                                    },
                                    isCloudSyncConfigured = true
                                )
                            }
                        }
                    }
                }
            }
        }
        window.decorView.post {
            refreshRateController.apply()
        }
    }

    override fun onStart() {
        super.onStart()
        refreshRateController.startListening()
        refreshRateController.apply()
    }

    override fun onStop() {
        refreshRateController.stopListening()
        super.onStop()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refreshRateController.apply()
    }

    override fun onResume() {
        super.onResume()
        refreshRateController.apply()
        lifecycleScope.launch {
            if (settingsRepository.settings.first().autoBackupEnabled) {
                repository.runDailyAutoBackupIfDue()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshRateController.apply()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractSharedText(intent)
    }

    private fun extractSharedText(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)
            if (!text.isNullOrBlank()) {
                sharedTextState = text
            }
        }
    }
}

@Composable
private fun DayCartApp(
    repository: ShoppingRepository,
    settingsRepository: SettingsRepository,
    settings: AppSettings,
    pendingSharedText: String?,
    onClearPendingSharedText: () -> Unit,
    cloudSyncState: CloudSyncUiState = CloudSyncUiState(),
    userEmail: String? = null,
    userDisplayName: String? = null,
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit = {},
    isLocalAccount: Boolean = false,
    isCloudSyncConfigured: Boolean = false
) {
    val navController = rememberNavController()
    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(repository, settingsRepository)
    )
    val receiptScanViewModel: ReceiptScanViewModel = viewModel(
        factory = ReceiptScanViewModel.Factory(repository)
    )
    val receiptScanState by receiptScanViewModel.uiState.collectAsStateWithLifecycle()
    val appActiveWorkspace by homeViewModel.activeWorkspace.collectAsStateWithLifecycle()
    var showReceiptScanner by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            homeViewModel.exportBackup(uri)
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            val label = com.example.data.LocalBackupManager.resolveFolderDisplayName(uri)
            homeViewModel.setAutoBackupFolder(uri.toString(), label)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            homeViewModel.importBackup(uri)
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME,
        enterTransition = {
            fadeIn(animationSpec = tween(180)) +
                slideInHorizontally(
                    initialOffsetX = { it / 10 },
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                )
        },
        exitTransition = {
            fadeOut(animationSpec = tween(140)) +
                slideOutHorizontally(
                    targetOffsetX = { -it / 16 },
                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                )
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(180)) +
                slideInHorizontally(
                    initialOffsetX = { -it / 16 },
                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                )
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(140)) +
                slideOutHorizontally(
                    targetOffsetX = { it / 10 },
                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                )
        }
    ) {
        composable(ROUTE_HOME) {
            val auditViewModel: AuditViewModel = viewModel(
                factory = AuditViewModel.Factory(repository, settingsRepository.settings)
            )
            val notesViewModel: NotesViewModel = viewModel(
                factory = NotesViewModel.Factory(repository)
            )
            val lists by homeViewModel.lists.collectAsStateWithLifecycle()
            val trashedLists by homeViewModel.trashedLists.collectAsStateWithLifecycle()
            val totalListCount by homeViewModel.totalListCount.collectAsStateWithLifecycle()
            val searchQuery by homeViewModel.searchQuery.collectAsStateWithLifecycle()
            val backupStatus by homeViewModel.backupStatus.collectAsStateWithLifecycle()
            val suggestedTitle by homeViewModel.suggestedDayTitle.collectAsStateWithLifecycle()
            val statusMessage by homeViewModel.statusMessage.collectAsStateWithLifecycle()
            val templates by homeViewModel.templates.collectAsStateWithLifecycle()
            val itemSuggestions by homeViewModel.itemSuggestions.collectAsStateWithLifecycle()
            val auditUiState by auditViewModel.uiState.collectAsStateWithLifecycle()
            val auditTargetLists by auditViewModel.targetLists.collectAsStateWithLifecycle()
            val notes by notesViewModel.notes.collectAsStateWithLifecycle()
            val trashedNotes by notesViewModel.trashedNotes.collectAsStateWithLifecycle()
            val totalNotesCount by notesViewModel.totalNoteCount.collectAsStateWithLifecycle()
            val notesSearchQuery by notesViewModel.searchQuery.collectAsStateWithLifecycle()
            val workspaces by homeViewModel.workspaces.collectAsStateWithLifecycle()
            val activeWorkspace by homeViewModel.activeWorkspace.collectAsStateWithLifecycle()
            val workspaceCounts by homeViewModel.workspaceCounts.collectAsStateWithLifecycle()

            HomeScreen(
                lists = lists,
                totalListCount = totalListCount,
                searchQuery = searchQuery,
                settings = settings,
                backupStatus = backupStatus,
                suggestedDayTitle = suggestedTitle,
                statusMessage = statusMessage,
                pendingSharedText = pendingSharedText,
                auditUiState = auditUiState,
                notes = notes,
                totalNotesCount = totalNotesCount,
                notesSearchQuery = notesSearchQuery,
                templates = templates,
                itemSuggestions = itemSuggestions,
                trashedLists = trashedLists,
                trashedNotes = trashedNotes,
                onClearPendingSharedText = onClearPendingSharedText,
                onRefreshSuggestedTitle = { homeViewModel.refreshSuggestedDayTitle() },
                onSearchQueryChange = homeViewModel::setSearchQuery,
                onCreateFromText = { rawText, customTitle ->
                    homeViewModel.createListFromText(rawText, customTitle) { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onCreateEmptyList = {
                    homeViewModel.createEmptyList { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onCreateListFromTemplate = { templateId ->
                    homeViewModel.createListFromTemplate(templateId) { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onSaveListAsTemplate = homeViewModel::saveListAsTemplate,
                onCreateEmptyTemplate = homeViewModel::createEmptyTemplate,
                onRenameTemplate = homeViewModel::renameTemplate,
                onDeleteTemplate = homeViewModel::deleteTemplate,
                onAddTemplateItem = homeViewModel::addTemplateItem,
                onUpdateTemplateItemDetails = homeViewModel::updateTemplateItemDetails,
                onDeleteTemplateItem = homeViewModel::deleteTemplateItem,
                onOpenList = { listId ->
                    navController.navigate("detail/$listId")
                },
                onRenameList = { listId, newTitle ->
                    homeViewModel.renameList(listId, newTitle)
                },
                onToggleListPinned = homeViewModel::toggleListPinned,
                onUpdateItemDetails = homeViewModel::updateItemDetails,
                onAddCustomCategory = homeViewModel::addCustomCategory,
                onDeleteList = { list ->
                    homeViewModel.deleteList(list)
                },
                onRestoreDeletedList = { list ->
                    homeViewModel.restoreDeletedList(list)
                },
                onRestoreListFromTrash = homeViewModel::restoreListFromTrash,
                onPermanentlyDeleteList = homeViewModel::permanentlyDeleteList,
                onEmptyTrash = homeViewModel::emptyTrash,
                onDuplicateList = { list ->
                    homeViewModel.duplicateList(list) { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onMoveUncheckedToNewList = { list ->
                    homeViewModel.moveUncheckedItemsToNewList(list) { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onMergeLists = homeViewModel::mergeLists,
                onChooseBackupFolder = {
                    folderPickerLauncher.launch(null)
                },
                onExportBackup = {
                    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exportLauncher.launch("shop-ticker-backup-$dateStamp.json")
                },
                onImportBackup = {
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onRestoreAutoBackup = {
                    homeViewModel.restoreAutoBackup()
                },
                onRetryAutoBackup = {
                    homeViewModel.retryAutoBackup()
                },
                onSelectAuditPeriod = auditViewModel::setPeriod,
                onStepAuditPeriod = auditViewModel::stepPeriod,
                onSelectAuditViewMode = auditViewModel::setViewMode,
                onSelectAuditSortField = auditViewModel::selectSortField,
                onToggleAuditSortDirection = auditViewModel::toggleSortDirection,
                onAuditSearchQueryChange = auditViewModel::setSearchQuery,
                onSelectAuditCategoryFilter = auditViewModel::setCategoryFilter,
                onSelectAuditUnitFilter = auditViewModel::setUnitFilter,
                onSelectAuditListFilter = auditViewModel::setListTitleFilter,
                onClearAuditFilters = auditViewModel::clearAllFilters,
                onDeleteAuditRecord = auditViewModel::deleteAuditRecord,
                onClearAuditHistory = auditViewModel::clearAuditHistory,
                onOpenReceiptScanner = { showReceiptScanner = true },
                auditTargetLists = auditTargetLists,
                onAddAuditItemToList = { targetListId, name, quantity, unit, category ->
                    auditViewModel.addAuditItemToList(
                        targetListId = targetListId,
                        name = name,
                        quantity = quantity,
                        unit = unit,
                        category = category
                    )
                },
                onNotesSearchQueryChange = notesViewModel::setSearchQuery,
                onOpenNote = { noteId ->
                    navController.navigate("note/$noteId")
                },
                onCreateListFromNote = { note ->
                    homeViewModel.createListFromNote(note.header, note.body) { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onDeleteNote = { note ->
                    notesViewModel.deleteNote(note.id)
                },
                onRestoreNote = { note ->
                    notesViewModel.restoreNote(note)
                },
                onRestoreNoteFromTrash = notesViewModel::restoreNoteFromTrash,
                onPermanentlyDeleteNote = notesViewModel::permanentlyDeleteNote,
                onEmptyNotesTrash = notesViewModel::emptyNotesTrash,
                onOpenSettings = {
                    navController.navigate(ROUTE_SETTINGS)
                },
                onClearStatusMessage = {
                    homeViewModel.clearStatusMessage()
                },
                workspaces = workspaces,
                activeWorkspace = activeWorkspace,
                workspaceCounts = workspaceCounts,
                onSwitchWorkspace = homeViewModel::switchWorkspace,
                onCreateWorkspace = homeViewModel::createWorkspace,
                onUpdateWorkspace = homeViewModel::updateWorkspace,
                onDeleteWorkspace = homeViewModel::deleteWorkspace
            )
        }

        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(navArgument("listId") { type = NavType.LongType })
        ) { backStackEntry ->
            val listId = backStackEntry.arguments?.getLong("listId") ?: return@composable
            val detailViewModel: ListDetailViewModel = viewModel(
                key = "list_detail_$listId",
                factory = ListDetailViewModel.Factory(listId, repository, settingsRepository)
            )
            val uiState by detailViewModel.uiState.collectAsStateWithLifecycle()
            val itemSuggestions by detailViewModel.itemSuggestions.collectAsStateWithLifecycle()
            val templates by detailViewModel.templates.collectAsStateWithLifecycle()
            val otherLists by detailViewModel.otherLists.collectAsStateWithLifecycle()
            val listReceiptScanViewModel: ListReceiptScanViewModel = viewModel(
                key = "list_receipt_scan_$listId",
                factory = ListReceiptScanViewModel.Factory(listId, repository)
            )
            val listReceiptScanState by listReceiptScanViewModel.uiState.collectAsStateWithLifecycle()
            var showListReceiptScanner by rememberSaveable(listId) { mutableStateOf(false) }

            ListDetailScreen(
                uiState = uiState,
                itemSuggestions = itemSuggestions,
                templates = templates,
                otherLists = otherLists,
                onBack = { navController.popBackStack() },
                onToggleItem = detailViewModel::toggleItem,
                onAddQuickItem = detailViewModel::addQuickItem,
                onAppendVerticalText = detailViewModel::appendVerticalText,
                onUpdateItemDetails = detailViewModel::updateItemDetails,
                onStepItemQuantity = detailViewModel::stepItemQuantity,
                onReorderUncheckedItems = detailViewModel::reorderUncheckedItems,
                onAddCustomCategory = detailViewModel::addCustomCategory,
                onUpdateCategoryOrder = detailViewModel::updateCategoryOrder,
                onResetCategoryOrder = detailViewModel::resetCategoryOrder,
                onUpdateListBudget = detailViewModel::updateListBudget,
                onUpdateItemUnitPrice = detailViewModel::updateItemUnitPrice,
                onAddQuickItemWithPrice = detailViewModel::addQuickItem,
                onUpdateItemDetailsWithPrice = detailViewModel::updateItemDetails,
                onDeleteItem = detailViewModel::deleteItem,
                onRestoreItem = detailViewModel::restoreItem,
                onRenameList = detailViewModel::renameList,
                onUncheckAll = detailViewModel::uncheckAll,
                onDeleteAllChecked = detailViewModel::deleteAllChecked,
                onSelectCategoryFilter = detailViewModel::selectCategoryFilter,
                onToggleGroupByCategory = detailViewModel::toggleGroupByCategory,
                onSaveAsTemplate = detailViewModel::saveCurrentListAsTemplate,
                onAppendTemplateToList = detailViewModel::appendTemplateToList,
                onDuplicateList = {
                    detailViewModel.duplicateCurrentList { newId ->
                        navController.navigate("detail/$newId")
                    }
                },
                onMoveUncheckedToNewList = {
                    detailViewModel.moveUncheckedToNewList { newId ->
                        if (newId != null) {
                            navController.navigate("detail/$newId")
                        }
                    }
                },
                onMergeWithList = { targetListId, moveCurrentToTrash ->
                    detailViewModel.mergeWithList(targetListId, moveCurrentToTrash) { _, moved ->
                        if (moved) {
                            navController.popBackStack()
                        }
                    }
                },
                onBulkDeleteItems = { ids ->
                    detailViewModel.bulkDeleteItems(ids)
                },
                onBulkRecategorizeItems = { ids, categoryCode ->
                    detailViewModel.bulkRecategorizeItems(ids, categoryCode)
                },
                onBulkMoveItemsToList = { ids, targetListId ->
                    detailViewModel.bulkMoveItemsToExistingList(ids, targetListId) {}
                },
                onBulkMoveItemsToNewList = { ids ->
                    detailViewModel.bulkMoveItemsToNewList(ids) { newId ->
                        if (newId != null) {
                            navController.navigate("detail/$newId")
                        }
                    }
                },
                onBuildCopyText = { detailViewModel.buildVerticalCopyText() },
                onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                onOpenReceiptScanner = { showListReceiptScanner = true }
            )

            if (showListReceiptScanner) {
                val systemDark = isSystemInDarkTheme()
                val isDark = when (settings.themeMode) {
                    ThemeMode.SYSTEM -> systemDark
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK, ThemeMode.BLACK -> true
                }
                val scanContext = androidx.compose.ui.platform.LocalContext.current
                val toastScope = rememberCoroutineScope()
                ListReceiptScanSheet(
                    uiState = listReceiptScanState,
                    listTitle = uiState.listTitle,
                    currencySymbol = settings.currencySymbol,
                    customCategories = settings.customCategories,
                    isDark = isDark,
                    onImageSelected = { uri ->
                        listReceiptScanViewModel.scanFromUri(
                            context = scanContext,
                            uri = uri,
                            customCategories = settings.customCategories
                        )
                    },
                    onRetryScan = listReceiptScanViewModel::retryLastScan,
                    onRetake = listReceiptScanViewModel::reset,
                    onToggleMarkMatchedChecked = listReceiptScanViewModel::toggleMarkMatchedAsChecked,
                    onToggleItemIncluded = listReceiptScanViewModel::toggleItemIncluded,
                    onUpdateItemPrice = listReceiptScanViewModel::updateItemPrice,
                    onUpdateItemQuantity = listReceiptScanViewModel::updateItemQuantity,
                    onAssignListItemMatch = listReceiptScanViewModel::assignListItemMatch,
                    onApplyToList = {
                        listReceiptScanViewModel.applyToList { result ->
                            showListReceiptScanner = false
                            val parts = buildList {
                                if (result.updatedCount > 0) add("priced ${result.updatedCount}")
                                if (result.addedCount > 0) add("added ${result.addedCount}")
                                if (result.checkedCount > 0) add("checked ${result.checkedCount}")
                            }
                            val msg = "Receipt applied: " + parts.joinToString(", ").ifEmpty { "no changes" }
                            toastScope.launch {
                                android.widget.Toast.makeText(
                                    scanContext,
                                    msg,
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    onDismiss = {
                        showListReceiptScanner = false
                        listReceiptScanViewModel.reset()
                    }
                )
            }
        }

        composable(ROUTE_SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(settingsRepository, repository)
            )
            val currentSettings by settingsViewModel.settings.collectAsStateWithLifecycle()
            val backupStatus by settingsViewModel.backupStatus.collectAsStateWithLifecycle()
            val statusMessage by settingsViewModel.statusMessage.collectAsStateWithLifecycle()
            val workspaces by settingsViewModel.workspaces.collectAsStateWithLifecycle()
            val activeWorkspace by settingsViewModel.activeWorkspace.collectAsStateWithLifecycle()
            val workspaceCounts by settingsViewModel.workspaceCounts.collectAsStateWithLifecycle()

            SettingsScreen(
                settings = currentSettings,
                backupStatus = backupStatus,
                statusMessage = statusMessage,
                viewModel = settingsViewModel,
                onChooseBackupFolder = {
                    folderPickerLauncher.launch(null)
                },
                onExportBackup = {
                    val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    exportLauncher.launch("shop-ticker-backup-$dateStamp.json")
                },
                onImportBackup = {
                    importLauncher.launch(arrayOf("application/json", "*/*"))
                },
                onBack = { navController.popBackStack() },
                cloudSyncState = cloudSyncState,
                userEmail = userEmail,
                userDisplayName = userDisplayName,
                onSyncNow = onSyncNow,
                onSignOut = onSignOut,
                isLocalAccount = isLocalAccount,
                isCloudSyncConfigured = isCloudSyncConfigured,
                workspaces = workspaces,
                activeWorkspace = activeWorkspace,
                workspaceCounts = workspaceCounts,
                onSwitchWorkspace = settingsViewModel::switchWorkspace,
                onCreateWorkspace = settingsViewModel::createWorkspace,
                onUpdateWorkspace = settingsViewModel::updateWorkspace,
                onDeleteWorkspace = settingsViewModel::deleteWorkspace
            )
        }

        composable(ROUTE_AUDIT) {
            val auditViewModel: AuditViewModel = viewModel(
                factory = AuditViewModel.Factory(repository, settingsRepository.settings)
            )
            val uiState by auditViewModel.uiState.collectAsStateWithLifecycle()
            val targetLists by auditViewModel.targetLists.collectAsStateWithLifecycle()

            AuditScreen(
                uiState = uiState,
                onBack = { navController.popBackStack() },
                onSelectPeriod = auditViewModel::setPeriod,
                onStepPeriod = auditViewModel::stepPeriod,
                onSelectViewMode = auditViewModel::setViewMode,
                onSelectSortField = auditViewModel::selectSortField,
                onToggleSortDirection = auditViewModel::toggleSortDirection,
                onSearchQueryChange = auditViewModel::setSearchQuery,
                onSelectCategoryFilter = auditViewModel::setCategoryFilter,
                onSelectUnitFilter = auditViewModel::setUnitFilter,
                onSelectListFilter = auditViewModel::setListTitleFilter,
                onClearAllFilters = auditViewModel::clearAllFilters,
                onDeleteAuditRecord = auditViewModel::deleteAuditRecord,
                onClearAuditHistory = auditViewModel::clearAuditHistory,
                targetLists = targetLists,
                onAddAuditItemToList = { targetListId, name, quantity, unit, category ->
                    auditViewModel.addAuditItemToList(
                        targetListId = targetListId,
                        name = name,
                        quantity = quantity,
                        unit = unit,
                        category = category
                    )
                },
                onOpenList = { listId ->
                    navController.navigate("detail/$listId")
                },
                onOpenReceiptScanner = { showReceiptScanner = true }
            )
        }

        composable(
            route = ROUTE_NOTE_EDITOR,
            arguments = listOf(navArgument("noteId") { type = NavType.LongType })
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
            NoteEditorScreen(
                noteId = noteId,
                repository = repository,
                onBack = { navController.popBackStack() },
                onListCreated = { newListId ->
                    navController.navigate("detail/$newListId") {
                        popUpTo(ROUTE_HOME)
                    }
                }
            )
        }
    }

    if (showReceiptScanner) {
        val systemDark = isSystemInDarkTheme()
        val isDark = when (settings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.BLACK -> true
        }
        val scanContext = androidx.compose.ui.platform.LocalContext.current
        val toastScope = rememberCoroutineScope()
        ReceiptScanSheet(
            uiState = receiptScanState,
            activeWorkspaceName = appActiveWorkspace?.name ?: "Home",
            currencySymbol = settings.currencySymbol,
            customCategories = settings.customCategories,
            isDark = isDark,
            onImageSelected = { uri ->
                receiptScanViewModel.scanFromUri(
                    context = scanContext,
                    uri = uri,
                    customCategories = settings.customCategories
                )
            },
            onRetryScan = receiptScanViewModel::retryLastScan,
            onRetake = receiptScanViewModel::reset,
            onMerchantNameChange = receiptScanViewModel::updateMerchantName,
            onToggleItemIncluded = receiptScanViewModel::toggleItemIncluded,
            onUpdateItemPrice = receiptScanViewModel::updateItemPrice,
            onUpdateItemQuantity = receiptScanViewModel::updateItemQuantity,
            onAssignAuditMatch = receiptScanViewModel::assignAuditMatch,
            onApplyReconciliation = {
                receiptScanViewModel.applyReconciliation { result ->
                    showReceiptScanner = false
                    val msg = buildString {
                        append("Receipt reconciled: ")
                        val parts = buildList {
                            if (result.updatedCount > 0) add("updated ${result.updatedCount}")
                            if (result.addedCount > 0) add("added ${result.addedCount}")
                        }
                        append(parts.joinToString(", ").ifEmpty { "no changes" })
                    }
                    toastScope.launch {
                        android.widget.Toast.makeText(
                            scanContext,
                            msg,
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDismiss = {
                showReceiptScanner = false
                receiptScanViewModel.reset()
            }
        )
    }
}
