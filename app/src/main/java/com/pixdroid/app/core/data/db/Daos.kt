package com.pixdroid.app.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = 1")
    fun observe(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 1")
    suspend fun get(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)
}

@Dao
interface BatchDao {
    @Query("SELECT * FROM batches ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BatchEntity>>

    @Query("SELECT * FROM batches WHERE id = :id")
    fun observe(id: String): Flow<BatchEntity?>

    @Query("SELECT * FROM batches WHERE id = :id")
    suspend fun get(id: String): BatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(batch: BatchEntity)

    @Query("UPDATE batches SET completedImages = completedImages + :done, failedImages = failedImages + :failed, updatedAt = :now WHERE id = :id")
    suspend fun bumpProgress(id: String, done: Int, failed: Int, now: Long = System.currentTimeMillis())

    @Query("UPDATE batches SET completedImages = :done, failedImages = :failed, updatedAt = :now WHERE id = :id")
    suspend fun setProgress(id: String, done: Int, failed: Int, now: Long = System.currentTimeMillis())

    @Query("UPDATE batches SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM batches WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SourceImageDao {
    @Query("SELECT * FROM source_images WHERE batchId = :batchId ORDER BY position ASC")
    fun observeForBatch(batchId: String): Flow<List<SourceImageEntity>>

    @Query("SELECT * FROM source_images WHERE batchId = :batchId ORDER BY position ASC")
    suspend fun forBatch(batchId: String): List<SourceImageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(images: List<SourceImageEntity>)

    @Query("UPDATE source_images SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("UPDATE source_images SET resultId = :resultId WHERE id = :id")
    suspend fun attachResult(id: String, resultId: String?)

    @Query("UPDATE source_images SET resultId = :resultId WHERE batchId = :batchId AND uri = :uri")
    suspend fun attachResultByUri(batchId: String, uri: String, resultId: String?)

    @Query("DELETE FROM source_images WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status IN ('PREPARING','PAIRING','UPLOADING','SUBMITTED','PROCESSING','DOWNLOADING','VALIDATING','SPLITTING','SAVING','AWAITING_RETRY') ORDER BY createdAt ASC")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observe(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE batchId = :batchId ORDER BY createdAt ASC")
    fun observeForBatch(batchId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE status = 'QUEUED' ORDER BY createdAt ASC LIMIT :limit")
    suspend fun nextQueued(limit: Int): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status IN ('SUBMITTED','PROCESSING','DOWNLOADING') AND providerTaskId IS NOT NULL ORDER BY createdAt ASC")
    suspend fun resumableRemote(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE status IN ('PREPARING','PAIRING','UPLOADING','SUBMITTED','PROCESSING','DOWNLOADING','VALIDATING','SPLITTING','SAVING','AWAITING_RETRY')")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE status IN ('PREPARING','PAIRING','UPLOADING','SUBMITTED','PROCESSING','DOWNLOADING','VALIDATING','SPLITTING','SAVING','AWAITING_RETRY')")
    suspend fun activeCount(): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'QUEUED'")
    suspend fun queuedCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET status = :status, stageLabel = :stage, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: String, stage: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tasks WHERE batchId = :batchId AND status IN ('COMPLETED','FAILED','CANCELLED','NEEDS_REVIEW')")
    suspend fun deleteFinishedForBatch(batchId: String)

    @Query("DELETE FROM tasks WHERE status IN ('COMPLETED','FAILED','CANCELLED')")
    suspend fun clearFinished()
}

@Dao
interface PairManifestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(manifest: PairManifestEntity)

    @Query("SELECT * FROM pair_manifests WHERE taskId = :taskId")
    suspend fun get(taskId: String): PairManifestEntity?

    @Query("DELETE FROM pair_manifests WHERE taskId = :taskId")
    suspend fun delete(taskId: String)
}

@Dao
interface ResultDao {
    @Query("SELECT * FROM results ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ResultEntity>>

    @Query("SELECT * FROM results WHERE isFavorite = 1 ORDER BY createdAt DESC")
    fun observeFavorites(): Flow<List<ResultEntity>>

    @Query("SELECT * FROM results WHERE id = :id")
    fun observe(id: String): Flow<ResultEntity?>

    @Query("SELECT * FROM results WHERE id = :id")
    suspend fun get(id: String): ResultEntity?

    @Query("SELECT * FROM results WHERE providerTaskId = :taskId")
    suspend fun forTask(taskId: String): List<ResultEntity>

    @Query("SELECT * FROM results WHERE uri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): ResultEntity?

    @Query("SELECT * FROM results ORDER BY createdAt DESC")
    suspend fun all(): List<ResultEntity>

    @Query("SELECT COUNT(*) FROM results")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(result: ResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(results: List<ResultEntity>)

    @Update
    suspend fun update(result: ResultEntity)

    @Query("UPDATE results SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE results SET isExported = 1 WHERE id IN (:ids)")
    suspend fun markExported(ids: List<String>)

    @Query("DELETE FROM results WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections WHERE id = :id")
    fun observe(id: String): Flow<CollectionEntity?>

    @Query("SELECT * FROM collections WHERE id = :id")
    suspend fun get(id: String): CollectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(collection: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun delete(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addResult(ref: CollectionResultCrossRef)

    @Query("DELETE FROM collection_results WHERE collectionId = :collectionId AND resultId = :resultId")
    suspend fun removeResult(collectionId: String, resultId: String)

    @Query("SELECT r.* FROM results r INNER JOIN collection_results c ON r.id = c.resultId WHERE c.collectionId = :collectionId ORDER BY c.addedAt DESC")
    fun observeResults(collectionId: String): Flow<List<ResultEntity>>

    @Query("SELECT collectionId FROM collection_results WHERE resultId = :resultId")
    suspend fun collectionsForResult(resultId: String): List<String>

    @Query("SELECT COUNT(*) FROM collection_results WHERE collectionId = :collectionId")
    fun observeCount(collectionId: String): Flow<Int>
}

@Dao
interface StatDao {
    @Query("SELECT * FROM statistics WHERE id = 1")
    fun observe(): Flow<StatEntity?>

    @Query("SELECT * FROM statistics WHERE id = 1")
    suspend fun get(): StatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stats: StatEntity)

    @Query("DELETE FROM statistics")
    suspend fun clear()
}

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT * FROM presets WHERE id = :id")
    suspend fun get(id: String): PresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: PresetEntity)

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TaskEventDao {
    @Query("SELECT * FROM task_events ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<TaskEventEntity>>

    @Query("SELECT * FROM task_events WHERE taskId = :taskId ORDER BY timestamp DESC")
    fun observeForTask(taskId: String): Flow<List<TaskEventEntity>>

    @Insert
    suspend fun insert(event: TaskEventEntity)

    @Query("DELETE FROM task_events WHERE timestamp < :cutoff")
    suspend fun prune(cutoff: Long)

    @Query("DELETE FROM task_events")
    suspend fun clearAll()
}

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts WHERE mode = :mode")
    suspend fun get(mode: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: DraftEntity)

    @Query("DELETE FROM drafts")
    suspend fun clear()
}

@Dao
interface GalleryIndexDao {
    @Transaction
    @Query("SELECT * FROM results")
    suspend fun allForIndex(): List<ResultEntity>
}
