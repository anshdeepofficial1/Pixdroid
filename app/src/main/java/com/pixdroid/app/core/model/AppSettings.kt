package com.pixdroid.app.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Enumerations shared by UI, persistence and the engine
// ---------------------------------------------------------------------------

enum class ThemeMode { SYSTEM, LIGHT, DARK, AMOLED }
enum class Density { COMPACT, DEFAULT, COMFORTABLE }
enum class AnimationIntensity { FULL, REDUCED, NONE }
enum class CreateMode { SINGLE, BATCH, REFERENCE, ENHANCE }
enum class ProcessingPolicy { MAX_QUALITY, CREDIT_SAVER }
enum class PairOrientation { AUTO, HORIZONTAL, VERTICAL }
enum class PairCompatibility { STRICT, RELATIVE }
enum class FailedPanelRetry { AUTO, MANUAL, NEVER }
enum class GalleryLayout { GRID, MASONRY }
enum class SortOrder { NEWEST, OLDEST, NAME }
enum class OutputFormat { PNG, JPG }
enum class UploadMethod { DIRECT_VMODEL, TEMPORARY_HOSTING, ASK_EVERY_TIME }
enum class TaskStatus {
    QUEUED, PREPARING, PAIRING, UPLOADING, SUBMITTED, PROCESSING, DOWNLOADING,
    VALIDATING, SPLITTING, SAVING, COMPLETED, PAUSED, FAILED, CANCELLED,
    AWAITING_RETRY, NEEDS_REVIEW
}
enum class ValidationStatus { NOT_APPLICABLE, VALID, UNCERTAIN, FAILED }
enum class PanelRole { SOURCE, REFERENCE, RESULT, COMBINED, ORIGINAL }

val CreateMode.label: String
    get() = when (this) {
        CreateMode.SINGLE -> "Single"
        CreateMode.BATCH -> "Batch"
        CreateMode.REFERENCE -> "Reference"
        CreateMode.ENHANCE -> "Enhance"
    }

val CreateMode.subtitle: String
    get() = when (this) {
        CreateMode.SINGLE -> "One photo, one idea, fully reimagined."
        CreateMode.BATCH -> "One prompt across a whole shoot."
        CreateMode.REFERENCE -> "Borrow a look, keep your subject."
        CreateMode.ENHANCE -> "Sharper detail, bigger prints."
    }

val TaskStatus.isTerminal: Boolean
    get() = this in setOf(TaskStatus.COMPLETED, TaskStatus.FAILED, TaskStatus.CANCELLED, TaskStatus.NEEDS_REVIEW)

val TaskStatus.isActive: Boolean
    get() = this in setOf(
        TaskStatus.PREPARING, TaskStatus.PAIRING, TaskStatus.UPLOADING, TaskStatus.SUBMITTED,
        TaskStatus.PROCESSING, TaskStatus.DOWNLOADING, TaskStatus.VALIDATING, TaskStatus.SPLITTING,
        TaskStatus.SAVING, TaskStatus.AWAITING_RETRY
    )

// ---------------------------------------------------------------------------
// Persistent settings. Nested sections keep the settings UI and import/export
// format readable while everything persists as one versioned JSON document.
// ---------------------------------------------------------------------------

@Serializable
data class AppearanceSettings(
    val theme: String = ThemeMode.SYSTEM.name,
    val dynamicColor: Boolean = true,
    val accentArgb: Long = 0xFF5B3FD1,
    val density: String = Density.DEFAULT.name,
    val fontScale: Float = 1f,
    val animationIntensity: String = AnimationIntensity.FULL.name,
    val reducedMotion: Boolean = false,
    val haptics: Boolean = true,
    val language: String = "system",
    val adaptiveLayouts: Boolean = true
)

@Serializable
data class GenerationSettings(
    val defaultMode: String = CreateMode.SINGLE.name,
    val resolution: Int = 2,              // 0 = 1K, 1 = 2K, 2 = 4K
    val megapixels: Float = 4f,
    val steps: Int = 4,
    val format: String = OutputFormat.PNG.name,
    val jpegQuality: Int = 95,
    val aspect: String = "default",
    val sameFace: Boolean = false,
    val samePose: Boolean = false,
    val preserveAspect: Boolean = true,
    val promptOptimization: Boolean = true,
    val defaultPrompt: String = "",
    val rememberPrompt: Boolean = true,
    val rememberSession: Boolean = true,
    val autoSave: Boolean = true
)

