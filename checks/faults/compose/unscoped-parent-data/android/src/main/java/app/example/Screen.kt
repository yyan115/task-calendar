package app.example

fun Modifier.weightOf(value: Int): Modifier = then(Weight(value))

class Weight(val value: Int) : ParentDataModifier
