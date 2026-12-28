package app.taskcalendar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Room
import androidx.room.RoomDatabase
import app.taskcalendar.core.AppJson
import app.taskcalendar.core.Entry
import app.taskcalendar.core.Record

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

@Database(
    entities = [EntryRow::class, RecordRow::class, ShownRow::class],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao

    abstract fun recordDao(): RecordDao

    abstract fun shownDao(): ShownDao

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
