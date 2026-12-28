package app.taskcalendar.data

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** Exports are small. A file much larger than any calendar is not one. */
private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024
private const val BUFFER_BYTES = 8192

private fun readLimited(stream: InputStream): ByteArray? {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(BUFFER_BYTES)
    var count = stream.read(buffer)
    // Each read brings at least one byte, which bounds the number of reads.
    for (_ in 0..MAX_IMPORT_BYTES) {
        if (count < 0 || out.size() + count > MAX_IMPORT_BYTES) break
        out.write(buffer, 0, count)
        count = stream.read(buffer)
    }
    // The end of the file has been reached only if everything fitted.
    return out.toByteArray().takeIf { count < 0 }
}

/** Writes and reads the files that the user picks. */
class Documents(
    private val resolver: ContentResolver,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    /** True once the text is in the file. */
    suspend fun write(
        uri: Uri,
        text: String,
    ): Boolean =
        withContext(io) {
            runCatching {
                requireNotNull(resolver.openOutputStream(uri, "wt")).use {
                    it.write(text.toByteArray())
                }
            }.isSuccess
        }

    /** The text of the file, or null when it cannot be read or is too large to be an export. */
    suspend fun read(uri: Uri): String? =
        withContext(io) {
            runCatching { resolver.openInputStream(uri)?.use(::readLimited) }
                .getOrNull()
                ?.decodeToString()
        }
}
