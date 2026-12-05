package app.taskcalendar.sync

/** Why a sign in or sync failed. The screen turns it into text. */
sealed interface SyncError {
    data object AddressRequired : SyncError
    data object Unreachable : SyncError
    data object InvalidAddress : SyncError
    data object WrongServer : SyncError
    data object WrongPassword : SyncError
    data object TooManyAttempts : SyncError
    data class Server(val status: Int) : SyncError
    data object InvalidResponse : SyncError
    data object Failed : SyncError
    data object SignInRequired : SyncError

    /** The stored form. */
    val code: String
        get() = if (this is Server) "$SERVER_PREFIX$status" else names.first { it.second == this }.first

    companion object {
        private const val SERVER_PREFIX = "SERVER:"
        private val names = listOf(
            "ADDRESS_REQUIRED" to AddressRequired,
            "UNREACHABLE" to Unreachable,
            "INVALID_ADDRESS" to InvalidAddress,
            "WRONG_SERVER" to WrongServer,
            "WRONG_PASSWORD" to WrongPassword,
            "TOO_MANY_ATTEMPTS" to TooManyAttempts,
            "INVALID_RESPONSE" to InvalidResponse,
            "FAILED" to Failed,
            "SIGN_IN_REQUIRED" to SignInRequired,
        )

        /** Null for text stored by an earlier version. */
        fun fromCode(code: String): SyncError? =
            if (code.startsWith(SERVER_PREFIX)) {
                code.removePrefix(SERVER_PREFIX).toIntOrNull()?.let(::Server)
            } else {
                names.firstOrNull { it.first == code }?.second
            }
    }
}
