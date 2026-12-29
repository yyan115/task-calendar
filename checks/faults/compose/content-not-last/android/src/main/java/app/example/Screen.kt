package app.example

@Composable
fun Panel(
    content: @Composable () -> Unit,
    title: String,
) = content()
