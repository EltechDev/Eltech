package com.rozetka.presentation.util

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.rozetka.model.ColorConfig
import com.rozetka.model.ThemeConfig

object ThemeObject {
    val showSplashScreen: MutableState<Boolean> = mutableStateOf(true)
    val DynamicColorState: MutableState<Boolean> = mutableStateOf(true)
    val StatusBarIconColor: MutableState<Boolean> = mutableStateOf(false)
    val NavBarType: MutableState<Boolean> = mutableStateOf(false)
    val DarkThemeState: MutableState<Int> = mutableIntStateOf(0)
    val ColorThemeState: MutableState<Int> = mutableIntStateOf(0)
    var bottomNavBarPaddingValue: Int = 80

    val themeConfig: ThemeConfig
        get() = when (DarkThemeState.value) {
            1 -> ThemeConfig.LIGHT
            2 -> ThemeConfig.DARK
            else -> ThemeConfig.SYSTEM
        }

    val colorConfig: ColorConfig
        get() {
            if (DynamicColorState.value) {
                return ColorConfig.DEFAULT
            }
            return when (ColorThemeState.value) {
                1 -> ColorConfig.GREEN
                2 -> ColorConfig.ORANGE
                3 -> ColorConfig.PURPLE
                else -> ColorConfig.STANDARD
            }
        }
}