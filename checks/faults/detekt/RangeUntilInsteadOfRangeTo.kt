// expect: RangeUntilInsteadOfRangeTo
package faults.detekt

fun count(size: Int): Int {
    var total = 0
    for (index in 0..size - 1) total += index
    return total
}
