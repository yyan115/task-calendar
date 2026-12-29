package app.example

class MainActivity : ComponentActivity() {
    fun show() = NavDisplay(stack)

    override fun onResume() = Unit
}
