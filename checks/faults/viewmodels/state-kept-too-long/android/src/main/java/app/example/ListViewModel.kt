package app.example

const val KEPT_MILLIS = 60_000L

class ListViewModel : ViewModel() {
    val uiState: StateFlow<Int> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEPT_MILLIS), 0)
}
