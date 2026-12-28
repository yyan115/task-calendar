package app.taskcalendar.server

import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val TOKEN_LIFETIME_MS = 365L * 24 * 60 * 60 * 1000
private const val FAILURE_WINDOW_MS = 5L * 60 * 1000
private const val MAX_FAILURES = 10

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
        if (clock() - entry.since > FAILURE_WINDOW_MS) {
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
        val expiry = clock() + TOKEN_LIFETIME_MS
        return "$expiry.${sign(expiry.toString())}"
    }

    fun verify(token: String): Boolean {
        val parts = token.split('.', limit = 2)
        if (parts.size != 2) return false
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
