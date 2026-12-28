package app.taskcalendar.server

import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet

private const val NO_TRANSACTION = "no transaction is active"

/** One SQLite connection. Callers take turns. */
class SqlDatabase(
    path: String,
) : AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")
    private var inTransaction = false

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
        if (inTransaction) return block()
        execute("BEGIN IMMEDIATE")
        inTransaction = true
        var committed = false
        try {
            val result = block()
            execute("COMMIT")
            committed = true
            return result
        } finally {
            inTransaction = false
            if (!committed) rollback()
        }
    }

    /** SQLite rolls back by itself after some failures, such as a full disk. */
    private fun rollback() {
        val failure = runCatching { execute("ROLLBACK") }.exceptionOrNull() ?: return
        // There is nothing left to roll back. The failure that caused this is on its way up.
        if (NO_TRANSACTION !in failure.message.orEmpty()) throw failure
    }

    override fun close() = db.close()
}
