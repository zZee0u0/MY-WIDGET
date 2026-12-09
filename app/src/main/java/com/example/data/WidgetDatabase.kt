package com.example.data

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

@Entity(tableName = "saved_widgets")
data class SavedWidgetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val configJson: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "installed_widget_instances")
data class InstalledWidgetInstanceEntity(
    @PrimaryKey val appWidgetId: Int,
    val designId: String,
    val category: String,
    val configJson: String,
    val updatedAt: Long
)

@Dao
interface SavedWidgetDao {
    @Query("SELECT * FROM saved_widgets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SavedWidgetEntity>>

    @Query("SELECT * FROM saved_widgets ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<SavedWidgetEntity>

    @Query("SELECT * FROM saved_widgets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedWidgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedWidgetEntity)

    @Query("DELETE FROM saved_widgets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface InstalledWidgetInstanceDao {
    @Query("SELECT * FROM installed_widget_instances ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<InstalledWidgetInstanceEntity>>

    @Query("SELECT * FROM installed_widget_instances")
    suspend fun getAllOnce(): List<InstalledWidgetInstanceEntity>

    @Query("SELECT * FROM installed_widget_instances WHERE appWidgetId = :appWidgetId LIMIT 1")
    suspend fun getByAppWidgetId(appWidgetId: Int): InstalledWidgetInstanceEntity?

    @Query("SELECT * FROM installed_widget_instances WHERE designId = :designId")
    suspend fun getByDesignId(designId: String): List<InstalledWidgetInstanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InstalledWidgetInstanceEntity)

    @Query("DELETE FROM installed_widget_instances WHERE appWidgetId = :appWidgetId")
    suspend fun deleteByAppWidgetId(appWidgetId: Int)
}

@Database(
    entities = [SavedWidgetEntity::class, InstalledWidgetInstanceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class WidgetDatabase : RoomDatabase() {
    abstract fun savedWidgetDao(): SavedWidgetDao
    abstract fun installedWidgetInstanceDao(): InstalledWidgetInstanceDao

    companion object {
        @Volatile
        private var INSTANCE: WidgetDatabase? = null

        fun getInstance(context: Context): WidgetDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WidgetDatabase::class.java,
                    "my_widget_studio.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
