package app.taskcalendar

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.Credential
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.sync.Credentials
import app.taskcalendar.sync.SavedPassword
import app.taskcalendar.sync.SystemPasswords
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The page of the server, on Android 17 and on a phone without a password manager. The permission
 * for the local network is named in the test of Android 17 only.
 */
@RunWith(AndroidJUnit4::class)
@SuppressLint("InlinedApi")
class ServerPageTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private fun openPage() {
        app.openTab("SETTINGS")
        app.clickTag("settings-server")
        app.awaitTag("password")
    }

    private fun answerPermission() {
        app.waitForIdle()
        app.activityRule.scenario.onActivity { activity ->
            val asked = assertNotNull(shadowOf(activity).lastRequestedPermission)
            assertEquals(
                Manifest.permission.ACCESS_LOCAL_NETWORK,
                asked.requestedPermissions.single(),
            )
            // Deprecated for apps, and the way a test answers a permission question.
            @Suppress("DEPRECATION")
            activity.onRequestPermissionsResult(
                asked.requestCode,
                asked.requestedPermissions,
                intArrayOf(PackageManager.PERMISSION_DENIED),
            )
        }
    }

    @Test
    @Config(sdk = [37])
    fun android17AsksAboutTheLocalNetworkAndSignsInWithEitherAnswer() {
        shadowOf(app.activity.application).denyPermissions(Manifest.permission.ACCESS_LOCAL_NETWORK)
        openPage()
        app.onNodeWithTag("address").performTextInput(testServerUrl)
        app.onNodeWithTag("password").performTextInput(testServerPassword)
        app.click("Sign in")
        answerPermission()
        app.awaitText("Sync now")
        app.click("Sync now")
        answerPermission()
        app.until { syncFeature.settings.status.value.lastSync > 0 }
        app.click("Sign out")
        app.awaitTag("password")
    }

    @Test
    fun aWrongPasswordIsSaidUnderTheForm() {
        openPage()
        app.onNodeWithTag("address").performTextInput(testServerUrl)
        app.onNodeWithTag("password").performTextInput("not the password")
        app.click("Sign in")
        app.awaitText(context.getString(R.string.sync_wrong_password))
        assertTrue(!syncFeature.settings.status.value.signedIn)
    }

    /** Android 12 without Google services, where Credential Manager has nothing behind it. */
    @Test
    @Config(sdk = [31])
    fun aPhoneWithoutAPasswordManagerOffersAndKeepsNothing() {
        val passwords = SystemPasswords()
        val offered = runBlocking { passwords.offer(app.activity) }
        runBlocking {
            passwords.save(app.activity, SavedPassword(testServerUrl, testServerPassword))
        }
        assertEquals(null, offered)
    }

    @Test
    @Config(sdk = [37])
    fun anAllowedLocalNetworkIsNotAskedAboutAgain() {
        shadowOf(app.activity.application)
            .grantPermissions(Manifest.permission.ACCESS_LOCAL_NETWORK)
        openPage()
        app.onNodeWithTag("address").performTextInput(testServerUrl)
        app.onNodeWithTag("password").performTextInput(testServerPassword)
        app.click("Sign in")
        app.awaitText("Sync now")
        app.activityRule.scenario.onActivity {
            assertEquals(null, shadowOf(it).lastRequestedPermission)
        }
    }

    @Test
    fun aClosedQuestionLeavesTheFormAsItWas() {
        syncFeature.savedPasswords = SystemPasswords(FakeCredentials(null))
        openPage()
        app.click("Use saved password")
        app.waitForIdle()
        app.onNodeWithTag("address").assertTextEquals("Address", "")
        syncFeature.savedPasswords = SystemPasswords()
    }

    @Test
    fun theChosenPasswordIsOffered() {
        val held = PasswordCredential(testServerUrl, testServerPassword)
        val offered = runBlocking { SystemPasswords(FakeCredentials(held)).offer(app.activity) }
        assertEquals(SavedPassword(testServerUrl, testServerPassword), offered)
    }

    @Test
    fun anotherKindOfCredentialIsNotAPassword() {
        val held = CustomCredential("app.taskcalendar.OTHER", Bundle())
        val offered = runBlocking { SystemPasswords(FakeCredentials(held)).offer(app.activity) }
        assertEquals(null, offered)
    }

    @Test
    fun aSignInIsHandedToThePasswordManager() {
        val credentials = FakeCredentials(null)
        val saved = SavedPassword(testServerUrl, testServerPassword)
        runBlocking { SystemPasswords(credentials).save(app.activity, saved) }
        assertEquals(listOf(testServerUrl), credentials.saved.map { it.id })
    }
}

/** A Credential Manager that holds one credential and notes what it is given. */
private class FakeCredentials(
    private val held: Credential?,
) : Credentials {
    val saved = mutableListOf<CreatePasswordRequest>()

    override suspend fun get(
        context: Context,
        request: GetCredentialRequest,
    ) = GetCredentialResponse(held ?: throw GetCredentialCancellationException())

    override suspend fun create(
        context: Context,
        request: CreatePasswordRequest,
    ) {
        saved += request
    }
}
