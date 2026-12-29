// expect: ClassOrdering
package faults.detekt

class Disordered {
    fun first() = second

    private val second = 2
}
