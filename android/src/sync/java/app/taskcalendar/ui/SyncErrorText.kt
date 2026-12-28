package app.taskcalendar.ui

import android.content.res.Resources
import app.taskcalendar.R
import app.taskcalendar.sync.SyncError

fun syncErrorText(
    resources: Resources,
    error: SyncError,
): String =
    when (error) {
        SyncError.AddressRequired -> resources.getString(R.string.sync_address_required)
        SyncError.Unreachable -> resources.getString(R.string.sync_unreachable)
        SyncError.InvalidAddress -> resources.getString(R.string.sync_invalid_address)
        SyncError.WrongServer -> resources.getString(R.string.sync_wrong_server)
        SyncError.InsecureAddress -> resources.getString(R.string.sync_insecure_address)
        SyncError.WrongPassword -> resources.getString(R.string.sync_wrong_password)
        SyncError.TooManyAttempts -> resources.getString(R.string.sync_too_many_attempts)
        is SyncError.Server -> resources.getString(R.string.sync_server_error, error.status)
        SyncError.InvalidResponse -> resources.getString(R.string.sync_invalid_response)
        SyncError.Failed -> resources.getString(R.string.sync_failed)
        SyncError.SignInRequired -> resources.getString(R.string.sync_sign_in_required)
    }
