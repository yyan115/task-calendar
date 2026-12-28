package app.taskcalendar

import android.Manifest
import android.os.Build
import androidx.test.rule.GrantPermissionRule
import app.taskcalendar.sync.SyncFeature
import org.junit.rules.TestRule

/** The test server is on the local network, which Android 17 asks about. */
fun localNetworkPermission(): TestRule =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
        GrantPermissionRule.grant(Manifest.permission.ACCESS_LOCAL_NETWORK)
    } else {
        TestRule { base, _ -> base }
    }

/** The server support of the app under test. */
val syncFeature: SyncFeature get() = container.server as SyncFeature
