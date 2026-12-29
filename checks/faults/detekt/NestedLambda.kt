// expect: NoNameShadowing
package faults.detekt

fun nested(rows: List<List<Int>>) = rows.map { it.map { it + 1 } }
