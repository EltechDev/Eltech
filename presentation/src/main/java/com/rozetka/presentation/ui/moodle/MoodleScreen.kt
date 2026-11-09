package com.rozetka.presentation.ui.moodle

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.rounded.AssignmentLate
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.*
import androidx.compose.material3.MaterialShapes.Companion.Cookie9Sided
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rozetka.model.MoodleCourse
import com.rozetka.presentation.R
import com.rozetka.presentation.ui.pay.LoadingState
import com.rozetka.presentation.util.generateColorFromHash
import com.rozetka.presentation.util.getNavigationBarHeightDp
import com.rozetka.presentation.util.getSubjectIcon
import com.rozetka.presentation.util.ExpressiveErrorState
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodleScreen(
    onBackClick: () -> Unit,
    onCourseClick: (MoodleCourse) -> Unit,
    onDeadlinesClick: () -> Unit,
    onAssignmentsClick: () -> Unit = {},
    onGradesClick: () -> Unit = {},
    onNotificationsClick: () -> Unit = {},
    viewModel: MoodleViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(viewModel) { viewModel.checkExistingSession() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Моё обучение", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить курсы")
                    }
                    IconButton(onClick = onDeadlinesClick) {
                        Icon(ImageVector.vectorResource(R.drawable.calendar_outline_24), contentDescription = "Дедлайны")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            when (val state = uiState) {
                is MoodleUiState.Initial -> MoodleApiLogin(viewModel)
                is MoodleUiState.Authenticating -> MoodleApiLogin(viewModel)
                is MoodleUiState.Loading -> LoadingState()
                is MoodleUiState.Success -> SuccessState(
                    courses = state.courses,
                    onCourseClick = onCourseClick,
                    onDeadlinesClick = onDeadlinesClick,
                    onAssignmentsClick = onAssignmentsClick,
                    onGradesClick = onGradesClick,
                    onNotificationsClick = onNotificationsClick
                )
                is MoodleUiState.Error -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f)) {
                        ExpressiveErrorState(message = state.message, onUpdate = { viewModel.refresh() })
                    }
                    TextButton(onClick = { viewModel.startAuth() }, modifier = Modifier.padding(bottom = getNavigationBarHeightDp() + 24.dp)) {
                        Text("Войти в Moodle снова")
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
private fun InitialState(onAuthClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Требуется авторизация",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Для доступа к вашим курсам и оценкам войдите в систему Московского Политеха",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Button(onClick = onAuthClick, shape = MaterialTheme.shapes.medium) {
            Text("Войти в Moodle")
        }
    }
}

@Composable
private fun SuccessState(
    courses: List<MoodleCourse>,
    onCourseClick: (MoodleCourse) -> Unit,
    onDeadlinesClick: () -> Unit,
    onAssignmentsClick: () -> Unit,
    onGradesClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var onlyInProgress by rememberSaveable { mutableStateOf(false) }
    val filtered = remember(courses, query, onlyInProgress) {
        courses.filter { course ->
            (course.title.contains(query.trim(), ignoreCase = true) ||
                course.category.contains(query.trim(), ignoreCase = true)) &&
                (!onlyInProgress || course.progress?.removeSuffix("%")?.toDoubleOrNull()?.let { it < 100 } == true)
        }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DeadlinesEntryCard(onClick = onDeadlinesClick)
        }
        item {
            QuickActionsRow(
                onAssignmentsClick = onAssignmentsClick,
                onGradesClick = onGradesClick,
                onNotificationsClick = onNotificationsClick
            )
        }
        item(key = "course-search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ваши курсы · " + courses.size, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Поиск по названию или категории") },
                    shape = MaterialTheme.shapes.large
                )
                FilterChip(selected = onlyInProgress, onClick = { onlyInProgress = !onlyInProgress },
                    label = { Text("Есть незавершённые материалы") })
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty") {
                Text(if (courses.isEmpty()) "Вы пока не записаны на курсы" else "Курсы не найдены. Измените поиск или фильтр.",
                    modifier = Modifier.padding(vertical = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(filtered, key = { it.id }) { course ->
            MoodleExpressiveCard(course, onCourseClick)
        }
    }
}

/**
 * Быстрый доступ к новым разделам LMS: задания, сводка оценок, уведомления.
 */
@Composable
private fun QuickActionsRow(
    onAssignmentsClick: () -> Unit,
    onGradesClick: () -> Unit,
    onNotificationsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickActionCard(
            label = "Задания",
            icon = Icons.Rounded.AssignmentLate,
            onClick = onAssignmentsClick,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            label = "Оценки",
            icon = Icons.Rounded.Grade,
            onClick = onGradesClick,
            modifier = Modifier.weight(1f)
        )
        QuickActionCard(
            label = "События",
            icon = Icons.Rounded.Event,
            onClick = onNotificationsClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuickActionCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeadlinesEntryCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.AssignmentLate,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Ближайшие дедлайны",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Посмотреть список заданий и тестов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MoodleExpressiveCard(course: MoodleCourse, onCourseClick: (MoodleCourse) -> Unit) {
    Card(
        onClick = { onCourseClick(course) },
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(Cookie9Sided.toShape())
                    .background(generateColorFromHash(course.title).copy(alpha = 0.15f)).align(Alignment.CenterVertically),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    getSubjectIcon(course.title),
                    contentDescription = null,
                    tint = generateColorFromHash(course.title)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (course.category.isNotEmpty()) {
                    Text(
                        text = course.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                val completion = course.progress?.removeSuffix("%")?.toFloatOrNull()
                if (completion != null && completion.isFinite()) {
                    LinearProgressIndicator(
                        progress = { completion.coerceIn(0f, 100f) / 100f },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val grade = course.grade
                    if (grade != null && grade != "-") {
                        BadgeInfo(
                            icon = Icons.Rounded.Grade,
                            label = "$grade / ${course.gradeMax ?: "100"}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    }

                    val progress = course.progress
                    if (progress != null && progress.contains("%")) {
                        BadgeInfo(
                            label = "Прогресс: $progress",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeInfo(
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    label: String,
    containerColor: Color
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MoodleApiLogin(viewModel: MoodleViewModel) {
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var useToken by rememberSaveable { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    val busy by viewModel.authBusy.collectAsState()
    val error by viewModel.authError.collectAsState()
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
        ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Image(
            painter = painterResource(R.drawable.mosplitech_logo_en),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface)
        )
        Spacer(Modifier.height(8.dp))
        Text("Подключение Moodle", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Войдите в учётную запись Moodle Московского Политеха",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (useToken) {
            OutlinedTextField(token, { token = it }, label = { Text("Токен Moodle") }, singleLine = true,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                shape = RoundedCornerShape(12.dp),
                enabled = !busy, modifier = Modifier.fillMaxWidth())
        } else {
            OutlinedTextField(username, { username = it }, label = { Text("Логин Moodle") }, singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("Пароль") }, singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (passwordVisible) "Скрыть пароль" else "Показать пароль")
                    }
                },
                enabled = !busy, modifier = Modifier.fillMaxWidth())
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = { viewModel.authenticate(username, password, if (useToken) token else "") },
            enabled = !busy && (if (useToken) token.isNotBlank() else username.isNotBlank() && password.isNotBlank()),
            modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                }
                Text(if (busy) "Подключаем…" else "Подключить Moodle")
            }
        TextButton(onClick = { useToken = !useToken }, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (useToken) "Войти с логином и паролем" else "Войти по токену")
        }
        }
        }
    }
}