@Serializable
data class BatchSettings(
    val smartPairing: Boolean = true,
    val pairingOrientation: String = PairOrientation.AUTO.name,
    val compatibility: String = PairCompatibility.RELATIVE.name,
    val preserveComposition: Boolean = true,
    val paddingColorArgb: Long = 0xFFFFFFFF,
    val policy: String = ProcessingPolicy.CREDIT_SAVER.name,
    val validatePanels: Boolean = true,
    val detectUnchanged: Boolean = true,
    val failedPanelRetry: String = FailedPanelRetry.MANUAL.name,
    val oddHandling: String = "INDIVIDUAL",
    val maxTasks: Int = 8,
    val maxUploads: Int = 2,
    val maxDownloads: Int = 2,
    val localWorkers: Int = 1,
    val maxBatchSize: Int = 50
)

@Serializable
data class ReferenceSettings(
    val sameFace: Boolean = true,
    val samePose: Boolean = true,
    val identityPreservation: Boolean = true,
    val compositionPreservation: Boolean = true,
    val rememberReference: Boolean = false,
    val promptOptimization: Boolean = true
)

@Serializable
data class EnhancementSettings(
    val factor: Int = 2,
    val engine: String = "LOCAL",
    val preserveOriginal: Boolean = true,
    val autoEnhance: Boolean = false,
    val concurrency: Int = 1,
    val format: String = OutputFormat.PNG.name,
    val aiPrompt: String = "Enhance this photograph with natural fine detail, accurate colours and clean edges. " +
        "Do not change the subject, composition, identity or framing. Preserve every existing element."
)

@Serializable
data class StorageSettings(
    val resultsFolder: String = "Pictures/Pixdroid/Results",
    val enhancedFolder: String = "Pictures/Pixdroid/Enhanced",
    val exportsFolder: String = "Pictures/Pixdroid/Exports",
    val dateFolders: Boolean = true,
    val filenamePrefix: String = "Pixdroid",
    val filenamePattern: String = "{prefix}_{yyyyMMdd}_{HHmmss}_{index}",
    val duplicateHandling: String = "INCREMENT",
    val keepSources: Boolean = true,
    val keepCombined: Boolean = false,
    val tempCleanupDays: Int = 7,
    val thumbnailQuality: String = "MEDIUM",
    val thumbnailCacheMb: Int = 256,
    val autoMemory: Boolean = true,
    val lowStorageWarn: Boolean = true,
    val minFreeMb: Int = 512
)

@Serializable
data class GallerySettings(
    val layout: String = GalleryLayout.GRID.name,
    val columns: Int = 3,
    val sort: String = SortOrder.NEWEST.name,
    val groupByDate: Boolean = true,
    val showResolution: Boolean = true,
    val showFileSize: Boolean = true,
    val showMode: Boolean = true,
    val showSaved: Boolean = true,
    val viewerBackground: String = "BLACK",
    val doubleTapZoom: Boolean = true,
    val confirmDelete: Boolean = true,
    val shareFormat: String = "ORIGINAL"
)

@Serializable
data class ExportSettings(
    val autoDownload: Boolean = true,
    val retryLimit: Int = 3,
    val parallelDownloads: Int = 2,
    val zipLimit: Int = 500,
    val zipCompression: Int = 6,
    val exportMetadata: Boolean = true,
    val wifiOnlyDownloads: Boolean = false,
    val preserveQuality: Boolean = true
)

@Serializable
data class BackgroundSettings(
    val continueInBackground: Boolean = true,
    val resumeOnStart: Boolean = true,
    val batterySaver: Boolean = true,
    val pauseLowBattery: Boolean = true,
    val pauseLowStorage: Boolean = true,
    val keepScreenOn: Boolean = false,
    val stopConfirmation: Boolean = true,
    val autoRecover: Boolean = true
)

