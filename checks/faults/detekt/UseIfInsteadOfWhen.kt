// expect: UseIfInsteadOfWhen
package faults.detekt

fun sign(value: Int) =
    when {
        value > 0 -> "plus"
        else -> "minus"
    }
