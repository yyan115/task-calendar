package app.taskcalendar

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.widget.DueWidgetReceiver
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetShotTest {
    @Test
    fun capture() {
        reset()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        shell("appwidget grantbind --package ${context.packageName} --user 0")
        val today = LocalDate.now()
        runBlocking {
            container.repository.create(draft("Replace air filter", date = today.minusDays(3)))
            container.repository.create(draft("Water plants", date = today))
            container.repository.create(draft("Annual checkup with a long title to test", date = today.plusDays(40)))
        }
        lateinit var view: AppWidgetHostView
        instrumentation.runOnMainSync {
            val host = AppWidgetHost(context, 2)
            host.startListening()
            val manager = AppWidgetManager.getInstance(context)
            val id = host.allocateAppWidgetId()
            manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, DueWidgetReceiver::class.java))
            view = host.createView(context, id, manager.getAppWidgetInfo(id))
        }
        Thread.sleep(8_000)
        instrumentation.runOnMainSync {
            view.measure(
                View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(500, View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, 800, 500)
            val bitmap = Bitmap.createBitmap(800, 500, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val dir = File(checkNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")))
            File(dir, "widget.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
