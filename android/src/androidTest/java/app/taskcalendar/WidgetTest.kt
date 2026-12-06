package app.taskcalendar

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.core.Action
import app.taskcalendar.widget.DueWidgetReceiver
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Places the real widget in a host, as a launcher does, and reads what it displays. */
@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var host: AppWidgetHost
    private lateinit var view: AppWidgetHostView

    @Before
    fun place() {
        reset()
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        instrumentation.runOnMainSync {
            host = AppWidgetHost(context, 1)
            host.startListening()
            val manager = AppWidgetManager.getInstance(context)
            val id = host.allocateAppWidgetId()
            val provider = ComponentName(context, DueWidgetReceiver::class.java)
            assertTrue("Widget could not be bound", manager.bindAppWidgetIdIfAllowed(id, provider))
            view = host.createView(context, id, manager.getAppWidgetInfo(id))
        }
    }

    @After
    fun remove() {
        instrumentation.runOnMainSync {
            host.stopListening()
            host.deleteHost()
        }
    }

    private fun texts(): List<String> {
        val found = mutableListOf<String>()
        fun collect(node: View) {
            if (node is TextView) found += node.text.toString()
            if (node is ViewGroup) (0 until node.childCount).forEach { collect(node.getChildAt(it)) }
        }
        instrumentation.runOnMainSync {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 900, 1200)
            collect(view)
        }
        return found
    }

    private fun awaitTexts(what: String, condition: (List<String>) -> Boolean) {
        var last = emptyList<String>()
        try {
            waitFor(what) { texts().also { last = it }.takeIf(condition) }
        } catch (error: IllegalStateException) {
            throw AssertionError("${error.message}. Widget shows $last")
        }
    }

    @Test
    fun showsOverdueAndUpcomingAndFollowsATick() {
        val today = LocalDate.now()
        val late = runBlocking {
            container.repository.create(draft("Late job", date = today.minusDays(1), repeat = null))
        }
        runBlocking { container.repository.create(draft("Next job", date = today.plusDays(3))) }

        awaitTexts("both entries") { "Late job" in it && "Next job" in it && "Overdue" in it }

        runBlocking { container.repository.record(late, today.minusDays(1), Action.DONE, today, "") }
        awaitTexts("the tick") { "Late job" !in it && "Overdue" !in it && "Next job" in it }
    }
}