@Serializable
data class NetworkSettings(
    val wifiOnly: Boolean = false,
    val allowMobile: Boolean = true,
    val connectTimeoutMs: Int = 30_000,
    val uploadTimeoutMs: Int = 180_000,
    val downloadTimeoutMs: Int = 300_000,
    val pollIntervalMs: Int = 3_000,
    val retryLimit: Int = 4,
    val backoffBaseMs: Int = 2_000
)

@Serializable
data class NotificationSettings(
    val progress: Boolean = true,
    val batchDone: Boolean = true,
    val imageDone: Boolean = false,
    val failures: Boolean = true,
    val downloadFailures: Boolean = true,
    val lowStorage: Boolean = true,
    val lowCredit: Boolean = true,
    val sound: Boolean = true,
    val vibration: Boolean = true
)

@Serializable
data class PrivacySettings(
    val appLock: Boolean = false,
    val biometric: Boolean = true,
    val protectDeveloper: Boolean = true,
    val savePromptHistory: Boolean = true,
    val redactDiagnostics: Boolean = true
)

@Serializable
data class CreditSettings(
    val lowCreditThreshold: Double = 100.0,
    val requireApproval: Boolean = false,
    val pricePerTaskUsd: Double = 0.01,
    /** Optional user correction for display; provider balance remains available by clearing it. */
    val manualBalance: Double? = null
)

@Serializable
data class AdvancedSettings(
    val modelVersion: String = DEFAULT_MODEL_VERSION,
    val modelName: String = "vmodel/v-editor",
    val baseUrl: String = "https://api.vmodel.ai",
    val horizontalTemplate: String = DEFAULT_HORIZONTAL_TEMPLATE,
    val verticalTemplate: String = DEFAULT_VERTICAL_TEMPLATE,
    val unchangedThreshold: Double = 0.995,
    val similarityThreshold: Double = 0.92,
    val verboseLogging: Boolean = false,
    val respectProviderDefaults: Boolean = true,
    val uploadMethod: String = UploadMethod.TEMPORARY_HOSTING.name,
    @Deprecated("Use uploadMethod; retained only to import older settings")
    val temporaryUpload: Boolean = false
) {
    companion object {
        const val DEFAULT_MODEL_VERSION =
            "b7eae3b3e3091ec6ce78162ccf39fea6d1fa9aaf41ec1cac375441d1cdc3997f"

        const val DEFAULT_HORIZONTAL_TEMPLATE =
            "The input contains two separate photographs arranged in LEFT and RIGHT panels. " +
                "Apply the following editing instruction independently and completely to BOTH photographs: " +
                "{prompt}. Preserve each photograph's independent subject, composition and panel position. " +
                "Do not merge the photographs, exchange subjects or leave either panel unedited. " +
                "Return the complete edited two-panel canvas. {faces}{poses}{composition}"

        const val DEFAULT_VERTICAL_TEMPLATE =
            "The input contains two separate photographs arranged in TOP and BOTTOM panels. " +
                "Apply the following editing instruction independently and completely to BOTH photographs: " +
                "{prompt}. Preserve each photograph's independent subject, composition and panel position. " +
                "Do not merge the photographs, exchange subjects or leave either panel unedited. " +
                "Return the complete edited two-panel canvas. {faces}{poses}{composition}"
    }
}

@Serializable
data class ProfileSettings(
    val displayName: String = "Creator",
    val avatarUri: String = ""
)

@Serializable
data class AppSettings(
    val version: Int = 1,
    val onboardingComplete: Boolean = false,
    val appearance: AppearanceSettings = AppearanceSettings(),
    val generation: GenerationSettings = GenerationSettings(),
    val batch: BatchSettings = BatchSettings(),
    val reference: ReferenceSettings = ReferenceSettings(),
    val enhancement: EnhancementSettings = EnhancementSettings(),
    val storage: StorageSettings = StorageSettings(),
    val gallery: GallerySettings = GallerySettings(),
    val exports: ExportSettings = ExportSettings(),
    val background: BackgroundSettings = BackgroundSettings(),
    val network: NetworkSettings = NetworkSettings(),
    val notifications: NotificationSettings = NotificationSettings(),
    val privacy: PrivacySettings = PrivacySettings(),
    val credits: CreditSettings = CreditSettings(),
    val advanced: AdvancedSettings = AdvancedSettings(),
    val profile: ProfileSettings = ProfileSettings(),
    val defaultPresetByMode: Map<String, String> = emptyMap()
) {
    companion object {
        val DEFAULTS = AppSettings()
    }
}

