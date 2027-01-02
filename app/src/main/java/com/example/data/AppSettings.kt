package com.example.data

import androidx.compose.runtime.Immutable
import com.example.domain.CustomCategory

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    BLACK("Black")
}

enum class AccentPalette(val label: String) {
    EMERALD("Emerald"),
    OCEAN("Ocean"),
    TERRACOTTA("Terracotta"),
    PLUM("Plum"),
    AMBER("Amber")
}

enum class FontScaleOption(val label: String, val scale: Float) {
    COMPACT("Compact", 0.92f),
    DEFAULT("Default", 1.0f),
    LARGE("Large", 1.12f),
    EXTRA_LARGE("Extra Large", 1.24f)
}

enum class CardDensity(val label: String) {
    COMPACT("Compact"),
    STANDARD("Standard"),
    COMFORTABLE("Comfortable")
}

enum class CardCornerStyle(val label: String, val radiusDp: Int) {
    SHARP("Crisp", 10),
    ROUNDED("Rounded", 16),
    PILL("Soft", 24)
}

enum class TintIntensity(val label: String, val ratio: Float) {
    SOFT("Soft", 0.35f),
    BALANCED("Balanced", 0.60f),
    VIVID("Vivid", 0.85f)
}

enum class RefreshRatePreference(val label: String, val targetHz: Float?) {
    AUTO("Auto (Max)", null),
    HZ_60("60 Hz", 60f),
    HZ_90("90 Hz", 90f),
    HZ_120("120 Hz", 120f)
}

enum class HomeLayoutMode(val label: String) {
    AUTO("Auto"),
    ONE_COLUMN("1 Col"),
    TWO_COLUMNS("2 Cols")
}

enum class ListSortOrder(val label: String) {
    NEWEST_FIRST("Newest"),
    OLDEST_FIRST("Oldest"),
    NAME_ASC("Name A–Z"),
    MOST_REMAINING("Remaining")
}

enum class ItemSortOrder(val label: String) {
    ORIGINAL("Original"),
    NAME_ASC("Name A–Z"),
    CATEGORY("Category")
}

enum class DayFormatStyle(val label: String, val pattern: String) {
    FULL_DAY("Thursday, Dec 3", "EEEE, MMM d"),
    SHORT_WITH_YEAR("Thu, 3 Dec 2026", "EEE, d MMM yyyy"),
    ISO_DATE("2026-12-03", "yyyy-MM-dd"),
    COMPACT_DAY("Dec 3 (Thu)", "MMM d (EEE)")
}

@Immutable
data class AppSettings(
    // Appearance & Theme
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val accentPalette: AccentPalette = AccentPalette.EMERALD,
    val fontScale: FontScaleOption = FontScaleOption.DEFAULT,
    val cardDensity: CardDensity = CardDensity.COMPACT,
    val cardCornerStyle: CardCornerStyle = CardCornerStyle.ROUNDED,

    // Colors & Visuals
    val subtleListColors: Boolean = true,
    val subtleItemColors: Boolean = true,
    val tintIntensity: TintIntensity = TintIntensity.BALANCED,
    val showCardBorders: Boolean = true,
    val showPreviewChips: Boolean = true,
    val showProgressBars: Boolean = true,
    val refreshRatePreference: RefreshRatePreference = RefreshRatePreference.AUTO,

    // Lists & Naming
    val dayFormatStyle: DayFormatStyle = DayFormatStyle.FULL_DAY,
    val listNamePrefix: String = "",
    val showCreatedTimestamp: Boolean = true,
    val homeLayoutMode: HomeLayoutMode = HomeLayoutMode.AUTO,
    val listSortOrder: ListSortOrder = ListSortOrder.NEWEST_FIRST,

    // Text Parser & Quantities
    val defaultUnit: String = "pcs",
    val defaultQuantity: Double = 1.0,
    val trailingNumberAsQuantity: Boolean = true,
    val stripBulletsAndNumbers: Boolean = true,
    val autoInferCategory: Boolean = true,
    val copyIncludeQuantities: Boolean = true,
    val copyOnlyUnchecked: Boolean = true,

    // Shopping & Item Behavior
    val showCategoryTags: Boolean = true,
    val showCategoryFilterBar: Boolean = true,
    val defaultGroupByCategory: Boolean = false,
    val itemSortOrder: ItemSortOrder = ItemSortOrder.ORIGINAL,
    val showTickedSection: Boolean = true,
    val collapseTickedByDefault: Boolean = false,
    val strikeThroughTicked: Boolean = true,
    val hapticFeedback: Boolean = true,
    val swipeToDeleteEnabled: Boolean = true,
    val confirmBeforeClearTicked: Boolean = false,
    val customCategories: List<CustomCategory> = emptyList(),
    val categoryOrder: List<String> = emptyList(),
    val currencySymbol: String = "$",

    // Backup & Storage
    val autoBackupEnabled: Boolean = true,
    val autoBackupFolderUri: String = "",
    val autoBackupFolderLabel: String = "",
    val useLocalAccount: Boolean = false,
    val activeWorkspaceId: String = "",

    // App Updates
    val githubRepo: String = ""
)
