package app.taskcalendar.data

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
import androidx.room.Upsert
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.Record
import kotlinx.coroutines.flow.Flow

/** Rows hold the JSON form used for sync. [dirty] marks changes the server has not received. */
@Entity(tableName = "entries")
data class EntryRow(
    @PrimaryKey val id: String,
    val body: String,
    val dirty: Boolean,
) {
    fun decode(): Entry = AppJson.decodeFromString(Entry.serializer(), body)

    companion object {
        fun of(
            entry: Entry,
            dirty: Boolean,
        ) = EntryRow(entry.id, AppJson.encodeToString(Entry.serializer(), entry), dirty)
    }
}

@Entity(tableName = "records")
data class RecordRow(
    @PrimaryKey val id: String,
    val entryId: String,
    val body: String,
    val dirty: Boolean,
) {
    fun decode(): Record = AppJson.decodeFromString(Record.serializer(), body)

    companion object {
        fun of(
            record: Record,
            dirty: Boolean,
        ) = RecordRow(
            record.id,
            record.entryId,
            AppJson.encodeToString(Record.serializer(), record),
            dirty,
        )
    }
}

/** Notifications already shown on this phone. */
@Entity(tableName = "shown")
data class ShownRow(
    @PrimaryKey val alertKey: String,
)

@Dao
interface CalendarDao {
    @Query("SELECT * FROM entries")
    fun entriesFlow(): Flow<List<EntryRow>>

    @Query("SELECT * FROM records")
    fun recordsFlow(): Flow<List<RecordRow>>

    @Query("SELECT * FROM entries")
    suspend fun entries(): List<EntryRow>

    @Query("SELECT * FROM records")
    suspend fun records(): List<RecordRow>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: String): EntryRow?

    @Query("SELECT * FROM records WHERE id = :id")
    suspend fun record(id: String): RecordRow?

    @Query("SELECT * FROM records WHERE entryId = :entryId")
    suspend fun recordsFor(entryId: String): List<RecordRow>

    @Query("SELECT * FROM entries WHERE dirty = 1")
    suspend fun dirtyEntries(): List<EntryRow>

    @Query("SELECT * FROM records WHERE dirty = 1")
    suspend fun dirtyRecords(): List<RecordRow>

    @Upsert
    suspend fun put(row: EntryRow)

    @Upsert
    suspend fun put(row: RecordRow)

    @Query("UPDATE entries SET dirty = 1")
    suspend fun markEntriesDirty()

    @Query("UPDATE records SET dirty = 1")
    suspend fun markRecordsDirty()

    @Query("SELECT alertKey FROM shown")
    suspend fun shownKeys(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addShown(rows: List<ShownRow>)
}

@Database(
    entities = [EntryRow::class, RecordRow::class, ShownRow::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): CalendarDao

    companion object {
        fun open(context: Context): AppDatabase =
            Room
                .databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "task-calendar.db",
                ).build()
    }
}
