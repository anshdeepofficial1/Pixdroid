package com.pixdroid.app.ui.navigation

import com.pixdroid.app.ui.icons.PixSymbols

/**
 * Every reachable screen. Routes are stable strings so deep links and process
 * restoration keep working across releases.
 */
object Routes {
    // Tabs
    const val HOME = "home"
    const val CREATE = "create"
    const val RESULTS = "results"
    const val SETTINGS = "settings"

    // Create flow
    const val SINGLE = "create/single"
    const val BATCH = "create/batch"
    const val REFERENCE = "create/reference"
    const val ENHANCE = "create/enhance"
    const val PRESETS = "create/presets"
    const val PRESET_EDITOR = "create/presets/editor?presetId={presetId}"
    fun presetEditor(id: String? = null) = "create/presets/editor?presetId=${id ?: ""}"

    // Results
    const val VIEWER = "results/viewer/{resultId}"
    const val COMPARE = "results/compare/{resultId}"
    const val COLLECTIONS = "results/collections"
    const val COLLECTION = "results/collections/{collectionId}"
    const val EXPORT = "results/export"
    fun viewer(id: String) = "results/viewer/$id"
    fun compare(id: String) = "results/compare/$id"
    fun collection(id: String) = "results/collections/$id"

    // Processing
    const val PROCESSING = "processing"
    const val QUEUE = "processing/queue"
    const val BATCH_DETAIL = "processing/batch/{batchId}"
    const val LOGS = "processing/logs"
    fun batchDetail(id: String) = "processing/batch/$id"

    // Settings tree
    const val APPEARANCE = "settings/appearance"
    const val GENERATION = "settings/generation"
    const val BATCH_SETTINGS = "settings/batch"
    const val REFERENCE_SETTINGS = "settings/reference"
    const val ENHANCEMENT_SETTINGS = "settings/enhancement"
    const val STORAGE = "settings/storage"
    const val GALLERY = "settings/gallery"
    const val EXPORT_SETTINGS = "settings/exports"
    const val NOTIFICATIONS = "settings/notifications"
    const val BACKGROUND = "settings/background"
    const val NETWORK = "settings/network"
    const val PRIVACY = "settings/privacy"
    const val CREDITS = "settings/credits"
    const val ADVANCED = "settings/advanced"
    const val DEVELOPER = "settings/developer"
    const val API_CONFIG = "settings/developer/api"
    const val ABOUT = "settings/about"
    const val STATISTICS = "settings/statistics"
    const val PROFILE = "settings/profile"
    const val SETTINGS_PRESETS = "settings/presets"
    const val IMPORT_EXPORT = "settings/data"

    // Entry
    const val ONBOARDING = "onboarding"
    const val HELP = "help"
}

data class TabDestination(
    val route: String,
    val label: String,
    val symbol: String
)

val BottomTabs = listOf(
    TabDestination(Routes.HOME, "Home", PixSymbols.Home),
    TabDestination(Routes.CREATE, "Create", PixSymbols.Create),
    TabDestination(Routes.RESULTS, "Results", PixSymbols.Results),
    TabDestination(Routes.SETTINGS, "Settings", PixSymbols.Settings)
)

/** Flat count kept in sync with [Routes]; asserted by unit test. */
val AllDestinations = listOf(
    Routes.HOME, Routes.CREATE, Routes.RESULTS, Routes.SETTINGS,
    Routes.SINGLE, Routes.BATCH, Routes.REFERENCE, Routes.ENHANCE,
    Routes.PRESETS, Routes.PRESET_EDITOR,
    Routes.VIEWER, Routes.COMPARE, Routes.COLLECTIONS, Routes.COLLECTION,
    Routes.EXPORT,
    Routes.PROCESSING, Routes.QUEUE, Routes.BATCH_DETAIL, Routes.LOGS,
    Routes.APPEARANCE, Routes.GENERATION, Routes.BATCH_SETTINGS,
    Routes.REFERENCE_SETTINGS, Routes.ENHANCEMENT_SETTINGS, Routes.STORAGE,
    Routes.GALLERY, Routes.EXPORT_SETTINGS, Routes.NOTIFICATIONS,
    Routes.BACKGROUND, Routes.NETWORK, Routes.PRIVACY, Routes.CREDITS,
    Routes.ADVANCED, Routes.DEVELOPER, Routes.API_CONFIG, Routes.ABOUT,
    Routes.STATISTICS, Routes.PROFILE, Routes.SETTINGS_PRESETS,
    Routes.IMPORT_EXPORT,
    Routes.ONBOARDING, Routes.HELP
)
