package com.pixdroid.app.core.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Creator",
    val avatarUri: String = "",
    val installId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "batches", indices = [Index("createdAt")])
data class BatchEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val commonPrompt: String,
    val status: String,
    val totalImages: Int,
    val completedImages: Int = 0,
    val failedImages: Int = 0,
    val taskCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "source_images",
    foreignKeys = [ForeignKey(
        entity = BatchEntity::class,
        parentColumns = ["id"],
        childColumns = ["batchId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("batchId"), Index("resultId")]
)
data class SourceImageEntity(
    @PrimaryKey val id: String,
    val batchId: String,
    val uri: String,
    val width: Int,
    val height: Int,
    val position: Int,
    val displayName: String = "",
    val resultId: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks", indices = [Index("status"), Index("batchId"), Index("createdAt"), Index("providerTaskId")])
data class TaskEntity(
    @PrimaryKey val id: String,
    val batchId: String? = null,
    val mode: String,
    val prompt: String,
    val userPrompt: String,
    val status: String,
    val stageLabel: String = "Queued",
    val providerTaskId: String? = null,
    val sourceUri: String,
    val secondarySourceUri: String? = null,
    val referenceUri: String? = null,
    val optionsJson: String,
    val pairManifestId: String? = null,
    val resultIds: String? = null,
    val error: String? = null,
    val errorCode: String? = null,
    val attempts: Int = 0,
    val taskCost: Double? = null,
    val panelCount: Int = 1,
    val retryOf: String? = null,
    val needsReview: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val startedAt: Long? = null,
    val completedAt: Long? = null
)

@Entity(tableName = "pair_manifests", indices = [Index("taskId")])
data class PairManifestEntity(
    @PrimaryKey val taskId: String,
    val orientation: String,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val scale: Float,
    val paddingArgb: Long,
    val combinedPath: String,
    val manifestJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "results",
    indices = [Index("createdAt"), Index("batchId"), Index("isFavorite"), Index("mode"), Index("sourceUri")]
)
data class ResultEntity(
    @PrimaryKey val id: String,
    val uri: String,
    val folderPath: String,
    val fileName: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val prompt: String,
    val mode: String,
    val batchId: String? = null,
    val sourceUri: String? = null,
    val originalUri: String? = null,
    val enhancedOf: String? = null,
    val isFavorite: Boolean = false,
    val isEnhanced: Boolean = false,
    val isExported: Boolean = false,
    val validation: String = "NOT_APPLICABLE",
    val providerTaskId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "collection_results",
    primaryKeys = ["collectionId", "resultId"],
    foreignKeys = [
        ForeignKey(entity = CollectionEntity::class, parentColumns = ["id"], childColumns = ["collectionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ResultEntity::class, parentColumns = ["id"], childColumns = ["resultId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("resultId")]
)
data class CollectionResultCrossRef(
    val collectionId: String,
    val resultId: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "statistics")
data class StatEntity(
    @PrimaryKey val id: Int = 1,
    val lifetimeGenerated: Long = 0,
    val successfulTasks: Long = 0,
    val failedTasks: Long = 0,
    val estimatedCredits: Double = 0.0,
    val actualCredits: Double = 0.0,
    val pairingTasksSaved: Long = 0,
    val pairingImagesSaved: Long = 0,
    val uploadedImages: Long = 0,
    val bytesDownloaded: Long = 0
)

@Entity(tableName = "presets", indices = [Index("name")])
data class PresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val configJson: String,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_events", indices = [Index("taskId"), Index("timestamp")])
data class TaskEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: String,
    val message: String,
    val level: String = "INFO",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val mode: String,
    val prompt: String,
    val configJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)
