package app.taskcalendar.checks

import java.io.File
import kotlin.system.exitProcess

/**
 * Fails when compiled code holds direct or indirect recursion. The arguments are the folders of the
 * compiled classes.
 */
fun main(folders: Array<String>) {
    val classes =
        folders
            .flatMap { folder ->
                File(folder).walkTopDown().filter { it.extension == "class" }.toList()
            }.map { readClass(it.readBytes()) }
            .filter { it.name.startsWith("app/taskcalendar/") }
    if (classes.isEmpty()) {
        println("No classes of the project in ${folders.joinToString()}")
        exitProcess(1)
    }
    val found = cycles(edgesOf(classes))
    found.forEach { println("recursion: ${it.joinToString(" <- ")}") }
    println("${found.size} recursion problems in ${classes.size} classes")
    exitProcess(if (found.isEmpty()) 0 else 1)
}
