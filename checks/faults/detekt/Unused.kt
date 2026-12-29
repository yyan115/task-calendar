// expect: UnusedParameter
package faults.detekt

class Later {
    private fun now(forLater: Int) = 1

    fun used(): Int = now(1)
}
