// expect: UnsafeDynamicallyLoadedCode
package app.taskcalendar.faults

fun loadLibrary(path: String) = System.load(path)
