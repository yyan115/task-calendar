package app.taskcalendar.server

import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet

/** One SQLite connection. Callers take turns. */
class SqlDatabase(
    path: String,
) : AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")

    private fun <T> statement(
        sql: String,
        parameters: List<Any>,
        use: (PreparedStatement) -> T,
    ): T =
        db.prepareStatement(sql).use { prepared ->
            parameters.forEachIndexed { index, value -> prepared.setObject(index + 1, value) }
            use(prepared)
        }

    fun execute(
        sql: String,
        vararg parameters: Any,
    ) {
        val _ = statement(sql, parameters.toList()) { it.execute() }
    }

    fun <T> query(
        sql: String,
        vararg parameters: Any,
        map: (ResultSet) -> T,
    ): List<T> =
        statement(sql, parameters.toList()) { prepared ->
            prepared.executeQuery().use { rows ->
                generateSequence { if (rows.next()) map(rows) else null }.toList()
            }
        }

    /** Runs [block] so that all of its writes are kept or none. Nested calls join the outer one. */
    fun <T> transaction(block: () -> T): T {
        if (!db.autoCommit) return block()
        db.autoCommit = false
        var committed = false
        try {
            val result = block()
            db.commit()
            committed = true
            return result
        } finally {
            if (!committed) db.rollback()
            db.autoCommit = true
        }
    }

    override fun close() = db.close()
}
