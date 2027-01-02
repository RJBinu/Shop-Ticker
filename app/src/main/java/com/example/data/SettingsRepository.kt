package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.CustomCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "daycart_app_settings"
)

class SettingsRepository(private val context: Context) {

    private object GlobalKeys {
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_FOLDER_URI = stringPreferencesKey("auto_backup_folder_uri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("auto_backup_folder_label")
        val USE_LOCAL_ACCOUNT = booleanPreferencesKey("use_local_account")
        val ACTIVE_WORKSPACE_ID = stringPreferencesKey("active_workspace_id")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
    }

    private object ProfileKeyNames {
        const val THEME_MODE = "theme_mode"
        const val DYNAMIC_COLOR = "dynamic_color"
        const val ACCENT_PALETTE = "accent_palette"
        const val FONT_SCALE = "font_scale"
        const val CARD_DENSITY = "card_density"
        const val CARD_CORNER_STYLE = "card_corner_style"

        const val SUBTLE_LIST_COLORS = "subtle_list_colors"
        const val SUBTLE_ITEM_COLORS = "subtle_item_colors"
        const val TINT_INTENSITY = "tint_intensity"
        const val SHOW_CARD_BORDERS = "show_card_borders"
        const val SHOW_PREVIEW_CHIPS = "show_preview_chips"
        const val SHOW_PROGRESS_BARS = "show_progress_bars"
        const val REFRESH_RATE_PREFERENCE = "refresh_rate_preference"

        const val DAY_FORMAT_STYLE = "day_format_style"
        const val LIST_NAME_PREFIX = "list_name_prefix"
        const val SHOW_CREATED_TIMESTAMP = "show_created_timestamp"
        const val HOME_LAYOUT_MODE = "home_layout_mode"
        const val LIST_SORT_ORDER = "list_sort_order"

        const val DEFAULT_UNIT = "default_unit"
        const val DEFAULT_QUANTITY = "default_quantity"
        const val TRAILING_NUMBER_AS_QTY = "trailing_number_as_qty"
        const val STRIP_BULLETS = "strip_bullets"
        const val AUTO_INFER_CATEGORY = "auto_infer_category"
        const val COPY_INCLUDE_QUANTITIES = "copy_include_quantities"
        const val COPY_ONLY_UNCHECKED = "copy_only_unchecked"

        const val SHOW_CATEGORY_TAGS = "show_category_tags"
        const val SHOW_CATEGORY_FILTER_BAR = "show_category_filter_bar"
        const val DEFAULT_GROUP_BY_CATEGORY = "default_group_by_category"
        const val ITEM_SORT_ORDER = "item_sort_order"
        const val SHOW_TICKED_SECTION = "show_ticked_section"
        const val COLLAPSE_TICKED_BY_DEFAULT = "collapse_ticked_by_default"
        const val STRIKETHROUGH_TICKED = "strikethrough_ticked"
        const val HAPTIC_FEEDBACK = "haptic_feedback"
        const val SWIPE_TO_DELETE_ENABLED = "swipe_to_delete_enabled"
        const val CONFIRM_BEFORE_CLEAR_TICKED = "confirm_before_clear_ticked"
        const val CUSTOM_CATEGORIES = "custom_categories_json"
        const val CATEGORY_ORDER = "category_order_json"
        const val CURRENCY_SYMBOL = "currency_symbol"

        const val ISOLATED = "isolated"

        val ALL_SETTING_NAMES = listOf(
            THEME_MODE, DYNAMIC_COLOR, ACCENT_PALETTE, FONT_SCALE, CARD_DENSITY, CARD_CORNER_STYLE,
            SUBTLE_LIST_COLORS, SUBTLE_ITEM_COLORS, TINT_INTENSITY, SHOW_CARD_BORDERS,
            SHOW_PREVIEW_CHIPS, SHOW_PROGRESS_BARS, REFRESH_RATE_PREFERENCE,
            DAY_FORMAT_STYLE, LIST_NAME_PREFIX, SHOW_CREATED_TIMESTAMP, HOME_LAYOUT_MODE,
            LIST_SORT_ORDER,
            DEFAULT_UNIT, DEFAULT_QUANTITY, TRAILING_NUMBER_AS_QTY, STRIP_BULLETS,
            AUTO_INFER_CATEGORY, COPY_INCLUDE_QUANTITIES, COPY_ONLY_UNCHECKED,
            SHOW_CATEGORY_TAGS, SHOW_CATEGORY_FILTER_BAR, DEFAULT_GROUP_BY_CATEGORY,
            ITEM_SORT_ORDER, SHOW_TICKED_SECTION, COLLAPSE_TICKED_BY_DEFAULT,
            STRIKETHROUGH_TICKED, HAPTIC_FEEDBACK, SWIPE_TO_DELETE_ENABLED,
            CONFIRM_BEFORE_CLEAR_TICKED, CUSTOM_CATEGORIES, CATEGORY_ORDER, CURRENCY_SYMBOL
        )
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        decodeAppSettings(prefs, activeWorkspaceIdFrom(prefs))
    }

