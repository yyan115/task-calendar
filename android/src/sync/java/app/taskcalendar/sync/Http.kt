package app.taskcalendar.sync

import app.taskcalendar.core.HttpResult
import app.taskcalendar.core.postJson
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sends JSON and returns the answer, whatever its status. */
internal suspend fun post(
    url: String,
    token: String?,
    body: String,
    io: CoroutineDispatcher = Dispatchers.IO,
): HttpResult = withContext(io) { postJson(url, token, body) }
