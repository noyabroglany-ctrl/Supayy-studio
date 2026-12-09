package com.example.sypayy.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val timelineJson: String,
    val thumbnailPath: String?,
    val durationMs: Long,
    val aspectRatioLabel: String,
    val isDraft: Boolean,
    val templateId: String?,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "exported_videos")
data class ExportedVideoEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val title: String,
    val filePath: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val resolutionLabel: String,
    val frameRate: Int,
    val createdAtMs: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getLatestProject(): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("UPDATE projects SET name = :newName, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renameProject(id: String, newName: String, updatedAtMs: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface ExportedVideoDao {
    @Query("SELECT * FROM exported_videos ORDER BY createdAtMs DESC")
    fun observeAllExports(): Flow<List<ExportedVideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExport(entity: ExportedVideoEntity)

    @Query("DELETE FROM exported_videos WHERE id = :id")
    suspend fun deleteExportById(id: String)
}

@Database(
    entities = [ProjectEntity::class, ExportedVideoEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SypayyDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun exportedVideoDao(): ExportedVideoDao

    companion object {
        @Volatile
        private var INSTANCE: SypayyDatabase? = null

        fun getInstance(context: Context): SypayyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SypayyDatabase::class.java,
                    "sypayy_studio.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
