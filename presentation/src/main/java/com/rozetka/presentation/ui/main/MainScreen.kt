package com.rozetka.presentation.ui.main

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import android.net.Uri
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rozetka.domain.util.StringObject
import com.rozetka.presentation.navigation.AppNavHost
import com.rozetka.presentation.navigation.Screen
import com.rozetka.presentation.navigation.allScreens
import com.rozetka.presentation.navigation.bottomNavItems

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    windowSizeClass: WindowSizeClass,
    openWidgetSchedule: Boolean = false,
    onWidgetScheduleOpened: () -> Unit = {}
) {
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    LaunchedEffect(openWidgetSchedule, navBackStackEntry) {
        if (openWidgetSchedule && navBackStackEntry != null) {
            val route = when {
                StringObject.groupName.isBlank() -> Screen.GuestGroupInput.route
                StringObject.isGuest -> Screen.ScheduleLink.route + "/${Uri.encode(StringObject.groupName)}"
                else -> Screen.Schedule.route
            }
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id)
                launchSingleTop = true
            }
            onWidgetScheduleOpened()
        }
    }


    val currentScreen = allScreens.find { screen ->
        currentDestination?.route?.startsWith(screen.route.substringBefore("/")) == true
    }

    val isNavigationVisible = currentScreen?.isFullScreen == true
    val useNavRail = windowSizeClass.widthSizeClass > WindowWidthSizeClass.Compact

    val isGuest = StringObject.isGuest

    if (useNavRail) {
        TabletLayout(
            navController = navController,
            bottomBarItems = bottomNavItems,
            currentScreen = currentScreen,
            isNavigationVisible = isNavigationVisible,
            windowSizeClass = windowSizeClass,
            isGuest = isGuest
        )
    } else {
        PhoneLayout(
            navController = navController,
            bottomBarItems = bottomNavItems,
            currentScreen = currentScreen,
            isNavigationVisible = isNavigationVisible,
            windowSizeClass = windowSizeClass,
            isGuest = isGuest
        )
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
private fun PhoneLayout(
    navController: NavHostController,
    bottomBarItems: List<Screen>,
    currentScreen: Screen?,
    isNavigationVisible: Boolean,
    windowSizeClass: WindowSizeClass,
    isGuest: Boolean
) {
    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = currentScreen?.isFullScreen != true,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(durationMillis = 300)
                ),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(durationMillis = 300)
                )
            ) {
                if (isGuest) {
                    GuestBottomNavigationBar(
                        currentScreen = currentScreen,
                        navController = navController
                    )
                } else {
                    AppBottomNavigationBar(
                        bottomBarItems = bottomBarItems,
                        currentScreen = currentScreen,
                        navController = navController
                    )
                }
            }
        }
    ) { contentPadding ->
        val paymentPadding = PaddingValues(
            bottom = if (currentScreen == Screen.Payment) contentPadding.calculateBottomPadding() else 0.dp
        )
        AppNavHost(
            navController = navController,
            modifier = Modifier.padding(paymentPadding).consumeWindowInsets(paymentPadding),
            windowSizeClass = windowSizeClass
        )
    }
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
private fun TabletLayout(
    navController: NavHostController,
    bottomBarItems: List<Screen>,
    currentScreen: Screen?,
    isNavigationVisible: Boolean,
    windowSizeClass: WindowSizeClass,
    isGuest: Boolean
) {
    if (!isGuest) {
        Row(Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = currentScreen?.isFullScreen != true) {

                AppNavigationRail(
                    bottomBarItems = bottomBarItems,
                    currentScreen = currentScreen,
                    navController = navController
                )



        }
        AppNavHost(
            navController = navController,
            modifier = Modifier.weight(1f),
            windowSizeClass = windowSizeClass
        )
    }

}
    else {
        Scaffold(
            bottomBar = {
                AnimatedVisibility(
                    visible = currentScreen?.isFullScreen != true,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = tween(durationMillis = 300)
                    ),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = tween(durationMillis = 300)
                    )
                ) {
                    if (isGuest) {
                        GuestBottomNavigationBar(
                            currentScreen = currentScreen,
                            navController = navController
                        )
                    } else {
                        AppBottomNavigationBar(
                            bottomBarItems = bottomBarItems,
                            currentScreen = currentScreen,
                            navController = navController
                        )
                    }
                }
            }
        ) { contentPadding ->
            val paymentPadding = PaddingValues(
                bottom = if (currentScreen == Screen.Payment) contentPadding.calculateBottomPadding() else 0.dp
            )
            AppNavHost(
                navController = navController,
                modifier = Modifier.padding(paymentPadding).consumeWindowInsets(paymentPadding),
                windowSizeClass = windowSizeClass
            )
        }
    }}
