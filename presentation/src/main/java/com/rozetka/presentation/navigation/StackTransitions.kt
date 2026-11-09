package com.rozetka.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

private const val PUSH_DURATION = 280
private const val POP_DURATION = 160
private const val PARALLAX_FRACTION = 0.25f

fun stackEnterTransition(): EnterTransition = slideInHorizontally(
    animationSpec = tween(PUSH_DURATION, easing = FastOutSlowInEasing),
    initialOffsetX = { it }
)

fun stackExitTransition(): ExitTransition = slideOutHorizontally(
    animationSpec = tween(PUSH_DURATION, easing = FastOutSlowInEasing),
    targetOffsetX = { -(it * PARALLAX_FRACTION).toInt() }
)

fun stackPopEnterTransition(): EnterTransition = slideInHorizontally(
    animationSpec = tween(POP_DURATION, easing = LinearOutSlowInEasing),
    initialOffsetX = { -(it * PARALLAX_FRACTION).toInt() }
)

fun stackPopExitTransition(): ExitTransition = slideOutHorizontally(
    animationSpec = tween(POP_DURATION, easing = LinearOutSlowInEasing),
    targetOffsetX = { it }
)
