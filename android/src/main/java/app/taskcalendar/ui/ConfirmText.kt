package app.taskcalendar.ui

import androidx.annotation.StringRes

/** The words of a question before something is thrown away. */
internal data class ConfirmText(
    @StringRes val title: Int,
    @StringRes val message: Int,
    @StringRes val confirm: Int,
    @StringRes val dismiss: Int,
)
