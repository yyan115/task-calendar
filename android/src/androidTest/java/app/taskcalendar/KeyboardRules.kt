package app.taskcalendar

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.EditText
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By

/** The least of a text field that must stay in sight, in dp. */
private const val FIELD_DP = 24

/** How long the dialog may take to come to rest above the keyboard. */
private const val SETTLE_MILLIS = 6_000L

/** Turns on the list of windows, which tells where the keyboard is. */
private fun automation() =
    InstrumentationRegistry.getInstrumentation().uiAutomation.also {
        it.serviceInfo =
            it.serviceInfo.apply {
                flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            }
    }

internal fun keyboardWindow() =
    automation().windows.find { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }

private fun buttonFault(
    label: String,
    keyboardTop: Int,
): String? {
    val bottom = device.findObject(By.text(label))?.visibleBounds?.bottom
    return when {
        bottom == null -> {
            "$label is out of sight while typing"
        }

        bottom > keyboardTop -> {
            "$label is under the keyboard (ends at $bottom, keyboard at $keyboardTop)"
        }

        else -> {
            null
        }
    }
}

/**
 * What is typed stays in sight too. Where the field is comes from the system, which knows where the
 * window of a dialog is once the keyboard has moved it. The position that Compose keeps for the
 * window can still be the one from before the move.
 */
private fun fieldFault(keyboardTop: Int): String? {
    val field =
        automation()
            .findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?.takeIf { it.refresh() && it.className == EditText::class.java.name }
            ?: return "no field has the focus while typing"
    val visible = Rect().also(field::getBoundsInScreen)
    val density = context.resources.displayMetrics.density
    return when {
        visible.bottom > keyboardTop -> {
            "the typed field is under the keyboard (ends ${visible.bottom}, keyboard $keyboardTop)"
        }

        visible.height() < FIELD_DP * density -> {
            "the typed field is out of sight (${visible.height()} px high)"
        }

        else -> {
            null
        }
    }
}

private fun coveredFaults(labels: List<String>): List<String> {
    val window = keyboardWindow() ?: return emptyList()
    val top = Rect().also(window::getBoundsInScreen).top
    return labels.mapNotNull { buttonFault(it, top) } + listOfNotNull(fieldFault(top))
}

/** The buttons of a dialog and the typed field stay above the keyboard. */
internal fun App.keyboardFaults(labels: List<String>): List<String> {
    waitForIdle()
    // The first start of the keyboard takes long on a slow machine.
    if (poll { keyboardWindow() } == null) return listOf("the keyboard did not open")
    // The dialog moves as the keyboard arrives, so what counts is where it comes to rest.
    val _ = poll(SETTLE_MILLIS) { true.takeIf { coveredFaults(labels).isEmpty() } }
    return coveredFaults(labels)
}
