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

@Entity(tableName = "custom_text_presets")
data class CustomTextPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val itemJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "custom_color_presets")
data class CustomColorPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val presetJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "custom_templates")
data class CustomTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val subtitle: String,
    val aspectRatioLabel: String,
    val fps: Int,
    val timelineJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "project_snapshots")
data class ProjectSnapshotEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectName: String,
    val timelineJson: String,
    val reason: String,
    val savedAtMs: Long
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

@Dao
interface StudioPresetDao {
    @Query("SELECT * FROM custom_text_presets ORDER BY createdAtMs DESC")
    fun observeTextPresets(): Flow<List<CustomTextPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTextPreset(entity: CustomTextPresetEntity)

    @Query("DELETE FROM custom_text_presets WHERE id = :id")
    suspend fun deleteTextPreset(id: String)

    @Query("SELECT * FROM custom_color_presets ORDER BY createdAtMs DESC")
    fun observeColorPresets(): Flow<List<CustomColorPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertColorPreset(entity: CustomColorPresetEntity)

    @Query("DELETE FROM custom_color_presets WHERE id = :id")
    suspend fun deleteColorPreset(id: String)

    @Query("SELECT * FROM custom_templates ORDER BY createdAtMs DESC")
    fun observeCustomTemplates(): Flow<List<CustomTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomTemplate(entity: CustomTemplateEntity)

    @Query("DELETE FROM custom_templates WHERE id = :id")
    suspend fun deleteCustomTemplate(id: String)
}

@Dao
interface ProjectSnapshotDao {
    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY savedAtMs DESC")
    fun observeSnapshots(projectId: String): Flow<List<ProjectSnapshotEntity>>

    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY savedAtMs DESC LIMIT 1")
    suspend fun getLatestSnapshot(projectId: String): ProjectSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(entity: ProjectSnapshotEntity)

    @Query("DELETE FROM project_snapshots WHERE projectId = :projectId AND id NOT IN (SELECT id FROM project_snapshots WHERE projectId = :projectId ORDER BY savedAtMs DESC LIMIT 10)")
    suspend fun pruneOldSnapshots(projectId: String)
}

@Database(
    entities = [
        ProjectEntity::class,
        ExportedVideoEntity::class,
        CustomTextPresetEntity::class,
        CustomColorPresetEntity::class,
        CustomTemplateEntity::class,
        ProjectSnapshotEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class SypayyDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun exportedVideoDao(): ExportedVideoDao
    abstract fun studioPresetDao(): StudioPresetDao
    abstract fun projectSnapshotDao(): ProjectSnapshotDao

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
