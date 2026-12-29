// expect: standard:if-else-wrapping
fun choose(value: Boolean): Int {
    val chosen = if (value) { 1 } else 2
    return chosen
}
