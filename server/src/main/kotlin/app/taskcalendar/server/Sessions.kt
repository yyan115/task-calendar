package app.taskcalendar.server

/** What a session was started from. */
enum class Device { APP, BROWSER }

/** A signed in device or browser. Only the digest of its token is kept. */
data class Session(
    val id: String,
    val tokenDigest: String,
    val created: Long,
    val used: Long,
    val client: String,
    /** What signed in, such as the app or a browser. */
    val device: Device,
    /** Ties the session to the password it signed in with, so that a new password ends it. */
    val password: String,
)

/** Where the sessions are kept. */
interface Sessions {
    fun add(session: Session)

    fun find(tokenDigest: String): Session?

    fun touch(
        id: String,
        used: Long,
    )

    fun remove(id: String)

    fun all(): List<Session>
}
