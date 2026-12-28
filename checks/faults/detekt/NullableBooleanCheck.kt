// expect: NullableBooleanCheck
package faults.detekt

fun known(value: Boolean?): Int = if (value ?: false) 1 else 0
