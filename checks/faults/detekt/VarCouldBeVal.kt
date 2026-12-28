// expect: VarCouldBeVal
package faults.detekt

fun constant(): Int {
    var value = 1
    return value
}