    fun settingsForWorkspace(workspaceId: String): Flow<AppSettings> =
        context.settingsDataStore.data.map { prefs ->
            decodeAppSettings(prefs, sanitizeWorkspaceId(workspaceId))
        }

    private fun decodeAppSettings(prefs: Preferences, wsId: String): AppSettings = AppSettings(
        themeMode = parseEnum(readString(prefs, wsId, ProfileKeyNames.THEME_MODE), ThemeMode.SYSTEM),
        dynamicColor = readBool(prefs, wsId, ProfileKeyNames.DYNAMIC_COLOR) ?: true,
        accentPalette = parseEnum(readString(prefs, wsId, ProfileKeyNames.ACCENT_PALETTE), AccentPalette.EMERALD),
        fontScale = parseEnum(readString(prefs, wsId, ProfileKeyNames.FONT_SCALE), FontScaleOption.DEFAULT),
        cardDensity = parseEnum(readString(prefs, wsId, ProfileKeyNames.CARD_DENSITY), CardDensity.COMPACT),
        cardCornerStyle = parseEnum(readString(prefs, wsId, ProfileKeyNames.CARD_CORNER_STYLE), CardCornerStyle.ROUNDED),

        subtleListColors = readBool(prefs, wsId, ProfileKeyNames.SUBTLE_LIST_COLORS) ?: true,
        subtleItemColors = readBool(prefs, wsId, ProfileKeyNames.SUBTLE_ITEM_COLORS) ?: true,
        tintIntensity = parseEnum(readString(prefs, wsId, ProfileKeyNames.TINT_INTENSITY), TintIntensity.BALANCED),
        showCardBorders = readBool(prefs, wsId, ProfileKeyNames.SHOW_CARD_BORDERS) ?: true,
        showPreviewChips = readBool(prefs, wsId, ProfileKeyNames.SHOW_PREVIEW_CHIPS) ?: true,
        showProgressBars = readBool(prefs, wsId, ProfileKeyNames.SHOW_PROGRESS_BARS) ?: true,
        refreshRatePreference = parseEnum(
            readString(prefs, wsId, ProfileKeyNames.REFRESH_RATE_PREFERENCE),
            RefreshRatePreference.AUTO
        ),

        dayFormatStyle = parseEnum(readString(prefs, wsId, ProfileKeyNames.DAY_FORMAT_STYLE), DayFormatStyle.FULL_DAY),
        listNamePrefix = readString(prefs, wsId, ProfileKeyNames.LIST_NAME_PREFIX) ?: "",
        showCreatedTimestamp = readBool(prefs, wsId, ProfileKeyNames.SHOW_CREATED_TIMESTAMP) ?: true,
        homeLayoutMode = parseEnum(readString(prefs, wsId, ProfileKeyNames.HOME_LAYOUT_MODE), HomeLayoutMode.AUTO),
        listSortOrder = parseEnum(readString(prefs, wsId, ProfileKeyNames.LIST_SORT_ORDER), ListSortOrder.NEWEST_FIRST),

        defaultUnit = readString(prefs, wsId, ProfileKeyNames.DEFAULT_UNIT) ?: "pcs",
        defaultQuantity = readDouble(prefs, wsId, ProfileKeyNames.DEFAULT_QUANTITY) ?: 1.0,
        trailingNumberAsQuantity = readBool(prefs, wsId, ProfileKeyNames.TRAILING_NUMBER_AS_QTY) ?: true,
        stripBulletsAndNumbers = readBool(prefs, wsId, ProfileKeyNames.STRIP_BULLETS) ?: true,
        autoInferCategory = readBool(prefs, wsId, ProfileKeyNames.AUTO_INFER_CATEGORY) ?: true,
        copyIncludeQuantities = readBool(prefs, wsId, ProfileKeyNames.COPY_INCLUDE_QUANTITIES) ?: true,
        copyOnlyUnchecked = readBool(prefs, wsId, ProfileKeyNames.COPY_ONLY_UNCHECKED) ?: true,

        showCategoryTags = readBool(prefs, wsId, ProfileKeyNames.SHOW_CATEGORY_TAGS) ?: true,
        showCategoryFilterBar = readBool(prefs, wsId, ProfileKeyNames.SHOW_CATEGORY_FILTER_BAR) ?: true,
        defaultGroupByCategory = readBool(prefs, wsId, ProfileKeyNames.DEFAULT_GROUP_BY_CATEGORY) ?: false,
        itemSortOrder = parseEnum(readString(prefs, wsId, ProfileKeyNames.ITEM_SORT_ORDER), ItemSortOrder.ORIGINAL),
        showTickedSection = readBool(prefs, wsId, ProfileKeyNames.SHOW_TICKED_SECTION) ?: true,
        collapseTickedByDefault = readBool(prefs, wsId, ProfileKeyNames.COLLAPSE_TICKED_BY_DEFAULT) ?: false,
        strikeThroughTicked = readBool(prefs, wsId, ProfileKeyNames.STRIKETHROUGH_TICKED) ?: true,
        hapticFeedback = readBool(prefs, wsId, ProfileKeyNames.HAPTIC_FEEDBACK) ?: true,
        swipeToDeleteEnabled = readBool(prefs, wsId, ProfileKeyNames.SWIPE_TO_DELETE_ENABLED) ?: true,
        confirmBeforeClearTicked = readBool(prefs, wsId, ProfileKeyNames.CONFIRM_BEFORE_CLEAR_TICKED) ?: false,
        customCategories = decodeCustomCategories(readString(prefs, wsId, ProfileKeyNames.CUSTOM_CATEGORIES)),
        categoryOrder = decodeStringList(readString(prefs, wsId, ProfileKeyNames.CATEGORY_ORDER)),
        currencySymbol = readString(prefs, wsId, ProfileKeyNames.CURRENCY_SYMBOL) ?: "$",

        autoBackupEnabled = prefs[GlobalKeys.AUTO_BACKUP_ENABLED] ?: true,
        autoBackupFolderUri = prefs[GlobalKeys.AUTO_BACKUP_FOLDER_URI] ?: "",
        autoBackupFolderLabel = prefs[GlobalKeys.AUTO_BACKUP_FOLDER_LABEL] ?: "",
        useLocalAccount = prefs[GlobalKeys.USE_LOCAL_ACCOUNT] ?: false,
        activeWorkspaceId = prefs[GlobalKeys.ACTIVE_WORKSPACE_ID] ?: "",

        githubRepo = prefs[GlobalKeys.GITHUB_REPO] ?: ""
    )

