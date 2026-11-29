import os

base_dir = r"C:\Users\Administrator\Documents\Projeler\kolay_izleme\SpeedReaderApp"

def create_file(path, content):
    full_path = os.path.join(base_dir, path)
    os.makedirs(os.path.dirname(full_path), exist_ok=True)
    with open(full_path, "w", encoding="utf-8") as f:
        f.write(content.strip() + "\n")

# Entity
create_file("app/src/main/java/com/speedreader/app/data/local/BookEntity.kt", """
package com.speedreader.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey
    val uriString: String,
    val title: String,
    val format: String,
    val lastReadPosition: Int,
    val totalWords: Int,
    val progressPercent: Int
)
""")

# Dao
create_file("app/src/main/java/com/speedreader/app/data/local/BookDao.kt", """
package com.speedreader.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books")
    fun getAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE uriString = :uri")
    suspend fun getBookByUri(uri: String): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET lastReadPosition = :position, progressPercent = :progress WHERE uriString = :uri")
    suspend fun updateProgress(uri: String, position: Int, progress: Int)
}
""")

# Database
create_file("app/src/main/java/com/speedreader/app/data/local/SpeedReaderDatabase.kt", """
package com.speedreader.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [BookEntity::class], version = 1, exportSchema = false)
abstract class SpeedReaderDatabase : RoomDatabase() {
    abstract val bookDao: BookDao
}
""")

# DI Module
create_file("app/src/main/java/com/speedreader/app/di/AppModule.kt", """
package com.speedreader.app.di

import android.app.Application
import androidx.room.Room
import com.speedreader.app.data.local.SpeedReaderDatabase
import com.speedreader.app.domain.rsvp.SmartPauseCalculator
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(app: Application): SpeedReaderDatabase {
        return Room.databaseBuilder(
            app,
            SpeedReaderDatabase::class.java,
            "speedreader_db"
        ).build()
    }

    @Provides
    @Singleton
    fun provideBookDao(db: SpeedReaderDatabase) = db.bookDao

    @Provides
    @Singleton
    fun provideSmartPauseCalculator() = SmartPauseCalculator()

    @Provides
    @Singleton
    fun provideSpeedReadingEngine(smartPauseCalculator: SmartPauseCalculator): SpeedReadingEngine {
        return SpeedReadingEngine(smartPauseCalculator)
    }
}
""")
