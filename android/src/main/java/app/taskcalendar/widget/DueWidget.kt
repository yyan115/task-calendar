package app.taskcalendar.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.taskcalendar.app
import app.taskcalendar.core.dueList
import app.taskcalendar.data.CalendarData
import app.taskcalendar.ui.MainActivity
import app.taskcalendar.ui.shortDate
import java.time.LocalDate

data class WidgetRow(val entryId: String, val title: String, val label: String, val overdue: Boolean)

private const val MAX_ROWS = 12

/** Overdue entries first, then today and later ones. */
fun widgetRows(data: CalendarData, today: LocalDate): List<WidgetRow> {
    val due = dueList(data.entries, data.records, today)
    return (due.overdue + due.today + due.upcoming).take(MAX_ROWS).map {
        val label = when {
            it.date < today -> "Overdue"
            it.date == today -> "Today"
            else -> shortDate(it.date, today)
        }
        WidgetRow(it.entryId, it.title, label, it.date < today)
    }
}

class DueWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = context.app
        val initial = container.repository.snapshot()
        provideContent {
            // Collected here so a visible widget follows later changes.
            val data by container.repository.data.collectAsState(initial)
            val today by container.today.collectAsState()
            GlanceTheme { WidgetContent(widgetRows(data, today)) }
        }
    }
}

@Composable
private fun WidgetContent(rows: List<WidgetRow>) {
    val context = LocalContext.current
    Column(
        GlanceModifier.fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .padding(12.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
    ) {
        Text(
            "Due",
            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 15.sp, fontWeight = FontWeight.Bold),
        )
        if (rows.isEmpty()) {
            Text("No entries", style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant))
        }
        LazyColumn {
            items(rows) { row ->
                val open = Intent(context, MainActivity::class.java)
                    .setData(Uri.parse("taskcalendar://entry/${row.entryId}"))
                    .putExtra(MainActivity.EXTRA_ENTRY, row.entryId)
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp).clickable(actionStartActivity(open))) {
                    Text(
                        row.title,
                        modifier = GlanceModifier.defaultWeight(),
                        style = TextStyle(color = GlanceTheme.colors.onSurface),
                        maxLines = 1,
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        row.label,
                        style = TextStyle(
                            color = if (row.overdue) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

class DueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DueWidget()
}
