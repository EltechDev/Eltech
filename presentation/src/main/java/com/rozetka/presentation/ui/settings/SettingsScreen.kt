package com.rozetka.presentation.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.rozetka.domain.util.StringObject
import com.rozetka.model.UserAccount
import com.rozetka.presentation.R
import com.rozetka.presentation.colors.GreenColor
import com.rozetka.presentation.colors.OrangeColor
import com.rozetka.presentation.colors.PinkColor
import com.rozetka.presentation.colors.PixelColor
import com.rozetka.presentation.navigation.Screen
import com.rozetka.presentation.new.CalendarOutline28
import com.rozetka.presentation.ui.settings.components.AppIconComponent
import com.rozetka.presentation.ui.settings.components.MonetItem
import com.rozetka.presentation.ui.settings.components.StaticColorItem
import com.rozetka.presentation.ui.settings.components.ThemeComponent
import com.rozetka.presentation.util.ThemeObject.DynamicColorState
import com.rozetka.presentation.util.ThemeObject.NavBarType
import com.rozetka.presentation.util.generateColorFromHash
import org.koin.androidx.compose.koinViewModel

@Composable
fun AccountItem(
    account: UserAccount,
    onSwitch: () -> Unit,
    onRemove: () -> Unit
) {
    val cornerRadius by animateDpAsState(
        targetValue = if (account.isActive) 14.dp else 24.dp,
        animationSpec = tween(durationMillis = 300),
        label = "avatarShapeAnimation"
    )
    val avatarShape = RoundedCornerShape(cornerRadius)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSwitch)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (account.avatar.isNotEmpty()) {
            AsyncImage(
                model = account.avatar,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(avatarShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(avatarShape)
                    .background(generateColorFromHash(account.name).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = account.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = generateColorFromHash(account.name)
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = account.name.ifEmpty { account.login.ifEmpty { stringResource(R.string.settings_study_account) } },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (account.isActive) FontWeight.ExtraBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            val subtitle = listOfNotNull(
                account.group.takeIf { it.isNotEmpty() },
                account.degreeLevel.takeIf { it.isNotEmpty() }
            ).joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (account.isActive) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

enum class ItemPosition {
    TOP, MIDDLE, BOTTOM, STANDALONE
}

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel = koinViewModel(),
    navController: NavController
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            settingsViewModel.onNotificationPermissionResult(isGranted)
        }
    )

    data class ThemeColorConfig(
        val colorOne: Color,
        val colorTwo: Color,
        val colorThree: Color
    )

    val accounts by settingsViewModel.accounts.collectAsState()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                scrollBehavior = scrollBehavior,
                title = { Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .padding(top = paddingValues.calculateTopPadding())
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = paddingValues.calculateBottomPadding() + 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item { SettingsSectionTitle(stringResource(R.string.settings_accounts)) }
            item {
                CompactAccountCard(
                    accounts = accounts,
                    onSwitch = { account, onComplete -> settingsViewModel.switchAccount(account, onComplete) },
                    onRemove = { settingsViewModel.removeAccount(it) },
                    onAdd = { navController.navigate(Screen.AddAccount.route) },
                    onLogout = {
                        settingsViewModel.logout { isSwitched ->
                            if (!isSwitched) {
                                navController.navigate(Screen.Login.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            }
                        }
                    }
                )
            }

            item {
                Spacer(Modifier.height(12.dp))
                com.rozetka.presentation.ui.settings.components.MoodleAccountComponent()
            }

            item { SettingsSectionTitle(stringResource(R.string.settings_appearance)) }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 4.dp
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ThemeComponent(
                        { settingsViewModel.setThemeMode(0) },
                        { settingsViewModel.setThemeMode(1) },
                        { settingsViewModel.setThemeMode(2) }
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(
                            bottomStart = 4.dp,
                            bottomEnd = 4.dp,
                            topStart = 4.dp,
                            topEnd = 4.dp
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp)
                        ) {
                            Box(Modifier.weight(1f)) {
                                MonetItem(
                                    true,
                                    stringResource(R.string.monet),
                                    {
                                        DynamicColorState.value = true
                                        settingsViewModel.setMonetState(true)
                                    },
                                    dynamicLightColorScheme(LocalContext.current).secondary,
                                    dynamicDarkColorScheme(LocalContext.current).primary,
                                    dynamicLightColorScheme(LocalContext.current).primaryContainer
                                )
                            }
                            Spacer(Modifier.size(8.dp))
                            Box(Modifier.weight(1f)) {
                                MonetItem(
                                    false,
                                    stringResource(R.string.static_theme),
                                    {
                                        DynamicColorState.value = false
                                        settingsViewModel.setMonetState(false)
                                    },
                                    lightColorScheme().secondary,
                                    darkColorScheme().primary,
                                    lightColorScheme().primaryContainer
                                )
                            }
                        }
                    }
                }
            }

            item {
                val targetWidth = if (!DynamicColorState.value) 120.dp else 0.dp
                val animatedWidth by animateDpAsState(
                    targetValue = targetWidth,
                    animationSpec = tween(
                        durationMillis = 250,
                        delayMillis = 500,
                        easing = LinearEasing
                    )
                )


                val targetAlpha = if (!DynamicColorState.value) 1f else 0f
                val animatedAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(
                        durationMillis = 250,
                        delayMillis = 500,
                        easing = LinearEasing
                    )
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(
                        bottomStart = 4.dp,
                        bottomEnd = 4.dp,
                        topStart = 4.dp,
                        topEnd = 4.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(animatedWidth)
                        .graphicsLayer(alpha = animatedAlpha)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    ) {
                        val themeConfigs = remember {
                            listOf(
                                ThemeColorConfig(
                                    colorOne = PixelColor().oneColor,
                                    colorTwo = PixelColor().twoColor,
                                    colorThree = PixelColor().threeColor
                                ),
                                ThemeColorConfig(
                                    colorOne = GreenColor().oneColor,
                                    colorTwo = GreenColor().twoColor,
                                    colorThree = GreenColor().threeColor
                                ),
                                ThemeColorConfig(
                                    colorOne = OrangeColor().oneColor,
                                    colorTwo = OrangeColor().twoColor,
                                    colorThree = OrangeColor().threeColor
                                ),
                                ThemeColorConfig(
                                    colorOne = PinkColor().oneColor,
                                    colorTwo = PinkColor().twoColor,
                                    colorThree = PinkColor().threeColor
                                )
                            )
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(themeConfigs) { index, theme ->
                                StaticColorItem(
                                    modifier = Modifier.size(82.dp),
                                    onClick = { settingsViewModel.setColorThemeState(index) },
                                    position = index,
                                    colorOne = theme.colorOne,
                                    colorTwo = theme.colorTwo,
                                    colorThree = theme.colorThree
                                )
                            }
                        }
                    }
                }
            }

            item {
                AppIconComponent()
            }

            item {
                val isNavBarEnabled = NavBarType.value
                ModernSettingsItemSwitch(
                    icon = ImageVector.vectorResource(R.drawable.outline_bottom_navigation_24),
                    iconBackgroundColor = generateColorFromHash("navigation_bar"),
                    title = stringResource(R.string.settings_navigation),
                    subtitle = if (isNavBarEnabled) stringResource(R.string.settings_navigation_experimental) else stringResource(R.string.settings_navigation_traditional),
                    position = ItemPosition.BOTTOM,
                    checked = isNavBarEnabled,
                    onCheckedChange = { newState ->
                        settingsViewModel.setNavBar(newState)
                    }
                )
            }

            item { SettingsSectionTitle(stringResource(R.string.settings_schedule)) }

            item {
                var isEnabled by remember { mutableStateOf(settingsViewModel.getScheduleState()) }
                ModernSettingsItemSwitch(
                    icon = CalendarOutline28,
                    iconBackgroundColor = generateColorFromHash(stringResource(R.string.schedule_view_type)),
                    title = stringResource(R.string.schedule_view_type),
                    subtitle = if (isEnabled) stringResource(R.string.week_view) else stringResource(R.string.day_view),
                    position = ItemPosition.STANDALONE,
                    checked = isEnabled,
                    onCheckedChange = { newState ->
                        isEnabled = newState
                        settingsViewModel.saveScheduleState(newState)
                    }
                )
            }

            item { SettingsSectionTitle(stringResource(R.string.settings_notifications)) }

            item {
                val isScheduleEnabled by settingsViewModel.notificationState.collectAsState()

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ModernSettingsItemSwitch(
                        icon = ImageVector.vectorResource(R.drawable.notifications_28),
                        iconBackgroundColor = generateColorFromHash(stringResource(R.string.live_notification_title)),
                        title = stringResource(R.string.live_notification_title),
                        subtitle = stringResource(R.string.live_notification_subtitle),
                        position = ItemPosition.TOP,
                        checked = isScheduleEnabled,
                        onCheckedChange = { newState ->
                            if (newState) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    when (ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )) {
                                        PackageManager.PERMISSION_GRANTED -> {
                                            settingsViewModel.saveScheduleNotificationState(true)
                                        }
                                        else -> {
                                            settingsViewModel.requestNotificationPermission(forChat = false)
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                } else {
                                    settingsViewModel.saveScheduleNotificationState(true)
                                }
                            } else {
                                settingsViewModel.saveScheduleNotificationState(false)
                            }
                        }
                    )
                }
            }

            item {
                val isChatEnabled by settingsViewModel.chatNotificationState.collectAsState()

                ModernSettingsItemSwitch(
                    icon = ImageVector.vectorResource(R.drawable.notifications_28),
                    iconBackgroundColor = generateColorFromHash(stringResource(R.string.chat_notification_title)),
                    title = stringResource(R.string.chat_notification_title),
                    subtitle = stringResource(R.string.chat_notification_subtitle),
                    position = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ItemPosition.BOTTOM else ItemPosition.STANDALONE,
                    checked = isChatEnabled,
                    onCheckedChange = { newState ->
                        if (newState) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                when (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                )) {
                                    PackageManager.PERMISSION_GRANTED -> {
                                        settingsViewModel.saveChatNotificationState(true)
                                    }
                                    else -> {
                                        settingsViewModel.requestNotificationPermission(forChat = true)
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            } else {
                                settingsViewModel.saveChatNotificationState(true)
                            }
                        } else {
                            settingsViewModel.saveChatNotificationState(false)
                        }
                    }
                )
            }

            item { SettingsSectionTitle(stringResource(R.string.about_app)) }

            item {
                ModernSettingsItem(
                    icon = Icons.Outlined.Info,
                    iconBackgroundColor = generateColorFromHash(stringResource(R.string.about_app)),
                    title = stringResource(R.string.about_app),
                    subtitle = stringResource(R.string.about_app_subtitle),
                    position = ItemPosition.TOP,
                    onClick = {
                        navController.navigate(Screen.AboutApplication.route)
                    }
                )
            }

            item {
                ModernSettingsItem(
                    icon = Icons.Outlined.SystemUpdate,
                    iconBackgroundColor = (generateColorFromHash(stringResource(R.string.check_updates))),
                    title = stringResource(R.string.check_updates),
                    subtitle = stringResource(R.string.check_updates_subtitle),
                    position = ItemPosition.BOTTOM,
                    onClick = {
                        settingsViewModel.checkForUpdate()
                    }
                )
            }

            item {
                Spacer(Modifier.size(paddingValues.calculateBottomPadding()))
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 10.dp)
    )
}

