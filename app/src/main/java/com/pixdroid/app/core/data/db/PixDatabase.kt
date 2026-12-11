package com.pixdroid.app.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        BatchEntity::class,
        SourceImageEntity::class,
        TaskEntity::class,
        PairManifestEntity::class,
        ResultEntity::class,
        CollectionEntity::class,
        CollectionResultCrossRef::class,
        StatEntity::class,
        PresetEntity::class,
        TaskEventEntity::class,
        DraftEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class PixDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun batchDao(): BatchDao
    abstract fun sourceImageDao(): SourceImageDao
    abstract fun taskDao(): TaskDao
    abstract fun pairManifestDao(): PairManifestDao
    abstract fun resultDao(): ResultDao
    abstract fun collectionDao(): CollectionDao
    abstract fun statDao(): StatDao
    abstract fun presetDao(): PresetDao
    abstract fun taskEventDao(): TaskEventDao
    abstract fun draftDao(): DraftDao

    companion object {
        fun build(context: Context): PixDatabase =
            Room.databaseBuilder(context, PixDatabase::class.java, "pixdroid.db")
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
