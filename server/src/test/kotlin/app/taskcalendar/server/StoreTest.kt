package app.taskcalendar.server

import app.taskcalendar.core.SyncStore
import app.taskcalendar.core.SyncStoreContract
import org.junit.After
import java.io.File
import kotlin.io.path.createTempDirectory

class StoreTest : SyncStoreContract() {
    private val dir: File = createTempDirectory("store").toFile()
    private var open: Store? = null

    override fun emptyStore(): SyncStore = Store(File(dir, "test.db").path).also { open = it }

    @After
    fun delete() {
        open?.close()
        val _ = dir.deleteRecursively()
    }
}
