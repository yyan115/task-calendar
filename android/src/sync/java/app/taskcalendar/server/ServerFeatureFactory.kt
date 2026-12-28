package app.taskcalendar.server

import android.content.Context
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.sync.SyncFeature

fun serverFeature(
    context: Context,
    database: AppDatabase,
): ServerFeature = SyncFeature(context, database)
