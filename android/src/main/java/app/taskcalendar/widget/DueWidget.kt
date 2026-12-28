package app.taskcalendar.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import app.taskcalendar.R
import app.taskcalendar.app
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.dueList
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.CalendarData
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.MainActivity
import app.taskcalendar.ui.shortDate
import app.taskcalendar.ui.theme.colorSchemeFor
import java.time.LocalDate

data class WidgetRow(
    val entryId: String,
    val title: String,
    val label: String,
    val overdue: Boolean,
    val type: EntryType,
)

private const val MAX_ROWS = 12

/** Overdue items first, then today and later ones. */
fun widgetRows(
    context: Context,
    data: CalendarData,
    today: LocalDate,
): List<WidgetRow> {
    val due = dueList(data.entries, data.records, today)
    return (due.overdue + due.today + due.upcoming).take(MAX_ROWS).map {
        val label =
            when {
                it.date < today -> context.getString(R.string.overdue)
                it.date == today -> context.getString(R.string.today)
                else -> shortDate(it.date, today)
            }
        WidgetRow(it.entryId, it.title, label, it.date < today, it.type)
    }
}

/** The widget uses the colours of the app: the chosen palette, light or dark as the app is set. */
internal fun widgetColors(
    context: Context,
    appearance: Appearance,
): ColorProviders {
    val light = colorSchemeFor(appearance, false, context)
    val dark = colorSchemeFor(appearance, true, context)
    return when (appearance.mode) {
        ThemeMode.LIGHT -> ColorProviders(light = light, dark = light)
        ThemeMode.DARK -> ColorProviders(light = dark, dark = dark)
        ThemeMode.SYSTEM -> ColorProviders(light = light, dark = dark)
    }
}

class DueWidget : GlanceAppWidget() {
    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val container = context.app
        val initial = container.repository.snapshot()
        provideContent {
            // Collected here so a visible widget follows later changes.
            val data by container.repository.data.collectAsState(initial)
            val today by container.today.collectAsState()
            val appearance by container.settings.appearance.collectAsState()
            GlanceTheme(colors = widgetColors(context, appearance)) {
                WidgetContent(widgetRows(LocalContext.current, data, today))
            }
        }
    }
}

@Composable
internal fun WidgetContent(rows: List<WidgetRow>) {
    val context = LocalContext.current
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
    ) {
        Text(
            context.getString(R.string.widget_name),
            style =
                TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                ),
            modifier = GlanceModifier.padding(bottom = 6.dp),
        )
        if (rows.isEmpty()) {
            Text(
                context.getString(R.string.nothing_scheduled),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
            )
        }
        LazyColumn {
            items(rows) { row -> Line(row) }
        }
    }
}

@Composable
private fun Line(row: WidgetRow) {
    val context = LocalContext.current
    val open =
        Intent(context, MainActivity::class.java)
            .setData("taskcalendar://entry/${row.entryId}".toUri())
            .putExtra(MainActivity.EXTRA_ENTRY, row.entryId)
    val dot =
        when {
            row.overdue -> GlanceTheme.colors.error
            row.type == EntryType.EVENT -> GlanceTheme.colors.tertiary
            else -> GlanceTheme.colors.primary
        }
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(actionStartActivity(open)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(dot)) {}
        Spacer(GlanceModifier.width(10.dp))
        Text(
            row.title,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
            maxLines = 1,
        )
        Spacer(GlanceModifier.width(8.dp))
        Text(
            row.label,
            style =
                TextStyle(
                    color =
                        if (row.overdue) {
                            GlanceTheme.colors.error
                        } else {
                            GlanceTheme.colors.onSurfaceVariant
                        },
                    fontSize = 12.sp,
                ),
            maxLines = 1,
        )
    }
}

class DueWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DueWidget()
}
