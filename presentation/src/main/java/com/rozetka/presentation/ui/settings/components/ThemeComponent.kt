package com.rozetka.presentation.ui.settings.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rozetka.presentation.R
import com.rozetka.presentation.util.ThemeObject.DarkThemeState

@Composable
fun ThemeComponent(
    onCheckedChange_System: () -> Unit,
    onCheckedChange_Light: () -> Unit,
    onCheckedChange_Dark: () -> Unit,
) {
    Row(
        Modifier.padding(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = 16.dp
        ),
    ) {
        Box(Modifier.weight(1f)) {
            ThemeItem({
                DarkThemeState.value = 0
                onCheckedChange_System()
            }, stringResource(id = R.string.systemic), Icons.Rounded.Android, 0)
        }
        Spacer(modifier = Modifier.size(8.dp))
        Box(Modifier.weight(1f)) {
            ThemeItem(
                {
                    DarkThemeState.value = 1
                    onCheckedChange_Light()
                },
                stringResource(id = R.string.light),
                Icons.Rounded.LightMode,
                1
            )
        }
        Spacer(modifier = Modifier.size(8.dp))
        Box(Modifier.weight(1f)) {
            ThemeItem(
                {
                    DarkThemeState.value = 2
                    onCheckedChange_Dark()
                },
                stringResource(id = R.string.dark),
                Icons.Rounded.DarkMode,
                2
            )
        }
    }
}