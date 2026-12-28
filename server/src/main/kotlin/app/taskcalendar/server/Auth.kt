package app.taskcalendar.server

import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes

/** How long a sign in lasts, for the token and for the cookie that holds it. */
internal val SESSION_LIFETIME = 365.days

/** Failed sign ins are counted over this time, and block for it. */
internal val FAILURE_WINDOW = 5.minutes

internal const val MAX_FAILURES = 10
private const val TOKEN_PARTS = 2

/**
 * Single-password sign in. A token is an expiry time signed with the server secret
 * and the password, so changing the password signs every device out.
 */
class Auth(
    private val password: String,
    private val secret: ByteArray,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class Failures(
        val count: Int,
        val since: Long,
    )

    private val failures = ConcurrentHashMap<String, Failures>()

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
        val matches = MessageDigest.isEqual(digest(candidate), digest(password))
        if (matches) {
            failures.remove(client)
        } else {
            val now = clock()
            failures.merge(client, Failures(1, now)) { old, _ -> old.copy(count = old.count + 1) }
        }
        return matches
    }

    fun issueToken(): String {
        val expiry = clock() + SESSION_LIFETIME.inWholeMilliseconds
        return "$expiry.${sign(expiry.toString())}"
    }

    fun verify(token: String): Boolean {
        val parts = token.split('.', limit = TOKEN_PARTS)
        if (parts.size != TOKEN_PARTS) return false
        val expiry = parts[0].toLongOrNull() ?: return false
        return expiry > clock() &&
            MessageDigest.isEqual(parts[1].toByteArray(), sign(parts[0]).toByteArray())
    }

    private fun sign(data: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret + digest(password), "HmacSHA256"))
        return Base64
            .getUrlEncoder()
            .withoutPadding()
            .encodeToString(mac.doFinal(data.toByteArray()))
    }

    private fun digest(value: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
}
