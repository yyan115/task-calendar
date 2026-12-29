package app.taskcalendar.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries")
    fun getEntriesStream(): Flow<List<EntryRow>>

    @Query("SELECT * FROM entries")
    suspend fun all(): List<EntryRow>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun find(id: String): EntryRow?

    @Query("SELECT * FROM entries WHERE dirty = 1")
    suspend fun dirty(): List<EntryRow>

    @Upsert
    suspend fun put(row: EntryRow)

    @Query("UPDATE entries SET dirty = 1")
    suspend fun markAllDirty()
}

@Dao
interface RecordDao {
    @Query("SELECT * FROM records")
    fun getRecordsStream(): Flow<List<RecordRow>>

    @Query("SELECT * FROM records")
    suspend fun all(): List<RecordRow>

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun find(id: String): RecordRow?

    @Query("SELECT * FROM records WHERE entryId = :entryId")
    suspend fun of(entryId: String): List<RecordRow>

    @Query("SELECT * FROM records WHERE dirty = 1")
    suspend fun dirty(): List<RecordRow>

    @Upsert
    suspend fun put(row: RecordRow)

    @Query("UPDATE records SET dirty = 1")
    suspend fun markAllDirty()
}

/** The notifications already shown on this phone. */
@Dao
interface ShownDao {
    @Query("SELECT alertKey FROM shown")
    suspend fun keys(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(rows: List<ShownRow>)
}
