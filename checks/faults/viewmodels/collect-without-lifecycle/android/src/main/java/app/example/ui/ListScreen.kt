package app.example

@Composable
fun ListScreen(model: ListViewModel) {
    val state by model.uiState.collectAsState()
}
