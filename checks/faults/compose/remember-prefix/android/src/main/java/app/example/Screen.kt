package app.example

@Composable
fun counter(): MutableState<Int> = remember { mutableStateOf(0) }
