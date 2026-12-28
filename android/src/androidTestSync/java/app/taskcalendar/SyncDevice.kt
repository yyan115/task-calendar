package app.taskcalendar

import app.taskcalendar.sync.SyncFeature

/** The server support of the app under test. */
val syncFeature: SyncFeature get() = container.server as SyncFeature
