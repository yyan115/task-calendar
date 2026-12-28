package app.taskcalendar.sync

/** Why a sign in or sync failed. The screen turns it into text, and [code] is what is stored. */
sealed interface SyncError {
    val code: String

    data object AddressRequired : SyncError {
        override val code = "ADDRESS_REQUIRED"
    }

    data object Unreachable : SyncError {
        override val code = "UNREACHABLE"
    }

    data object InvalidAddress : SyncError {
        override val code = "INVALID_ADDRESS"
    }

    data object WrongServer : SyncError {
        override val code = "WRONG_SERVER"
    }

    data object InsecureAddress : SyncError {
        override val code = "INSECURE_ADDRESS"
    }

    data object WrongPassword : SyncError {
        override val code = "WRONG_PASSWORD"
    }

    data object TooManyAttempts : SyncError {
        override val code = "TOO_MANY_ATTEMPTS"
    }

    data class Server(
        val status: Int,
    ) : SyncError {
        override val code get() = "$SERVER_PREFIX$status"
    }

    data object InvalidResponse : SyncError {
        override val code = "INVALID_RESPONSE"
    }

    data object Failed : SyncError {
        override val code = "FAILED"
    }

    data object SignInRequired : SyncError {
        override val code = "SIGN_IN_REQUIRED"
    }

    companion object {
        private const val SERVER_PREFIX = "SERVER:"

        /** Null for text stored by an earlier version. */
        fun fromCode(code: String): SyncError? =
            when (code) {
                AddressRequired.code -> {
                    AddressRequired
                }

                Unreachable.code -> {
                    Unreachable
                }

                InvalidAddress.code -> {
                    InvalidAddress
                }

                WrongServer.code -> {
                    WrongServer
                }

                InsecureAddress.code -> {
                    InsecureAddress
                }

                WrongPassword.code -> {
                    WrongPassword
                }

                TooManyAttempts.code -> {
                    TooManyAttempts
                }

                InvalidResponse.code -> {
                    InvalidResponse
                }

                Failed.code -> {
                    Failed
                }

                SignInRequired.code -> {
                    SignInRequired
                }

                else -> {
                    code
                        .removePrefix(SERVER_PREFIX)
                        .takeIf { it != code }
                        ?.toIntOrNull()
                        ?.let(::Server)
                }
            }
    }
}