    suspend fun setThemeMode(value: ThemeMode) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.THEME_MODE)] = value.name
    }
    suspend fun setDynamicColor(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.DYNAMIC_COLOR)] = value
    }
    suspend fun setAccentPalette(value: AccentPalette) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.ACCENT_PALETTE)] = value.name
    }
    suspend fun setFontScale(value: FontScaleOption) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.FONT_SCALE)] = value.name
    }
    suspend fun setCardDensity(value: CardDensity) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.CARD_DENSITY)] = value.name
    }
    suspend fun setCardCornerStyle(value: CardCornerStyle) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.CARD_CORNER_STYLE)] = value.name
    }

    suspend fun setSubtleListColors(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SUBTLE_LIST_COLORS)] = value
    }
    suspend fun setSubtleItemColors(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SUBTLE_ITEM_COLORS)] = value
    }
    suspend fun setTintIntensity(value: TintIntensity) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.TINT_INTENSITY)] = value.name
    }
    suspend fun setShowCardBorders(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_CARD_BORDERS)] = value
    }
    suspend fun setShowPreviewChips(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_PREVIEW_CHIPS)] = value
    }
    suspend fun setShowProgressBars(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_PROGRESS_BARS)] = value
    }
    suspend fun setRefreshRatePreference(value: RefreshRatePreference) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.REFRESH_RATE_PREFERENCE)] = value.name
    }

    suspend fun setDayFormatStyle(value: DayFormatStyle) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.DAY_FORMAT_STYLE)] = value.name
    }
    suspend fun setListNamePrefix(value: String) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.LIST_NAME_PREFIX)] = value.take(24)
    }
    suspend fun setShowCreatedTimestamp(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_CREATED_TIMESTAMP)] = value
    }
    suspend fun setHomeLayoutMode(value: HomeLayoutMode) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.HOME_LAYOUT_MODE)] = value.name
    }
    suspend fun setListSortOrder(value: ListSortOrder) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.LIST_SORT_ORDER)] = value.name
    }

    suspend fun setDefaultUnit(value: String) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.DEFAULT_UNIT)] = value
    }
    suspend fun setDefaultQuantity(value: Double) = updateProfile { p, ws ->
        p[pDoubleKey(ws, ProfileKeyNames.DEFAULT_QUANTITY)] = value.coerceAtLeast(0.1)
    }
    suspend fun setTrailingNumberAsQuantity(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.TRAILING_NUMBER_AS_QTY)] = value
    }
    suspend fun setStripBulletsAndNumbers(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.STRIP_BULLETS)] = value
    }
    suspend fun setAutoInferCategory(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.AUTO_INFER_CATEGORY)] = value
    }
    suspend fun setCopyIncludeQuantities(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.COPY_INCLUDE_QUANTITIES)] = value
    }
    suspend fun setCopyOnlyUnchecked(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.COPY_ONLY_UNCHECKED)] = value
    }

    suspend fun setShowCategoryTags(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_CATEGORY_TAGS)] = value
    }
    suspend fun setShowCategoryFilterBar(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_CATEGORY_FILTER_BAR)] = value
    }
    suspend fun setDefaultGroupByCategory(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.DEFAULT_GROUP_BY_CATEGORY)] = value
    }
    suspend fun setItemSortOrder(value: ItemSortOrder) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.ITEM_SORT_ORDER)] = value.name
    }
    suspend fun setShowTickedSection(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SHOW_TICKED_SECTION)] = value
    }
    suspend fun setCollapseTickedByDefault(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.COLLAPSE_TICKED_BY_DEFAULT)] = value
    }
    suspend fun setStrikeThroughTicked(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.STRIKETHROUGH_TICKED)] = value
    }
    suspend fun setHapticFeedback(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.HAPTIC_FEEDBACK)] = value
    }
    suspend fun setSwipeToDeleteEnabled(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.SWIPE_TO_DELETE_ENABLED)] = value
    }
    suspend fun setConfirmBeforeClearTicked(value: Boolean) = updateProfile { p, ws ->
        p[pBoolKey(ws, ProfileKeyNames.CONFIRM_BEFORE_CLEAR_TICKED)] = value
    }
    suspend fun setCurrencySymbol(value: String) = updateProfile { p, ws ->
        p[pStringKey(ws, ProfileKeyNames.CURRENCY_SYMBOL)] = value.trim().ifEmpty { "$" }.take(5)
    }

    suspend fun addCustomCategory(label: String, colorIndex: Int): CustomCategory? {
        val cleanLabel = label.trim().take(28)
        if (cleanLabel.isEmpty()) return null
        val slug = cleanLabel
            .uppercase()
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .take(18)
            .ifEmpty { "ITEM" }
        var created: CustomCategory? = null
        updateProfile { prefs, ws ->
            val current = decodeCustomCategories(readString(prefs, ws, ProfileKeyNames.CUSTOM_CATEGORIES)).toMutableList()
            val existingSameName = current.firstOrNull { it.label.equals(cleanLabel, ignoreCase = true) }
            if (existingSameName != null) {
                created = existingSameName
                return@updateProfile
            }
            var candidate = "CUSTOM_$slug"
            var suffix = 2
            while (current.any { it.code.equals(candidate, ignoreCase = true) }) {
                candidate = "CUSTOM_${slug}_$suffix"
                suffix++
            }
            val item = CustomCategory(
                code = candidate,
                label = cleanLabel,
                colorIndex = colorIndex
            )
            current.add(item)
            prefs[pStringKey(ws, ProfileKeyNames.CUSTOM_CATEGORIES)] = encodeCustomCategories(current)
            created = item
        }
        return created
    }

    suspend fun updateCustomCategory(code: String, newLabel: String, newColorIndex: Int) {
        val cleanLabel = newLabel.trim().take(28)
        if (cleanLabel.isEmpty()) return
        updateProfile { prefs, ws ->
            val updated = decodeCustomCategories(readString(prefs, ws, ProfileKeyNames.CUSTOM_CATEGORIES)).map { cat ->
                if (cat.code.equals(code, ignoreCase = true)) {
                    cat.copy(label = cleanLabel, colorIndex = newColorIndex)
                } else {
                    cat
                }
            }
            prefs[pStringKey(ws, ProfileKeyNames.CUSTOM_CATEGORIES)] = encodeCustomCategories(updated)
        }
    }

    suspend fun deleteCustomCategory(code: String) {
        updateProfile { prefs, ws ->
            val remaining = decodeCustomCategories(readString(prefs, ws, ProfileKeyNames.CUSTOM_CATEGORIES))
                .filterNot { it.code.equals(code, ignoreCase = true) }
            prefs[pStringKey(ws, ProfileKeyNames.CUSTOM_CATEGORIES)] = encodeCustomCategories(remaining)
            val currentOrder = decodeStringList(readString(prefs, ws, ProfileKeyNames.CATEGORY_ORDER))
            if (currentOrder.isNotEmpty()) {
                val filteredOrder = currentOrder.filterNot { it.equals(code, ignoreCase = true) }
                prefs[pStringKey(ws, ProfileKeyNames.CATEGORY_ORDER)] = encodeStringList(filteredOrder)
            }
        }
    }

    suspend fun setCategoryOrder(order: List<String>) {
        val cleaned = order.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.uppercase() }
        updateProfile { prefs, ws ->
            if (cleaned.isEmpty()) {
                prefs[pStringKey(ws, ProfileKeyNames.CATEGORY_ORDER)] = ""
            } else {
                prefs[pStringKey(ws, ProfileKeyNames.CATEGORY_ORDER)] = encodeStringList(cleaned)
            }
        }
    }

    suspend fun resetCategoryOrder() {
        updateProfile { prefs, ws ->
            prefs[pStringKey(ws, ProfileKeyNames.CATEGORY_ORDER)] = ""
        }
    }

    suspend fun mergeCustomCategories(imported: List<CustomCategory>) {
        if (imported.isEmpty()) return
        updateProfile { prefs, ws ->
            val current = decodeCustomCategories(readString(prefs, ws, ProfileKeyNames.CUSTOM_CATEGORIES)).toMutableList()
            for (item in imported) {
                if (current.none { it.code.equals(item.code, ignoreCase = true) }) {
                    current.add(item)
                }
            }
            prefs[pStringKey(ws, ProfileKeyNames.CUSTOM_CATEGORIES)] = encodeCustomCategories(current)
        }
    }

    // Global (device / session) settings
    suspend fun setAutoBackupEnabled(value: Boolean) = updateGlobal { it[GlobalKeys.AUTO_BACKUP_ENABLED] = value }
    suspend fun setAutoBackupFolder(uri: String, label: String) = updateGlobal {
        it[GlobalKeys.AUTO_BACKUP_FOLDER_URI] = uri
        it[GlobalKeys.AUTO_BACKUP_FOLDER_LABEL] = label
    }
    suspend fun setUseLocalAccount(value: Boolean) = updateGlobal { it[GlobalKeys.USE_LOCAL_ACCOUNT] = value }
    suspend fun setActiveWorkspaceId(value: String) = updateGlobal {
        val clean = value.trim().take(64)
        if (clean.isEmpty()) {
            it.remove(GlobalKeys.ACTIVE_WORKSPACE_ID)
        } else {
            it[GlobalKeys.ACTIVE_WORKSPACE_ID] = clean
        }
    }
    suspend fun setGithubRepo(value: String) = updateGlobal {
        it[GlobalKeys.GITHUB_REPO] = value.trim()
    }

    /**
     * Marks a newly created profile as isolated so it starts with clean default settings
     * instead of inheriting any legacy pre-profile global preferences.
     */
    suspend fun initializeFreshProfile(workspaceId: String) {
        val ws = sanitizeWorkspaceId(workspaceId)
        updateGlobal { prefs ->
            removeProfileKeys(prefs, ws)
            prefs[pBoolKey(ws, ProfileKeyNames.ISOLATED)] = true
        }
    }

    /**
     * Removes all stored settings and customizations belonging to a deleted profile.
     */
    suspend fun deleteProfileSettings(workspaceId: String) {
        val ws = sanitizeWorkspaceId(workspaceId)
        updateGlobal { prefs ->
            removeProfileKeys(prefs, ws)
        }
    }

    /**
     * Resets ONLY the currently active profile's settings and customizations to defaults.
     * Other profiles and global backup/account settings remain untouched.
     */
    suspend fun resetActiveProfileSettings() {
        updateGlobal { prefs ->
            val ws = activeWorkspaceIdFrom(prefs)
            removeProfileKeys(prefs, ws)
            prefs[pBoolKey(ws, ProfileKeyNames.ISOLATED)] = true
        }
    }

    /**
     * Copies all profile-scoped settings and customizations from [fromWorkspaceId]
     * into [toWorkspaceId], leaving the source profile and global settings untouched.
     */
    suspend fun copyProfileSettings(fromWorkspaceId: String, toWorkspaceId: String) {
        val fromWs = sanitizeWorkspaceId(fromWorkspaceId)
        val toWs = sanitizeWorkspaceId(toWorkspaceId)
        if (fromWs == toWs) return
        updateGlobal { prefs ->
            val s = decodeAppSettings(prefs, fromWs)
            removeProfileKeys(prefs, toWs)
            prefs[pBoolKey(toWs, ProfileKeyNames.ISOLATED)] = true

            prefs[pStringKey(toWs, ProfileKeyNames.THEME_MODE)] = s.themeMode.name
            prefs[pBoolKey(toWs, ProfileKeyNames.DYNAMIC_COLOR)] = s.dynamicColor
            prefs[pStringKey(toWs, ProfileKeyNames.ACCENT_PALETTE)] = s.accentPalette.name
            prefs[pStringKey(toWs, ProfileKeyNames.FONT_SCALE)] = s.fontScale.name
            prefs[pStringKey(toWs, ProfileKeyNames.CARD_DENSITY)] = s.cardDensity.name
            prefs[pStringKey(toWs, ProfileKeyNames.CARD_CORNER_STYLE)] = s.cardCornerStyle.name

            prefs[pBoolKey(toWs, ProfileKeyNames.SUBTLE_LIST_COLORS)] = s.subtleListColors
            prefs[pBoolKey(toWs, ProfileKeyNames.SUBTLE_ITEM_COLORS)] = s.subtleItemColors
            prefs[pStringKey(toWs, ProfileKeyNames.TINT_INTENSITY)] = s.tintIntensity.name
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_CARD_BORDERS)] = s.showCardBorders
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_PREVIEW_CHIPS)] = s.showPreviewChips
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_PROGRESS_BARS)] = s.showProgressBars
            prefs[pStringKey(toWs, ProfileKeyNames.REFRESH_RATE_PREFERENCE)] = s.refreshRatePreference.name

            prefs[pStringKey(toWs, ProfileKeyNames.DAY_FORMAT_STYLE)] = s.dayFormatStyle.name
            prefs[pStringKey(toWs, ProfileKeyNames.LIST_NAME_PREFIX)] = s.listNamePrefix
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_CREATED_TIMESTAMP)] = s.showCreatedTimestamp
            prefs[pStringKey(toWs, ProfileKeyNames.HOME_LAYOUT_MODE)] = s.homeLayoutMode.name
            prefs[pStringKey(toWs, ProfileKeyNames.LIST_SORT_ORDER)] = s.listSortOrder.name

            prefs[pStringKey(toWs, ProfileKeyNames.DEFAULT_UNIT)] = s.defaultUnit
            prefs[pDoubleKey(toWs, ProfileKeyNames.DEFAULT_QUANTITY)] = s.defaultQuantity
            prefs[pBoolKey(toWs, ProfileKeyNames.TRAILING_NUMBER_AS_QTY)] = s.trailingNumberAsQuantity
            prefs[pBoolKey(toWs, ProfileKeyNames.STRIP_BULLETS)] = s.stripBulletsAndNumbers
            prefs[pBoolKey(toWs, ProfileKeyNames.AUTO_INFER_CATEGORY)] = s.autoInferCategory
            prefs[pBoolKey(toWs, ProfileKeyNames.COPY_INCLUDE_QUANTITIES)] = s.copyIncludeQuantities
            prefs[pBoolKey(toWs, ProfileKeyNames.COPY_ONLY_UNCHECKED)] = s.copyOnlyUnchecked

            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_CATEGORY_TAGS)] = s.showCategoryTags
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_CATEGORY_FILTER_BAR)] = s.showCategoryFilterBar
            prefs[pBoolKey(toWs, ProfileKeyNames.DEFAULT_GROUP_BY_CATEGORY)] = s.defaultGroupByCategory
            prefs[pStringKey(toWs, ProfileKeyNames.ITEM_SORT_ORDER)] = s.itemSortOrder.name
            prefs[pBoolKey(toWs, ProfileKeyNames.SHOW_TICKED_SECTION)] = s.showTickedSection
            prefs[pBoolKey(toWs, ProfileKeyNames.COLLAPSE_TICKED_BY_DEFAULT)] = s.collapseTickedByDefault
            prefs[pBoolKey(toWs, ProfileKeyNames.STRIKETHROUGH_TICKED)] = s.strikeThroughTicked
            prefs[pBoolKey(toWs, ProfileKeyNames.HAPTIC_FEEDBACK)] = s.hapticFeedback
            prefs[pBoolKey(toWs, ProfileKeyNames.SWIPE_TO_DELETE_ENABLED)] = s.swipeToDeleteEnabled
            prefs[pBoolKey(toWs, ProfileKeyNames.CONFIRM_BEFORE_CLEAR_TICKED)] = s.confirmBeforeClearTicked
            prefs[pStringKey(toWs, ProfileKeyNames.CUSTOM_CATEGORIES)] = encodeCustomCategories(s.customCategories)
            prefs[pStringKey(toWs, ProfileKeyNames.CATEGORY_ORDER)] = encodeStringList(s.categoryOrder)
            prefs[pStringKey(toWs, ProfileKeyNames.CURRENCY_SYMBOL)] = s.currencySymbol
        }
    }

    /**
     * Clears all stored settings across all profiles (while preserving the active workspace ID).
     */
    suspend fun resetAllSettings() {
        context.settingsDataStore.edit { prefs ->
            val preservedWorkspace = prefs[GlobalKeys.ACTIVE_WORKSPACE_ID]
            prefs.clear()
            if (!preservedWorkspace.isNullOrBlank()) {
                prefs[GlobalKeys.ACTIVE_WORKSPACE_ID] = preservedWorkspace
            }
        }
    }

    suspend fun exportAllProfileSettingsJson(workspaceIds: List<String>): Map<String, String> {
        val prefs = context.settingsDataStore.data.first()
        val result = linkedMapOf<String, String>()
        for (rawId in workspaceIds) {
            val ws = sanitizeWorkspaceId(rawId)
            val s = decodeAppSettings(prefs, ws)
            val obj = JSONObject().apply {
                put(ProfileKeyNames.THEME_MODE, s.themeMode.name)
                put(ProfileKeyNames.DYNAMIC_COLOR, s.dynamicColor)
                put(ProfileKeyNames.ACCENT_PALETTE, s.accentPalette.name)
                put(ProfileKeyNames.FONT_SCALE, s.fontScale.name)
                put(ProfileKeyNames.CARD_DENSITY, s.cardDensity.name)
                put(ProfileKeyNames.CARD_CORNER_STYLE, s.cardCornerStyle.name)

                put(ProfileKeyNames.SUBTLE_LIST_COLORS, s.subtleListColors)
                put(ProfileKeyNames.SUBTLE_ITEM_COLORS, s.subtleItemColors)
                put(ProfileKeyNames.TINT_INTENSITY, s.tintIntensity.name)
                put(ProfileKeyNames.SHOW_CARD_BORDERS, s.showCardBorders)
                put(ProfileKeyNames.SHOW_PREVIEW_CHIPS, s.showPreviewChips)
                put(ProfileKeyNames.SHOW_PROGRESS_BARS, s.showProgressBars)
                put(ProfileKeyNames.REFRESH_RATE_PREFERENCE, s.refreshRatePreference.name)

                put(ProfileKeyNames.DAY_FORMAT_STYLE, s.dayFormatStyle.name)
                put(ProfileKeyNames.LIST_NAME_PREFIX, s.listNamePrefix)
                put(ProfileKeyNames.SHOW_CREATED_TIMESTAMP, s.showCreatedTimestamp)
                put(ProfileKeyNames.HOME_LAYOUT_MODE, s.homeLayoutMode.name)
                put(ProfileKeyNames.LIST_SORT_ORDER, s.listSortOrder.name)

                put(ProfileKeyNames.DEFAULT_UNIT, s.defaultUnit)
                put(ProfileKeyNames.DEFAULT_QUANTITY, s.defaultQuantity)
                put(ProfileKeyNames.TRAILING_NUMBER_AS_QTY, s.trailingNumberAsQuantity)
                put(ProfileKeyNames.STRIP_BULLETS, s.stripBulletsAndNumbers)
                put(ProfileKeyNames.AUTO_INFER_CATEGORY, s.autoInferCategory)
                put(ProfileKeyNames.COPY_INCLUDE_QUANTITIES, s.copyIncludeQuantities)
                put(ProfileKeyNames.COPY_ONLY_UNCHECKED, s.copyOnlyUnchecked)

                put(ProfileKeyNames.SHOW_CATEGORY_TAGS, s.showCategoryTags)
                put(ProfileKeyNames.SHOW_CATEGORY_FILTER_BAR, s.showCategoryFilterBar)
                put(ProfileKeyNames.DEFAULT_GROUP_BY_CATEGORY, s.defaultGroupByCategory)
                put(ProfileKeyNames.ITEM_SORT_ORDER, s.itemSortOrder.name)
                put(ProfileKeyNames.SHOW_TICKED_SECTION, s.showTickedSection)
                put(ProfileKeyNames.COLLAPSE_TICKED_BY_DEFAULT, s.collapseTickedByDefault)
                put(ProfileKeyNames.STRIKETHROUGH_TICKED, s.strikeThroughTicked)
                put(ProfileKeyNames.HAPTIC_FEEDBACK, s.hapticFeedback)
                put(ProfileKeyNames.SWIPE_TO_DELETE_ENABLED, s.swipeToDeleteEnabled)
                put(ProfileKeyNames.CONFIRM_BEFORE_CLEAR_TICKED, s.confirmBeforeClearTicked)
                put(ProfileKeyNames.CUSTOM_CATEGORIES, encodeCustomCategories(s.customCategories))
                put(ProfileKeyNames.CATEGORY_ORDER, encodeStringList(s.categoryOrder))
                put(ProfileKeyNames.CURRENCY_SYMBOL, s.currencySymbol)
            }
            result[ws] = obj.toString()
        }
        return result
    }

    suspend fun importAllProfileSettingsJson(snapshots: Map<String, String>) {
        if (snapshots.isEmpty()) return
        updateGlobal { prefs ->
            for ((rawId, jsonText) in snapshots) {
                val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: continue
                val ws = sanitizeWorkspaceId(rawId)
                prefs[pBoolKey(ws, ProfileKeyNames.ISOLATED)] = true

                fun putStr(name: String) {
                    if (obj.has(name) && !obj.isNull(name)) {
                        prefs[pStringKey(ws, name)] = obj.optString(name)
                    }
                }
                fun putBool(name: String) {
                    if (obj.has(name) && !obj.isNull(name)) {
                        prefs[pBoolKey(ws, name)] = obj.optBoolean(name)
                    }
                }
                fun putDbl(name: String) {
                    if (obj.has(name) && !obj.isNull(name)) {
                        val v = obj.optDouble(name)
                        if (v.isFinite() && v > 0.0) {
                            prefs[pDoubleKey(ws, name)] = v
                        }
                    }
                }

                putStr(ProfileKeyNames.THEME_MODE)
                putBool(ProfileKeyNames.DYNAMIC_COLOR)
                putStr(ProfileKeyNames.ACCENT_PALETTE)
                putStr(ProfileKeyNames.FONT_SCALE)
                putStr(ProfileKeyNames.CARD_DENSITY)
                putStr(ProfileKeyNames.CARD_CORNER_STYLE)

                putBool(ProfileKeyNames.SUBTLE_LIST_COLORS)
                putBool(ProfileKeyNames.SUBTLE_ITEM_COLORS)
                putStr(ProfileKeyNames.TINT_INTENSITY)
                putBool(ProfileKeyNames.SHOW_CARD_BORDERS)
                putBool(ProfileKeyNames.SHOW_PREVIEW_CHIPS)
                putBool(ProfileKeyNames.SHOW_PROGRESS_BARS)
                putStr(ProfileKeyNames.REFRESH_RATE_PREFERENCE)

                putStr(ProfileKeyNames.DAY_FORMAT_STYLE)
                putStr(ProfileKeyNames.LIST_NAME_PREFIX)
                putBool(ProfileKeyNames.SHOW_CREATED_TIMESTAMP)
                putStr(ProfileKeyNames.HOME_LAYOUT_MODE)
                putStr(ProfileKeyNames.LIST_SORT_ORDER)

                putStr(ProfileKeyNames.DEFAULT_UNIT)
                putDbl(ProfileKeyNames.DEFAULT_QUANTITY)
                putBool(ProfileKeyNames.TRAILING_NUMBER_AS_QTY)
                putBool(ProfileKeyNames.STRIP_BULLETS)
                putBool(ProfileKeyNames.AUTO_INFER_CATEGORY)
                putBool(ProfileKeyNames.COPY_INCLUDE_QUANTITIES)
                putBool(ProfileKeyNames.COPY_ONLY_UNCHECKED)

                putBool(ProfileKeyNames.SHOW_CATEGORY_TAGS)
                putBool(ProfileKeyNames.SHOW_CATEGORY_FILTER_BAR)
                putBool(ProfileKeyNames.DEFAULT_GROUP_BY_CATEGORY)
                putStr(ProfileKeyNames.ITEM_SORT_ORDER)
                putBool(ProfileKeyNames.SHOW_TICKED_SECTION)
                putBool(ProfileKeyNames.COLLAPSE_TICKED_BY_DEFAULT)
                putBool(ProfileKeyNames.STRIKETHROUGH_TICKED)
                putBool(ProfileKeyNames.HAPTIC_FEEDBACK)
                putBool(ProfileKeyNames.SWIPE_TO_DELETE_ENABLED)
                putBool(ProfileKeyNames.CONFIRM_BEFORE_CLEAR_TICKED)
                putStr(ProfileKeyNames.CUSTOM_CATEGORIES)
                putStr(ProfileKeyNames.CATEGORY_ORDER)
                putStr(ProfileKeyNames.CURRENCY_SYMBOL)
            }
        }
    }

    private suspend inline fun updateGlobal(
        crossinline block: (MutablePreferences) -> Unit
    ) {
        context.settingsDataStore.edit { prefs ->
            block(prefs)
        }
    }

    private suspend inline fun updateProfile(
        crossinline block: (MutablePreferences, String) -> Unit
    ) {
        context.settingsDataStore.edit { prefs ->
            block(prefs, activeWorkspaceIdFrom(prefs))
        }
    }

    private fun removeProfileKeys(prefs: MutablePreferences, wsId: String) {
        val prefix = "ws_${wsId}_"
        val keysToRemove = prefs.asMap().keys.filter { it.name.startsWith(prefix) }
        for (key in keysToRemove) {
            prefs.remove(key)
        }
        // Explicitly remove known keys as well
        prefs.remove(pBoolKey(wsId, ProfileKeyNames.ISOLATED))
    }

    private fun activeWorkspaceIdFrom(prefs: Preferences): String {
        return sanitizeWorkspaceId(prefs[GlobalKeys.ACTIVE_WORKSPACE_ID])
    }

    private fun sanitizeWorkspaceId(raw: String?): String {
        return raw?.trim()?.take(64)?.takeIf { it.isNotEmpty() } ?: WORKSPACE_HOME_ID
    }

    private fun pStringKey(wsId: String, name: String) = stringPreferencesKey("ws_${wsId}_$name")
    private fun pBoolKey(wsId: String, name: String) = booleanPreferencesKey("ws_${wsId}_$name")
    private fun pDoubleKey(wsId: String, name: String) = doublePreferencesKey("ws_${wsId}_$name")

    private fun readString(prefs: Preferences, wsId: String, name: String): String? {
        val scoped = pStringKey(wsId, name)
        if (prefs.contains(scoped)) return prefs[scoped]
        if (prefs[pBoolKey(wsId, ProfileKeyNames.ISOLATED)] == true) return null
        return prefs[stringPreferencesKey(name)]
    }

    private fun readBool(prefs: Preferences, wsId: String, name: String): Boolean? {
        val scoped = pBoolKey(wsId, name)
        if (prefs.contains(scoped)) return prefs[scoped]
        if (prefs[pBoolKey(wsId, ProfileKeyNames.ISOLATED)] == true) return null
        return prefs[booleanPreferencesKey(name)]
    }

    private fun readDouble(prefs: Preferences, wsId: String, name: String): Double? {
        val scoped = pDoubleKey(wsId, name)
        if (prefs.contains(scoped)) return prefs[scoped]
        if (prefs[pBoolKey(wsId, ProfileKeyNames.ISOLATED)] == true) return null
        return prefs[doublePreferencesKey(name)]
    }

    private fun decodeCustomCategories(rawJson: String?): List<CustomCategory> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val code = obj.optString("code", "").trim()
                    val label = obj.optString("label", "").trim()
                    if (code.isNotEmpty() && label.isNotEmpty()) {
                        add(
                            CustomCategory(
                                code = code,
                                label = label,
                                colorIndex = obj.optInt("colorIndex", 0)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeCustomCategories(categories: List<CustomCategory>): String {
        val array = JSONArray()
        for (cat in categories) {
            array.put(
                JSONObject().apply {
                    put("code", cat.code)
                    put("label", cat.label)
                    put("colorIndex", cat.colorIndex)
                }
            )
        }
        return array.toString()
    }

    private fun decodeStringList(rawJson: String?): List<String> {
        if (rawJson.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i, "").trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(values: List<String>): String {
        val array = JSONArray()
        for (value in values) {
            array.put(value)
        }
        return array.toString()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }
}
