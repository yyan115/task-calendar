// expect: RETURN_VALUE_NOT_USED
package faults.compiler

fun answer(): Int = 42

fun ignore() {
    answer()
}
