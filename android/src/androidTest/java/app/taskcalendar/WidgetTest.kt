package app.taskcalendar

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.core.Action
import app.taskcalendar.widget.DueWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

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
            if (node is ViewGroup) {
                (0 until node.childCount).forEach {
                    collect(node.getChildAt(it))
                }
            }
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

    /** For the README: the widget as the host draws it. */
    private fun save() {
        instrumentation.runOnMainSync {
            // The size of a widget three cells wide and two high.
            view.measure(
                View.MeasureSpec.makeMeasureSpec(900, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(420, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 900, 420)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val folder = File(context.filesDir, "screens").apply { mkdirs() }
            File(folder, "widget.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    private fun awaitTexts(
        what: String,
        condition: (List<String>) -> Boolean,
    ) {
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
        val late =
            runBlocking {
                container.repository
                    .create(draft("Replace air filter", date = today.minusDays(1), repeat = null))
            }
        runBlocking { container.repository.create(draft("Recycling", date = today.plusDays(1))) }
        runBlocking {
            container.repository.create(draft("Back up laptop", date = today.plusDays(6)))
        }

        awaitTexts("all entries") {
            "Replace air filter" in it && "Recycling" in it && "Back up laptop" in it &&
                "Overdue" in it
        }
        if (InstrumentationRegistry.getArguments().getString("screenshots") == "true") save()

        runBlocking {
            container.repository.record(late, today.minusDays(1), Action.DONE, today, "")
        }
        awaitTexts("the tick") {
            "Replace air filter" !in it && "Overdue" !in it && "Back up laptop" in it
        }
    }
}
