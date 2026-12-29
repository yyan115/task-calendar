package app.example

import android.content.Context

const val KEPT_MILLIS = 5_000L

class ListViewModel : ViewModel() {
    val uiState: StateFlow<Int> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEPT_MILLIS), 0)
}
