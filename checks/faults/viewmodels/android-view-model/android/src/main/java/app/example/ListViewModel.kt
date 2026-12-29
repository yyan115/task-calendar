package app.example

const val KEPT_MILLIS = 5_000L

class ListViewModel : AndroidViewModel(app) {
    val uiState: StateFlow<Int> =
        source.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEPT_MILLIS), 0)
}
