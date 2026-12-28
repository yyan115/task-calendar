// expect: UNNECESSARY_SAFE_CALL
package faults.compiler

fun length(text: String): Int? = text?.length
