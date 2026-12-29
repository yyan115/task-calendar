package app.taskcalendar

import android.content.Context
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.sync.SavedPassword
import app.taskcalendar.sync.SavedPasswords
import app.taskcalendar.sync.SystemPasswords
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** A password manager that holds one password and notes what it is asked to keep. */
private class FakeSavedPasswords(
    private val held: SavedPassword,
) : SavedPasswords {
    val kept = mutableListOf<SavedPassword>()

    override suspend fun offer(context: Context): SavedPassword = held

    override suspend fun save(
        context: Context,
        saved: SavedPassword,
    ) {
        kept += saved
    }
}

/** The sign-in form works with the password managers of the phone. */
@RunWith(AndroidJUnit4::class)
class SyncSignInTest {
    @get:Rule
    val localNetwork = localNetworkPermission()

    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val arguments = InstrumentationRegistry.getArguments()
    private val url = requireNotNull(arguments.getString("serverUrl")) { "No serverUrl argument" }
    private val password = arguments.getString("serverPassword") ?: "test-password"
    private val passwords = FakeSavedPasswords(SavedPassword(url, password))

    @Before
    fun openTheServerPage() {
        syncFeature.savedPasswords = passwords
        app.openTab("SETTINGS")
        app.clickTag("settings-server")
        app.awaitTag("password")
    }

    @After
    fun restore() {
        syncFeature.savedPasswords = SystemPasswords()
    }

    @Test
    fun passwordFieldHasAnAutofillHint() {
        app
            .onNodeWithTag("password")
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.ContentType, ContentType.Password),
            )
    }

    @Test
    fun signInOffersSavedPasswords() {
        app.click("Use saved password")
        app.awaitText(url)
        app.onNodeWithTag("address").assertTextContains(url)
        app.click("Sign in")
        app.until { passwords.kept == listOf(SavedPassword(url, password)) }
    }
}
