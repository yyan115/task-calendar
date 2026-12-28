package app.taskcalendar

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The version without server support cannot use the network and does not offer a server. */
@RunWith(AndroidJUnit4::class)
class StandaloneTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    @Test
    fun theAppDoesNotAskForTheNetwork() {
        val info =
            context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse(Manifest.permission.INTERNET in info.requestedPermissions.orEmpty())
    }

    @Test
    fun settingsHaveNoServerEntry() {
        assertNull(container.server.page)
        app.openTab("SETTINGS")
        app.awaitTag("settings-about")
        app.onAllNodesWithTag("settings-server").assertCountEquals(0)
    }
}
