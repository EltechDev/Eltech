package com.rozetka.model

enum class ColorConfig {
    DEFAULT,
    STANDARD,
    GREEN,
    BLUE,
    PURPLE,
    ORANGE
}

enum class ThemeConfig {
    SYSTEM,
    LIGHT,
    DARK;

    fun isDark(systemIsDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemIsDark
        LIGHT -> false
        DARK -> true
    }
}
