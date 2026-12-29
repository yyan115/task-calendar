package app.taskcalendar.sync

import android.content.Context
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException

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

/** The password managers of the phone, through Android's Credential Manager. */
class SystemPasswords : SavedPasswords {
    override suspend fun offer(context: Context): SavedPassword? =
        try {
            // Without a saved password nothing is shown, so the form is not covered for no reason.
            val request =
                GetCredentialRequest(
                    listOf(GetPasswordOption()),
                    preferImmediatelyAvailableCredentials = true,
                )
            val answer = CredentialManager.create(context).getCredential(context, request)
            (answer.credential as? PasswordCredential)?.let { SavedPassword(it.id, it.password) }
        } catch (_: NoCredentialException) {
            // Nothing is saved for this app.
            null
        } catch (_: GetCredentialException) {
            // The person closed the question.
            null
        }

    override suspend fun save(
        context: Context,
        saved: SavedPassword,
    ) {
        try {
            val request = CreatePasswordRequest(saved.address, saved.password)
            val _ = CredentialManager.create(context).createCredential(context, request)
        } catch (_: CreateCredentialException) {
            // The person refused, or no password manager is set up.
        }
    }
}