@Composable
private fun CompactAccountCard(
    accounts: List<UserAccount>,
    onSwitch: (UserAccount, () -> Unit) -> Unit,
    onRemove: (UserAccount) -> Unit,
    onAdd: () -> Unit,
    onLogout: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val active = accounts.firstOrNull { it.isActive }
    val name = active?.name?.takeIf { it.isNotBlank() }
        ?: (StringObject.SurName + " " + StringObject.Name).trim()
    val avatar = active?.avatar ?: StringObject.avatar
    val subtitle = listOf(active?.group ?: StringObject.groupName, active?.degreeLevel.orEmpty())
        .filter { it.isNotBlank() }.joinToString(" · ")
    val description = stringResource(
        if (expanded) R.string.settings_accounts_expanded else R.string.settings_accounts_collapsed
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .semantics { stateDescription = description }
                    .clickable(onClickLabel = stringResource(
                        if (expanded) R.string.settings_collapse_accounts else R.string.settings_expand_accounts
                    )) { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape)
                        .background(generateColorFromHash(name).copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatar.isNotBlank()) {
                        AsyncImage(model = avatar, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineSmall,
                            color = generateColorFromHash(name))
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surface, thickness = 2.dp)
                    accounts.filterNot { it.isActive }.forEach { account ->
                        AccountItem(account = account,
                            onSwitch = { onSwitch(account) { expanded = false } },
                            onRemove = { onRemove(account) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.surface, thickness = 2.dp)
                    }
                    TextButton(onClick = onAdd,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(R.string.settings_add_account), modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surface, thickness = 2.dp)
                    TextButton(onClick = onLogout,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                        Text(stringResource(R.string.Exit), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