/** Session-level generation configuration. Never mutates saved defaults. */
@Serializable
data class GenerationConfig(
    val resolution: Int = 2,
    val megapixels: Float = 4f,
    val steps: Int = 4,
    val format: String = OutputFormat.PNG.name,
    val aspect: String = "default",
    val sameFace: Boolean = false,
    val samePose: Boolean = false,
    val preserveAspect: Boolean = true,
    val promptOptimization: Boolean = true,
    val smartPairing: Boolean = true,
    val policy: String = ProcessingPolicy.CREDIT_SAVER.name,
    val jpegQuality: Int = 95,
    val preserveComposition: Boolean = true,
    val paddingColorArgb: Long = 0xFFFFFFFF,
    val failedPanelRetry: String = FailedPanelRetry.MANUAL.name,
    val uploadMethod: String = UploadMethod.TEMPORARY_HOSTING.name,
    val thirdPartyUploadConsent: Boolean = false
) {
    companion object {
        fun from(settings: AppSettings, mode: CreateMode = CreateMode.SINGLE): GenerationConfig {
            val g = settings.generation
            val b = settings.batch
            return GenerationConfig(
                resolution = g.resolution,
                megapixels = g.megapixels,
                steps = g.steps,
                format = g.format,
                aspect = g.aspect,
                sameFace = if (mode == CreateMode.REFERENCE) settings.reference.sameFace else g.sameFace,
                samePose = if (mode == CreateMode.REFERENCE) settings.reference.samePose else g.samePose,
                preserveAspect = g.preserveAspect,
                promptOptimization = g.promptOptimization,
                smartPairing = b.smartPairing,
                policy = b.policy,
                jpegQuality = g.jpegQuality,
                preserveComposition = b.preserveComposition,
                paddingColorArgb = b.paddingColorArgb,
                failedPanelRetry = b.failedPanelRetry,
                uploadMethod = runCatching { UploadMethod.valueOf(settings.advanced.uploadMethod) }
                    .getOrDefault(UploadMethod.TEMPORARY_HOSTING)
                    .let { if (it == UploadMethod.DIRECT_VMODEL) UploadMethod.TEMPORARY_HOSTING else it }
                    .name
            )
        }
    }
}

@Serializable
data class PresetConfig(
    val resolution: Int = 2,
    val megapixels: Float = 4f,
    val steps: Int = 4,
    val format: String = OutputFormat.PNG.name,
    val aspect: String = "default",
    val sameFace: Boolean = false,
    val samePose: Boolean = false,
    val smartPairing: Boolean = true,
    val policy: String = ProcessingPolicy.CREDIT_SAVER.name
)

@Serializable
data class PresetExport(
    val name: String,
    val config: PresetConfig,
    val schema: Int = 1
)

/** Fully self-contained task configuration, snapshotted at submission time. */
@Serializable
data class TaskOptions(
    val config: GenerationConfig = GenerationConfig(),
    val enhancementEngine: String = "LOCAL",
    val enhancementFactor: Int = 2,
    val aiPrompt: String = "",
    val pairOrientation: String = PairOrientation.AUTO.name,
    val pairCompatibility: String = PairCompatibility.RELATIVE.name,
    val validatePanels: Boolean = true,
    val detectUnchanged: Boolean = true,
    val keepCombined: Boolean = false,
    val dateFolders: Boolean = true,
    val filenamePrefix: String = "Pixdroid",
    val filenamePattern: String = "{prefix}_{yyyyMMdd}_{HHmmss}_{index}",
    val resultsFolder: String = "Pictures/Pixdroid/Results",
    val enhancedFolder: String = "Pictures/Pixdroid/Enhanced",
    val unchangedThreshold: Double = 0.995,
    val similarityThreshold: Double = 0.92
)

