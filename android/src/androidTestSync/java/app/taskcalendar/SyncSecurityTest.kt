package app.taskcalendar

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.sync.SyncError
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetSocketAddress
import java.net.Socket

/** A server on the host of the emulator with a certificate that no authority signed. */
private const val SELF_SIGNED_HOST = "10.0.2.2"
private const val SELF_SIGNED_PORT = 8443
private const val CONNECT_MILLIS = 10_000

/** Signing in to the server keeps the password and the connection safe. */
@RunWith(AndroidJUnit4::class)
class SyncSecurityTest {
    @get:Rule
    val localNetwork = localNetworkPermission()

    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val arguments = InstrumentationRegistry.getArguments()
    private val url = requireNotNull(arguments.getString("serverUrl")) { "No serverUrl argument" }
    private val password = arguments.getString("serverPassword") ?: "test-password"

    @Test
    fun signInUsesTheServerToken() {
        assertEquals(null, runBlocking { syncFeature.client.signIn(url, password) })
        assertNotNull(syncFeature.settings.token)
        val stored = context.getSharedPreferences("settings", Context.MODE_PRIVATE).all
        assertFalse(stored.values.any { password in it?.toString().orEmpty() })
    }

    @Test
    fun thePasswordIsMaskedAndHidden() {
        app.openTab("SETTINGS")
        app.clickTag("settings-server")
        app.awaitTag("password")
        app
            .onNodeWithTag("password")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
    }

    @Test
    fun invalidCertificatesAreRefused() {
        // The server answers, so a failure to sign in comes from its certificate.
        Socket().use {
            it.connect(InetSocketAddress(SELF_SIGNED_HOST, SELF_SIGNED_PORT), CONNECT_MILLIS)
            assertTrue(it.isConnected)
        }
        val address = "https://$SELF_SIGNED_HOST:$SELF_SIGNED_PORT"
        val error = runBlocking { syncFeature.client.signIn(address, password) }
        assertEquals(SyncError.Unreachable, error)
    }
}
