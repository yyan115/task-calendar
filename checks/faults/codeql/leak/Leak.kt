import java.io.FileInputStream

/** Opens a file for its caller, which has to close it. */
fun openFile(path: String): FileInputStream = FileInputStream(path)

/** Reads one byte and leaves the stream open. Only analysis across functions can see that. */
fun firstByte(path: String): Int {
    val stream = openFile(path)
    return stream.read()
}
