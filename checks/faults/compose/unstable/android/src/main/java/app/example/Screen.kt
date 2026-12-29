package app.example

@Stable
class Count {
    var value = 0

    override fun equals(other: Any?) = other is Count && other.value == value
}
