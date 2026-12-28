package app.taskcalendar

import android.Manifest
import android.os.Build
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import app.taskcalendar.ui.MainActivity
import app.taskcalendar.ui.calendarTitles
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import java.time.LocalDate
import java.time.YearMonth

typealias App = AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>

/** Android 13 added the permission. Earlier versions allow notifications. */
fun notificationPermission(): TestRule =
    if (Build.VERSION.SDK_INT >= 33) {
        GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        TestRule { base, _ -> base }
    }

/** Notifications allowed, no data, then the app. */
fun appRules(
    app: App,
    onboarded: Boolean = true,
): TestRule =
    RuleChain
        .outerRule(notificationPermission())
        .around(
            object : ExternalResource() {
                override fun before() = reset(onboarded)
            },
        ).around(app)

fun createApp(): App = createAndroidComposeRule<MainActivity>()

fun data() = runBlocking { container.repository.snapshot() }

val device: UiDevice get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

@OptIn(ExperimentalTestApi::class)
fun App.await(matcher: SemanticsMatcher) = waitUntilAtLeastOneExists(matcher, 10_000)

fun App.awaitTag(tag: String) = await(hasTestTag(tag))

fun App.awaitText(text: String) = await(hasText(text))

/**
 * Waits until a node stays where it is. A window that opens, a keyboard that slides in and system
 * bars that arrive late all move the content, and a tap at the old place would miss the target.
 */
fun App.awaitStill(target: SemanticsNodeInteraction): SemanticsNodeInteraction {
    var last: Pair<Offset, IntSize>? = null
    var samples = 0
    val deadline = SystemClock.uptimeMillis() + 5_000
    while (samples < STILL_SAMPLES && SystemClock.uptimeMillis() < deadline) {
        waitForIdle()
        val node = target.fetchSemanticsNode()
        val now = node.layoutInfo.coordinates.positionOnScreen() to node.size
        samples = if (now == last) samples + 1 else 0
        last = now
        SystemClock.sleep(STILL_INTERVAL_MILLIS)
    }
    return target
}

private const val STILL_SAMPLES = 3
private const val STILL_INTERVAL_MILLIS = 50L

/** The clicks wait for their target, which may follow the first load of the data. */
fun App.click(text: String): SemanticsNodeInteraction {
    awaitText(text)
    return awaitStill(onNodeWithText(text)).performClick()
}

fun App.clickTag(tag: String): SemanticsNodeInteraction {
    awaitTag(tag)
    return awaitStill(onNodeWithTag(tag)).performClick()
}

fun App.clickDescription(description: String): SemanticsNodeInteraction {
    await(hasContentDescription(description))
    return awaitStill(onNodeWithContentDescription(description)).performClick()
}

fun App.back() {
    device.pressBack()
    waitForIdle()
}

/** Waits for a movement that the test framework does not track, such as a keyboard opening. */
fun App.settle() {
    waitForIdle()
    device.waitForIdle()
    SystemClock.sleep(1_000)
    waitForIdle()
}

fun App.openTab(name: String) = clickTag("tab-$name")

/** The header of the calendar shows the longest title that fits, so any of them may be on screen. */
fun App.assertTitle(
    first: LocalDate,
    last: LocalDate = first,
) {
    val titles = calendarTitles(first, last).map { hasText(it) }
    onNodeWithTag("month-title").assert(titles.reduce { any, next -> any or next })
}

fun App.assertTitle(month: YearMonth) = assertTitle(month.atDay(1), month.atEndOfMonth())

/** Opens the list of a day from the month view, changing month when needed. */
fun App.openDay(date: LocalDate) {
    awaitTag("month-title")
    awaitTag("day-$date")
    // On a short screen the month scrolls, and its last weeks start out of sight.
    val inScroll = hasTestTag("day-$date") and hasAnyAncestor(hasScrollAction())
    if (onAllNodes(inScroll).fetchSemanticsNodes().isNotEmpty()) {
        onNodeWithTag("day-$date").performScrollTo()
    }
    clickTag("day-$date")
    awaitTag("day-list")
}

/** Closes the list of a day. Wide screens show it beside the month, with nothing to close. */
fun App.closeDay() {
    if (onAllNodesWithTag("day-sheet").fetchSemanticsNodes().isNotEmpty()) back()
}

/** Fills the new entry form that is open and saves it. */
fun App.fillAndSave(
    title: String,
    type: String = "Task",
    repeat: String? = null,
) {
    awaitTag("title")
    onNodeWithTag("title").performTextInput(title)
    click(type)
    if (repeat != null) {
        onNodeWithTag("repeat").performScrollTo().performClick()
        click(repeat)
        click("OK")
    }
    click("Save")
    // Saving finishes after the editor closes.
    waitUntil(10_000) { data().entries.any { it.title == title } }
}

fun App.add(
    title: String,
    type: String = "Task",
    repeat: String? = null,
) {
    await(hasContentDescription("Add"))
    clickDescription("Add")
    fillAndSave(title, type, repeat)
}
