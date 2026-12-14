package com.recall.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import kotlinx.coroutines.flow.Flow

@Dao
interface TopicDao {
    @Query("SELECT * FROM topics WHERE archived = 0 ORDER BY nextDue ASC, name COLLATE NOCASE ASC")
    fun observeActive(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM topics WHERE id = :id")
    fun observe(id: Long): Flow<TopicEntity?>

    @Query("SELECT * FROM topics WHERE id = :id")
    suspend fun get(id: Long): TopicEntity?

    @Query("SELECT * FROM topics WHERE archived = 0 AND nextDue <= :day ORDER BY nextDue ASC, name COLLATE NOCASE ASC")
    suspend fun dueOnOrBefore(day: Long): List<TopicEntity>

    @Query("SELECT * FROM topics ORDER BY id ASC")
    suspend fun all(): List<TopicEntity>

    @Insert
    suspend fun insert(topic: TopicEntity): Long

    @Update
    suspend fun update(topic: TopicEntity)

    @Delete
    suspend fun delete(topic: TopicEntity)

    @Query("DELETE FROM topics")
    suspend fun deleteAll()
}

@Dao
interface LogDao {
    @Insert
    suspend fun insert(log: RevisionLogEntity): Long

    @Query("SELECT * FROM revision_log WHERE topicId = :topicId ORDER BY doneOn DESC, id DESC")
    fun observeFor(topicId: Long): Flow<List<RevisionLogEntity>>

    @Query("SELECT * FROM revision_log WHERE kind = 0 ORDER BY doneOn ASC")
    fun observeRevisions(): Flow<List<RevisionLogEntity>>

    @Query("SELECT * FROM revision_log ORDER BY id ASC")
    suspend fun all(): List<RevisionLogEntity>

    @Query("DELETE FROM revision_log WHERE topicId = :topicId")
    suspend fun deleteFor(topicId: Long)

    @Query("DELETE FROM revision_log")
    suspend fun deleteAll()
}

@Database(
    entities = [TopicEntity::class, RevisionLogEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class RecallDatabase : RoomDatabase() {
    abstract fun topics(): TopicDao
    abstract fun logs(): LogDao

    companion object {
        /**
         * Every future schema change MUST add a Migration here (e.g. MIGRATION_1_2) and bump
         * the version. Destructive fallback is deliberately NOT enabled: an app update must
         * never wipe the revision history.
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

        fun build(context: Context): RecallDatabase =
            Room.databaseBuilder(context.applicationContext, RecallDatabase::class.java, "recall.db")
                .addMigrations(*MIGRATIONS)
                .build()
    }
}
