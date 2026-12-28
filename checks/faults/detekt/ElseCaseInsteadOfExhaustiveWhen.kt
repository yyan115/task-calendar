// expect: ElseCaseInsteadOfExhaustiveWhen
package faults.detekt

enum class Side { LEFT, RIGHT }

fun name(side: Side): String =
    when (side) {
        Side.LEFT -> "left"
        else -> "right"
    }
