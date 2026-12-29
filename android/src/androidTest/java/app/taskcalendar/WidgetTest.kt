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
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.core.Action
import app.taskcalendar.widget.DueWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import kotlin.test.assertTrue

/** The size of a widget three cells wide and two high, and of one with room for every entry. */
private const val WIDTH_PX = 900
private const val HEIGHT_PX = 420
private const val TALL_PX = 1200

/** Far more views than the widget holds. */
private const val MOST_VIEWS = 1_000

/** Places the real widget in a host, as a launcher does, and reads what it displays. */
@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var host: AppWidgetHost
    private lateinit var view: AppWidgetHostView

    @Before
    fun place() {
        reset()
        val _ = shell("appwidget grantbind --package ${context.packageName} --user 0")
        instrumentation.runOnMainSync {
            host = AppWidgetHost(context, 1)
            host.startListening()
            val manager = AppWidgetManager.getInstance(context)
            val id = host.allocateAppWidgetId()
            val provider = ComponentName(context, DueWidgetReceiver::class.java)
            assertTrue(manager.bindAppWidgetIdIfAllowed(id, provider), "Widget could not be bound")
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

        fun collect(root: View) {
            val open = mutableListOf(root)
            var next = 0
            // Each view is added once, by its only parent.
            for (_ in 0 until MOST_VIEWS) {
                if (next == open.size) break
                val node = open[next++]
                if (node is TextView) found += node.text.toString()
                if (node is ViewGroup) open.addAll((0 until node.childCount).map(node::getChildAt))
            }
        }
        instrumentation.runOnMainSync {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(TALL_PX, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, WIDTH_PX, TALL_PX)
            collect(view)
        }
        return found
    }

    /** Keeps a picture of the widget for the runs that collect them. */
    private fun saveIfAsked() {
        if (InstrumentationRegistry.getArguments().getString("screenshots") == "true") save()
    }

    /** For the README: the widget as the host draws it. */
    private fun save() {
        val bitmap = createBitmap(WIDTH_PX, HEIGHT_PX)
        instrumentation.runOnMainSync {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(HEIGHT_PX, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, WIDTH_PX, HEIGHT_PX)
            view.draw(Canvas(bitmap))
        }
        val folder = File(context.filesDir, "screens").apply { mkdirs() }
        File(folder, "widget.png").outputStream().use {
            val _ = bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
        }
    }

    private fun awaitTexts(
        what: String,
        condition: (List<String>) -> Boolean,
    ) {
        var last = emptyList<String>()
        try {
            val _ = waitFor(what) { texts().also { last = it }.takeIf(condition) }
        } catch (error: IllegalStateException) {
            throw AssertionError("${error.message.orEmpty()}. Widget shows $last", error)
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
        val nextWeek = today.plusDays(6)
        runBlocking { container.repository.create(draft("Back up laptop", date = nextWeek)) }

        awaitTexts("all entries") {
            "Replace air filter" in it && "Recycling" in it && "Back up laptop" in it &&
                "Overdue" in it
        }
        saveIfAsked()

        runBlocking {
            container.repository.record(late, today.minusDays(1), Action.DONE, today, "")
        }
        awaitTexts("the tick") {
            "Replace air filter" !in it && "Overdue" !in it && "Back up laptop" in it
        }
    }
}
