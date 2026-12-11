package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import android.content.Context
import com.example.data.model.DocumentType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "office_documents")
data class OfficeDocumentEntity(
    @androidx.room.PrimaryKey val id: String,
    val title: String,
    val type: DocumentType,
    val fileName: String,
    val previewSnippet: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false
)

class OfficeConverters {
    @TypeConverter
    fun fromDocumentType(type: DocumentType): String = type.name

    @TypeConverter
    fun toDocumentType(value: String): DocumentType =
        DocumentType.entries.find { it.name == value } ?: DocumentType.WRITER
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM office_documents ORDER BY isPinned DESC, updatedAt DESC")
    fun getAllDocuments(): Flow<List<OfficeDocumentEntity>>

    @Query("SELECT * FROM office_documents ORDER BY updatedAt DESC LIMIT :limit")
    fun getRecentDocuments(limit: Int = 10): Flow<List<OfficeDocumentEntity>>

    @Query("SELECT * FROM office_documents WHERE type = :type ORDER BY updatedAt DESC")
    fun getDocumentsByType(type: DocumentType): Flow<List<OfficeDocumentEntity>>

    @Query(
        "SELECT * FROM office_documents WHERE title LIKE '%' || :query || '%' OR previewSnippet LIKE '%' || :query || '%' ORDER BY updatedAt DESC"
    )
    fun searchDocuments(query: String): Flow<List<OfficeDocumentEntity>>

    @Query("SELECT * FROM office_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): OfficeDocumentEntity?

    @Query("SELECT * FROM office_documents")
    suspend fun getAllSnapshot(): List<OfficeDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: OfficeDocumentEntity)

    @Query("DELETE FROM office_documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [OfficeDocumentEntity::class], version = 1, exportSchema = false)
@TypeConverters(OfficeConverters::class)
abstract class OfflineOfficeDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: OfflineOfficeDatabase? = null

        fun getInstance(context: Context): OfflineOfficeDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    OfflineOfficeDatabase::class.java,
                    "offline_office.db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
