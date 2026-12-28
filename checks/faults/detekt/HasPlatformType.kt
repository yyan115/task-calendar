// expect: HasPlatformType
package faults.detekt

class Platform {
    fun home() = System.getProperty("user.home")
}
