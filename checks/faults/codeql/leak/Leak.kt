import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileReader
import java.sql.DriverManager

// Five resources that are never closed. The query has to report each of them.

fun firstByte(path: String): Int {
    val direct = FileInputStream(path)
    return direct.read()
}

fun openFile(path: String): FileInputStream = FileInputStream(path)

/** Only analysis across functions can see that the function called here opened a file. */
fun firstByteOfOpened(path: String): Int {
    val stream = openFile(path)
    return stream.read()
}

fun firstLine(path: String): String? {
    val reader = BufferedReader(FileReader(File(path)))
    return reader.readLine()
}

fun count(url: String): Boolean {
    val connection = DriverManager.getConnection(url)
    val statement = connection.createStatement()
    return statement.execute("select 1")
}
