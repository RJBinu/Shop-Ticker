package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.CustomCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "daycart_app_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val CARD_DENSITY = stringPreferencesKey("card_density")
        val CARD_CORNER_STYLE = stringPreferencesKey("card_corner_style")

        val SUBTLE_LIST_COLORS = booleanPreferencesKey("subtle_list_colors")
        val SUBTLE_ITEM_COLORS = booleanPreferencesKey("subtle_item_colors")
        val TINT_INTENSITY = stringPreferencesKey("tint_intensity")
        val SHOW_CARD_BORDERS = booleanPreferencesKey("show_card_borders")
        val SHOW_PREVIEW_CHIPS = booleanPreferencesKey("show_preview_chips")
        val SHOW_PROGRESS_BARS = booleanPreferencesKey("show_progress_bars")
        val REFRESH_RATE_PREFERENCE = stringPreferencesKey("refresh_rate_preference")

        val DAY_FORMAT_STYLE = stringPreferencesKey("day_format_style")
        val LIST_NAME_PREFIX = stringPreferencesKey("list_name_prefix")
        val SHOW_CREATED_TIMESTAMP = booleanPreferencesKey("show_created_timestamp")
        val HOME_LAYOUT_MODE = stringPreferencesKey("home_layout_mode")
        val LIST_SORT_ORDER = stringPreferencesKey("list_sort_order")

        val DEFAULT_UNIT = stringPreferencesKey("default_unit")
        val DEFAULT_QUANTITY = doublePreferencesKey("default_quantity")
        val TRAILING_NUMBER_AS_QTY = booleanPreferencesKey("trailing_number_as_qty")
        val STRIP_BULLETS = booleanPreferencesKey("strip_bullets")
        val AUTO_INFER_CATEGORY = booleanPreferencesKey("auto_infer_category")
        val COPY_INCLUDE_QUANTITIES = booleanPreferencesKey("copy_include_quantities")
        val COPY_ONLY_UNCHECKED = booleanPreferencesKey("copy_only_unchecked")

        val SHOW_CATEGORY_TAGS = booleanPreferencesKey("show_category_tags")
        val SHOW_CATEGORY_FILTER_BAR = booleanPreferencesKey("show_category_filter_bar")
        val DEFAULT_GROUP_BY_CATEGORY = booleanPreferencesKey("default_group_by_category")
        val ITEM_SORT_ORDER = stringPreferencesKey("item_sort_order")
        val SHOW_TICKED_SECTION = booleanPreferencesKey("show_ticked_section")
        val COLLAPSE_TICKED_BY_DEFAULT = booleanPreferencesKey("collapse_ticked_by_default")
        val STRIKETHROUGH_TICKED = booleanPreferencesKey("strikethrough_ticked")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SWIPE_TO_DELETE_ENABLED = booleanPreferencesKey("swipe_to_delete_enabled")
        val CONFIRM_BEFORE_CLEAR_TICKED = booleanPreferencesKey("confirm_before_clear_ticked")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories_json")
        val CATEGORY_ORDER = stringPreferencesKey("category_order_json")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")

        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_FOLDER_URI = stringPreferencesKey("auto_backup_folder_uri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("auto_backup_folder_label")
        val USE_LOCAL_ACCOUNT = booleanPreferencesKey("use_local_account")
        val ACTIVE_WORKSPACE_ID = stringPreferencesKey("active_workspace_id")

        val GITHUB_REPO = stringPreferencesKey("github_repo")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.SYSTEM),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            accentPalette = parseEnum(prefs[Keys.ACCENT_PALETTE], AccentPalette.EMERALD),
            fontScale = parseEnum(prefs[Keys.FONT_SCALE], FontScaleOption.DEFAULT),
            cardDensity = parseEnum(prefs[Keys.CARD_DENSITY], CardDensity.COMPACT),
            cardCornerStyle = parseEnum(prefs[Keys.CARD_CORNER_STYLE], CardCornerStyle.ROUNDED),

            subtleListColors = prefs[Keys.SUBTLE_LIST_COLORS] ?: true,
            subtleItemColors = prefs[Keys.SUBTLE_ITEM_COLORS] ?: true,
            tintIntensity = parseEnum(prefs[Keys.TINT_INTENSITY], TintIntensity.BALANCED),
            showCardBorders = prefs[Keys.SHOW_CARD_BORDERS] ?: true,
            showPreviewChips = prefs[Keys.SHOW_PREVIEW_CHIPS] ?: true,
            showProgressBars = prefs[Keys.SHOW_PROGRESS_BARS] ?: true,
            refreshRatePreference = parseEnum(
                prefs[Keys.REFRESH_RATE_PREFERENCE],
                RefreshRatePreference.AUTO
            ),

            dayFormatStyle = parseEnum(prefs[Keys.DAY_FORMAT_STYLE], DayFormatStyle.FULL_DAY),
            listNamePrefix = prefs[Keys.LIST_NAME_PREFIX] ?: "",
            showCreatedTimestamp = prefs[Keys.SHOW_CREATED_TIMESTAMP] ?: true,
            homeLayoutMode = parseEnum(prefs[Keys.HOME_LAYOUT_MODE], HomeLayoutMode.AUTO),
            listSortOrder = parseEnum(prefs[Keys.LIST_SORT_ORDER], ListSortOrder.NEWEST_FIRST),

            defaultUnit = prefs[Keys.DEFAULT_UNIT] ?: "pcs",
            defaultQuantity = prefs[Keys.DEFAULT_QUANTITY] ?: 1.0,
            trailingNumberAsQuantity = prefs[Keys.TRAILING_NUMBER_AS_QTY] ?: true,
            stripBulletsAndNumbers = prefs[Keys.STRIP_BULLETS] ?: true,
            autoInferCategory = prefs[Keys.AUTO_INFER_CATEGORY] ?: true,
            copyIncludeQuantities = prefs[Keys.COPY_INCLUDE_QUANTITIES] ?: true,
            copyOnlyUnchecked = prefs[Keys.COPY_ONLY_UNCHECKED] ?: true,

            showCategoryTags = prefs[Keys.SHOW_CATEGORY_TAGS] ?: true,
            showCategoryFilterBar = prefs[Keys.SHOW_CATEGORY_FILTER_BAR] ?: true,
            defaultGroupByCategory = prefs[Keys.DEFAULT_GROUP_BY_CATEGORY] ?: false,
            itemSortOrder = parseEnum(prefs[Keys.ITEM_SORT_ORDER], ItemSortOrder.ORIGINAL),
            showTickedSection = prefs[Keys.SHOW_TICKED_SECTION] ?: true,
            collapseTickedByDefault = prefs[Keys.COLLAPSE_TICKED_BY_DEFAULT] ?: false,
            strikeThroughTicked = prefs[Keys.STRIKETHROUGH_TICKED] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            swipeToDeleteEnabled = prefs[Keys.SWIPE_TO_DELETE_ENABLED] ?: true,
            confirmBeforeClearTicked = prefs[Keys.CONFIRM_BEFORE_CLEAR_TICKED] ?: false,
            customCategories = decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES]),
            categoryOrder = decodeStringList(prefs[Keys.CATEGORY_ORDER]),
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "$",

            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            autoBackupFolderUri = prefs[Keys.AUTO_BACKUP_FOLDER_URI] ?: "",
            autoBackupFolderLabel = prefs[Keys.AUTO_BACKUP_FOLDER_LABEL] ?: "",
            useLocalAccount = prefs[Keys.USE_LOCAL_ACCOUNT] ?: false,
            activeWorkspaceId = prefs[Keys.ACTIVE_WORKSPACE_ID] ?: "",

            githubRepo = prefs[Keys.GITHUB_REPO] ?: ""
        )
    }

    suspend fun setThemeMode(value: ThemeMode) = update { it[Keys.THEME_MODE] = value.name }
    suspend fun setDynamicColor(value: Boolean) = update { it[Keys.DYNAMIC_COLOR] = value }
    suspend fun setAccentPalette(value: AccentPalette) = update { it[Keys.ACCENT_PALETTE] = value.name }
    suspend fun setFontScale(value: FontScaleOption) = update { it[Keys.FONT_SCALE] = value.name }
    suspend fun setCardDensity(value: CardDensity) = update { it[Keys.CARD_DENSITY] = value.name }
    suspend fun setCardCornerStyle(value: CardCornerStyle) = update { it[Keys.CARD_CORNER_STYLE] = value.name }

    suspend fun setSubtleListColors(value: Boolean) = update { it[Keys.SUBTLE_LIST_COLORS] = value }
    suspend fun setSubtleItemColors(value: Boolean) = update { it[Keys.SUBTLE_ITEM_COLORS] = value }
    suspend fun setTintIntensity(value: TintIntensity) = update { it[Keys.TINT_INTENSITY] = value.name }
    suspend fun setShowCardBorders(value: Boolean) = update { it[Keys.SHOW_CARD_BORDERS] = value }
    suspend fun setShowPreviewChips(value: Boolean) = update { it[Keys.SHOW_PREVIEW_CHIPS] = value }
    suspend fun setShowProgressBars(value: Boolean) = update { it[Keys.SHOW_PROGRESS_BARS] = value }
    suspend fun setRefreshRatePreference(value: RefreshRatePreference) = update {
        it[Keys.REFRESH_RATE_PREFERENCE] = value.name
    }

    suspend fun setDayFormatStyle(value: DayFormatStyle) = update { it[Keys.DAY_FORMAT_STYLE] = value.name }
    suspend fun setListNamePrefix(value: String) = update { it[Keys.LIST_NAME_PREFIX] = value.take(24) }
    suspend fun setShowCreatedTimestamp(value: Boolean) = update { it[Keys.SHOW_CREATED_TIMESTAMP] = value }
    suspend fun setHomeLayoutMode(value: HomeLayoutMode) = update { it[Keys.HOME_LAYOUT_MODE] = value.name }
    suspend fun setListSortOrder(value: ListSortOrder) = update { it[Keys.LIST_SORT_ORDER] = value.name }

    suspend fun setDefaultUnit(value: String) = update { it[Keys.DEFAULT_UNIT] = value }
    suspend fun setDefaultQuantity(value: Double) = update { it[Keys.DEFAULT_QUANTITY] = value.coerceAtLeast(0.1) }
    suspend fun setTrailingNumberAsQuantity(value: Boolean) = update { it[Keys.TRAILING_NUMBER_AS_QTY] = value }
    suspend fun setStripBulletsAndNumbers(value: Boolean) = update { it[Keys.STRIP_BULLETS] = value }
    suspend fun setAutoInferCategory(value: Boolean) = update { it[Keys.AUTO_INFER_CATEGORY] = value }
    suspend fun setCopyIncludeQuantities(value: Boolean) = update { it[Keys.COPY_INCLUDE_QUANTITIES] = value }
    suspend fun setCopyOnlyUnchecked(value: Boolean) = update { it[Keys.COPY_ONLY_UNCHECKED] = value }

    suspend fun setShowCategoryTags(value: Boolean) = update { it[Keys.SHOW_CATEGORY_TAGS] = value }
    suspend fun setShowCategoryFilterBar(value: Boolean) = update { it[Keys.SHOW_CATEGORY_FILTER_BAR] = value }
    suspend fun setDefaultGroupByCategory(value: Boolean) = update { it[Keys.DEFAULT_GROUP_BY_CATEGORY] = value }
    suspend fun setItemSortOrder(value: ItemSortOrder) = update { it[Keys.ITEM_SORT_ORDER] = value.name }
    suspend fun setShowTickedSection(value: Boolean) = update { it[Keys.SHOW_TICKED_SECTION] = value }
    suspend fun setCollapseTickedByDefault(value: Boolean) = update { it[Keys.COLLAPSE_TICKED_BY_DEFAULT] = value }
    suspend fun setStrikeThroughTicked(value: Boolean) = update { it[Keys.STRIKETHROUGH_TICKED] = value }
    suspend fun setHapticFeedback(value: Boolean) = update { it[Keys.HAPTIC_FEEDBACK] = value }
    suspend fun setSwipeToDeleteEnabled(value: Boolean) = update { it[Keys.SWIPE_TO_DELETE_ENABLED] = value }
    suspend fun setConfirmBeforeClearTicked(value: Boolean) = update { it[Keys.CONFIRM_BEFORE_CLEAR_TICKED] = value }
    suspend fun setCurrencySymbol(value: String) = update {
        it[Keys.CURRENCY_SYMBOL] = value.trim().ifEmpty { "$" }.take(5)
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
        update { prefs ->
            val current = decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES]).toMutableList()
            val existingSameName = current.firstOrNull { it.label.equals(cleanLabel, ignoreCase = true) }
            if (existingSameName != null) {
                created = existingSameName
                return@update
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
            prefs[Keys.CUSTOM_CATEGORIES] = encodeCustomCategories(current)
            created = item
        }
        return created
    }

    suspend fun updateCustomCategory(code: String, newLabel: String, newColorIndex: Int) {
        val cleanLabel = newLabel.trim().take(28)
        if (cleanLabel.isEmpty()) return
        update { prefs ->
            val updated = decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES]).map { cat ->
                if (cat.code.equals(code, ignoreCase = true)) {
                    cat.copy(label = cleanLabel, colorIndex = newColorIndex)
                } else {
                    cat
                }
            }
            prefs[Keys.CUSTOM_CATEGORIES] = encodeCustomCategories(updated)
        }
    }

    suspend fun deleteCustomCategory(code: String) {
        update { prefs ->
            val remaining = decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES])
                .filterNot { it.code.equals(code, ignoreCase = true) }
            prefs[Keys.CUSTOM_CATEGORIES] = encodeCustomCategories(remaining)
            val currentOrder = decodeStringList(prefs[Keys.CATEGORY_ORDER])
            if (currentOrder.isNotEmpty()) {
                val filteredOrder = currentOrder.filterNot { it.equals(code, ignoreCase = true) }
                prefs[Keys.CATEGORY_ORDER] = encodeStringList(filteredOrder)
            }
        }
    }

    suspend fun setCategoryOrder(order: List<String>) {
        val cleaned = order.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.uppercase() }
        update { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.CATEGORY_ORDER)
            } else {
                prefs[Keys.CATEGORY_ORDER] = encodeStringList(cleaned)
            }
        }
    }

    suspend fun resetCategoryOrder() {
        update { prefs ->
            prefs.remove(Keys.CATEGORY_ORDER)
        }
    }

    suspend fun mergeCustomCategories(imported: List<CustomCategory>) {
        if (imported.isEmpty()) return
        update { prefs ->
            val current = decodeCustomCategories(prefs[Keys.CUSTOM_CATEGORIES]).toMutableList()
            for (item in imported) {
                if (current.none { it.code.equals(item.code, ignoreCase = true) }) {
                    current.add(item)
                }
            }
            prefs[Keys.CUSTOM_CATEGORIES] = encodeCustomCategories(current)
        }
    }

    suspend fun setAutoBackupEnabled(value: Boolean) = update { it[Keys.AUTO_BACKUP_ENABLED] = value }
    suspend fun setAutoBackupFolder(uri: String, label: String) = update {
        it[Keys.AUTO_BACKUP_FOLDER_URI] = uri
        it[Keys.AUTO_BACKUP_FOLDER_LABEL] = label
    }
    suspend fun setUseLocalAccount(value: Boolean) = update { it[Keys.USE_LOCAL_ACCOUNT] = value }
    suspend fun setActiveWorkspaceId(value: String) = update {
        val clean = value.trim().take(64)
        if (clean.isEmpty()) {
            it.remove(Keys.ACTIVE_WORKSPACE_ID)
        } else {
            it[Keys.ACTIVE_WORKSPACE_ID] = clean
        }
    }

    suspend fun setGithubRepo(value: String) = update {
        it[Keys.GITHUB_REPO] = value.trim()
    }

    suspend fun resetAllSettings() {
        context.settingsDataStore.edit { prefs ->
            val preservedWorkspace = prefs[Keys.ACTIVE_WORKSPACE_ID]
            prefs.clear()
            if (!preservedWorkspace.isNullOrBlank()) {
                prefs[Keys.ACTIVE_WORKSPACE_ID] = preservedWorkspace
            }
        }
    }

    private suspend inline fun update(
        crossinline block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit
    ) {
        context.settingsDataStore.edit { prefs ->
            block(prefs)
        }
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
