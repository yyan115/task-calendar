package app.example

@Composable
fun Field(value: MutableState<String>) {
    Text(value.value)
}
