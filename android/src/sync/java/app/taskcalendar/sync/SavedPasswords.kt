package app.taskcalendar.sync

import android.annotation.SuppressLint
import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException

/** A server address and its password, as the phone keeps them. */
data class SavedPassword(
    val address: String,
    val password: String,
)

/** The passwords that the person lets the phone keep. */
interface SavedPasswords {
    /** The one that the person chooses now, or null without a choice. */
    suspend fun offer(context: Context): SavedPassword?

    /** Asks to keep the password that signed in. */
    suspend fun save(
        context: Context,
        saved: SavedPassword,
    )
}

/** The two calls of Android's Credential Manager that the app makes. */
interface Credentials {
    suspend fun get(
        context: Context,
        request: GetCredentialRequest,
    ): GetCredentialResponse

    suspend fun create(
        context: Context,
        request: CreatePasswordRequest,
    )
}

/** Credential Manager itself. */
object DeviceCredentials : Credentials {
    // NoCredentialException is a GetCredentialException, which the one caller handles.
    @SuppressLint("CredentialManagerMisuse")
    override suspend fun get(
        context: Context,
        request: GetCredentialRequest,
    ): GetCredentialResponse = CredentialManager.create(context).getCredential(context, request)

    override suspend fun create(
        context: Context,
        request: CreatePasswordRequest,
    ) {
        val _ = CredentialManager.create(context).createCredential(context, request)
    }
}

/** The password managers of the phone. */
class SystemPasswords(
    private val credentials: Credentials = DeviceCredentials,
) : SavedPasswords {
    override suspend fun offer(context: Context): SavedPassword? =
        try {
            // Without a saved password nothing is shown, so the form is not covered for no reason.
            val request =
                GetCredentialRequest(
                    listOf(GetPasswordOption()),
                    preferImmediatelyAvailableCredentials = true,
                )
            val answer = credentials.get(context, request)
            (answer.credential as? PasswordCredential)?.let { SavedPassword(it.id, it.password) }
        } catch (_: GetCredentialException) {
            // Nothing is saved for this app, or the person closed the question.
            null
        }

    override suspend fun save(
        context: Context,
        saved: SavedPassword,
    ) {
        try {
            credentials.create(context, CreatePasswordRequest(saved.address, saved.password))
        } catch (_: CreateCredentialException) {
            // The person refused, or no password manager is set up.
        }
    }
}
