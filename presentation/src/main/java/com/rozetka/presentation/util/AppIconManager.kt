package com.rozetka.presentation.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.rozetka.presentation.R

enum class IconShape(val id: String, val titleRes: Int, val iconResId: Int) {
    CAP("cap", R.string.icon_default, R.drawable.square_academic_cap_2),
    BOOK("book", R.string.icon_book, R.drawable.book_app_icon),
    GROUP20("group20", R.string.icon_group20, R.drawable.group_20),
}

enum class IconBgColor(val id: String, val colorHex: Long) {
    PINK("pink", 0xFFE62147),
    BLUE("blue", 0xFF00639B),
    GREEN("green", 0xFF386A20),
    DARK("dark", 0xFF1C1B1F),
    PURPLE("purple", 0xFF6750A4)
}

enum class AppIconCombination(
    val shape: IconShape,
    val color: IconBgColor,
    val aliasName: String
) {
    CAP_PINK(IconShape.CAP, IconBgColor.PINK, "com.rozetka.epolitech.LauncherDefault"),
    CAP_BLUE(IconShape.CAP, IconBgColor.BLUE, "com.rozetka.epolitech.LauncherCapBlue"),
    CAP_GREEN(IconShape.CAP, IconBgColor.GREEN, "com.rozetka.epolitech.LauncherCapGreen"),
    CAP_DARK(IconShape.CAP, IconBgColor.DARK, "com.rozetka.epolitech.LauncherCapDark"),
    CAP_PURPLE(IconShape.CAP, IconBgColor.PURPLE, "com.rozetka.epolitech.LauncherCapPurple"),

    BOOK_PINK(IconShape.BOOK, IconBgColor.PINK, "com.rozetka.epolitech.LauncherBookPink"),
    BOOK_BLUE(IconShape.BOOK, IconBgColor.BLUE, "com.rozetka.epolitech.LauncherBookBlue"),
    BOOK_GREEN(IconShape.BOOK, IconBgColor.GREEN, "com.rozetka.epolitech.LauncherBookGreen"),
    BOOK_DARK(IconShape.BOOK, IconBgColor.DARK, "com.rozetka.epolitech.LauncherBookDark"),
    BOOK_PURPLE(IconShape.BOOK, IconBgColor.PURPLE, "com.rozetka.epolitech.LauncherBookPurple"),

    GROUP20_PINK(IconShape.GROUP20, IconBgColor.PINK, "com.rozetka.epolitech.LauncherGroup20Pink"),
    GROUP20_BLUE(IconShape.GROUP20, IconBgColor.BLUE, "com.rozetka.epolitech.LauncherGroup20Blue"),
    GROUP20_GREEN(IconShape.GROUP20, IconBgColor.GREEN, "com.rozetka.epolitech.LauncherGroup20Green"),
    GROUP20_DARK(IconShape.GROUP20, IconBgColor.DARK, "com.rozetka.epolitech.LauncherGroup20Dark"),
    GROUP20_PURPLE(IconShape.GROUP20, IconBgColor.PURPLE, "com.rozetka.epolitech.LauncherGroup20Purple"),
}

object AppIconManager {

    fun setIconCombination(context: Context, shape: IconShape, color: IconBgColor) {
        val targetCombo = AppIconCombination.entries.firstOrNull { it.shape == shape && it.color == color }
            ?: AppIconCombination.CAP_PINK

        val pm = context.packageManager
        val packageName = context.packageName

        AppIconCombination.entries.forEach { combo ->
            val alias = ComponentName(packageName, combo.aliasName)
            val state = if (combo == targetCombo) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            try {
                pm.setComponentEnabledSetting(
                    alias,
                    state,
                    PackageManager.DONT_KILL_APP
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getCurrentCombination(context: Context): AppIconCombination {
        val pm = context.packageManager
        val packageName = context.packageName

        // FIX: Ensure MainActivity is ALWAYS enabled. In previous versions it was accidentally
        // disabled which breaks widgets and deep links.
        try {
            pm.setComponentEnabledSetting(
                ComponentName(packageName, "com.rozetka.epolitech.MainActivity"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        } catch (e: Exception) {}

        return AppIconCombination.entries.firstOrNull { combo ->
            try {
                val alias = ComponentName(packageName, combo.aliasName)
                val state = pm.getComponentEnabledSetting(alias)
                state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } catch (_: Exception) {
                false
            }
        } ?: AppIconCombination.CAP_PINK
    }
}