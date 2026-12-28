package app.taskcalendar.server

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** The longest a sign in lasts, for the session and for the cookie that holds its token. */
internal val SESSION_LIFETIME = 365.days

/** A session that is not used for this long ends. A signed in phone syncs far more often. */
internal val IDLE_LIMIT = 30.days

/** A use within this time of the last one is not written down. */
private val TOUCH_EVERY = 1.minutes

/** Failed sign ins are counted over this time, and block for it. */
internal val FAILURE_WINDOW = 5.minutes

internal const val MAX_FAILURES = 10
private const val TOKEN_BYTES = 32

/** Names the algorithm in front of a stored digest, so that a later one can stand beside it. */
private const val DIGEST_NAME = "sha256"

private fun sha256(value: String): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray())

private fun encoded(bytes: ByteArray): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

private fun digestOf(token: String): String = "$DIGEST_NAME:${encoded(sha256(token))}"

/** The password of the server, of which only the digest is kept. */
class PasswordDigest private constructor(
    internal val bytes: ByteArray,
) {
    companion object {
        fun of(password: String) = PasswordDigest(sha256(password))
    }
}

/**
 * Sign in with one password. Each sign in gets a random token, and the server keeps a session for
 * it until it is signed out, unused for too long, too old, or the password changes.
 */
class Auth(
    private val password: PasswordDigest,
    secret: ByteArray,
    private val sessions: Sessions,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Failures(
        val count: Int,
        val since: Long,
    )

    private val failures = ConcurrentHashMap<String, Failures>()
    private val random = SecureRandom()

    /** Marks the sessions of this password. It is keyed, so the database does not give it away. */
    private val passwordMark: String =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(secret, algorithm))
            encoded(doFinal(password.bytes))
        }

    fun isBlocked(client: String): Boolean {
        val entry = failures[client] ?: return false
        if (clock() - entry.since > FAILURE_WINDOW.inWholeMilliseconds) {
            failures.remove(client)
            return false
        }
        return entry.count >= MAX_FAILURES
    }

    fun checkPassword(
        candidate: String,
        client: String,
    ): Boolean {
        val matches = MessageDigest.isEqual(sha256(candidate), password.bytes)
        if (matches) {
            failures.remove(client)
        } else {
            val now = clock()
            failures.merge(client, Failures(1, now)) { old, _ -> old.copy(count = old.count + 1) }
        }
        return matches
    }

    /** Starts a session and returns its token, which is kept nowhere on the server. */
    fun signIn(
        client: String,
        device: Device = Device.BROWSER,
    ): String {
        val token = encoded(ByteArray(TOKEN_BYTES).also(random::nextBytes))
        val now = clock()
        sessions.add(
            Session(
                id = UUID.randomUUID().toString(),
                tokenDigest = digestOf(token),
                created = now,
                used = now,
                client = client,
                device = device,
                password = passwordMark,
            ),
        )
        return token
    }

    private fun isLive(
        session: Session,
        now: Long,
    ): Boolean =
        session.password == passwordMark &&
            now - session.created < SESSION_LIFETIME.inWholeMilliseconds &&
            now - session.used < IDLE_LIMIT.inWholeMilliseconds

    /** The session of a token, or null when there is none or it has ended. */
    fun verify(token: String): Session? {
        val session = sessions.find(digestOf(token)) ?: return null
        val now = clock()
        if (!isLive(session, now)) {
            sessions.remove(session.id)
            return null
        }
        if (now - session.used >= TOUCH_EVERY.inWholeMilliseconds) sessions.touch(session.id, now)
        return session
    }

    fun signOut(token: String) {
        sessions.find(digestOf(token))?.let { sessions.remove(it.id) }
    }

    /** The sessions that can still be used, the latest used first. */
    fun active(): List<Session> {
        val now = clock()
        return sessions.all().filter { isLive(it, now) }
    }

    /** Ends one session. False when there is no such session. */
    fun end(id: String): Boolean {
        val found = active().any { it.id == id }
        if (found) sessions.remove(id)
        return found
    }
}
