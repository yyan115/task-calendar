package app.taskcalendar

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.widget.DueWidgetReceiver
import kotlin.test.assertTrue

/** The widget in a host of the system, as a launcher places it. */
class PlacedWidget {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private lateinit var host: AppWidgetHost
    private lateinit var placed: AppWidgetHostView

    init {
        val _ = shell("appwidget grantbind --package ${context.packageName} --user 0")
        instrumentation.runOnMainSync {
            host = AppWidgetHost(context, 1)
            host.startListening()
            val manager = AppWidgetManager.getInstance(context)
            val id = host.allocateAppWidgetId()
            val provider = ComponentName(context, DueWidgetReceiver::class.java)
            assertTrue(manager.bindAppWidgetIdIfAllowed(id, provider), "Widget could not be bound")
            placed = host.createView(context, id, manager.getAppWidgetInfo(id))
        }
    }

    fun view(): View = placed

    fun remove() {
        instrumentation.runOnMainSync {
            host.stopListening()
            host.deleteHost()
        }
    }
}
