package app.taskcalendar.server

/** The sessions in the database of [store], whose calls take turns with the rest of it. */
internal class SessionTable(
    private val store: Store,
    private val db: SqlDatabase,
) : Sessions {
    private fun rows(
        where: String,
        vararg parameters: Any,
    ): List<Session> =
        store.locked {
            db.query(
                "SELECT id, token, created, used, client, device, password FROM sessions $where",
                *parameters,
            ) {
                Session(
                    id = it.getString("id"),
                    tokenDigest = it.getString("token"),
                    created = it.getLong("created"),
                    used = it.getLong("used"),
                    client = it.getString("client"),
                    device = Device.valueOf(it.getString("device")),
                    password = it.getString("password"),
                )
            }
        }

    override fun add(session: Session) =
        store.locked {
            db.execute(
                "INSERT INTO sessions (id, token, created, used, client, device, password) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?)",
                session.id,
                session.tokenDigest,
                session.created,
                session.used,
                session.client,
                session.device.name,
                session.password,
            )
        }

    override fun find(tokenDigest: String): Session? =
        rows("WHERE token = ?", tokenDigest).firstOrNull()

    override fun touch(
        id: String,
        used: Long,
    ) = store.locked { db.execute("UPDATE sessions SET used = ? WHERE id = ?", used, id) }

    override fun remove(id: String) =
        store.locked { db.execute("DELETE FROM sessions WHERE id = ?", id) }

    override fun all(): List<Session> = rows("ORDER BY used DESC")
}
