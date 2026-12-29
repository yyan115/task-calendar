import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.FileReader
import java.sql.DriverManager

fun firstByte(path: String): Int {
    val direct = FileInputStream(path)
    return direct.read()
}

fun openFile(path: String): FileInputStream = FileInputStream(path)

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

fun missing(value: String?): Int? {
    val text: String? = null
    return value?.length ?: text?.length
}

fun main(arguments: Array<String>) {
    println(firstByte(arguments[0]) + firstByteOfOpened(arguments[0]))
    println(firstLine(arguments[0]))
    println(count(arguments[0]))
}
