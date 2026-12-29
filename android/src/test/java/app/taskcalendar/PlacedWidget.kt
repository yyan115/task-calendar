package app.taskcalendar

import android.appwidget.AppWidgetHostView
import android.view.View
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import app.taskcalendar.widget.DueWidget
import kotlinx.coroutines.runBlocking

private val WidgetSize = DpSize(width = 360.dp, height = 480.dp)

/** The widget drawn anew for each look at it, as Robolectric has no widget host. */
class PlacedWidget {
    fun view(): View {
        val drawn = runBlocking { DueWidget().compose(context, size = WidgetSize) }
        // A list of the widget is only filled inside the view of a widget host.
        return drawn.apply(context, AppWidgetHostView(context))
    }

    fun remove() = Unit
}
