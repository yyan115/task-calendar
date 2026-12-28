package app.taskcalendar.data

/** Whether the app follows the system setting or stays light or dark. */
enum class ThemeMode(
    val code: String,
) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/** The colours of the app. Dynamic takes them from the wallpaper. */
enum class Palette(
    val code: String,
) {
    NAVY("navy"),
    INDIGO("indigo"),
    FOREST("forest"),
    ROSE("rose"),
    GRAPHITE("graphite"),
    DYNAMIC("dynamic"),
    ;

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: NAVY
    }
}

/** How the app looks. Kept on each device. */
data class Appearance(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val palette: Palette = Palette.NAVY,
    /** A black background instead of dark grey, for the dark theme. */
    val pureBlack: Boolean = false,
)
