package com.rozetka.presentation.ui.moodle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.MaterialShapes.Companion.Cookie9Sided
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rozetka.domain.util.StringObject
import com.rozetka.model.*
import com.rozetka.presentation.ui.pay.LoadingState
import com.rozetka.presentation.util.ExpressiveErrorState
import com.rozetka.presentation.util.getNavigationBarHeightDp
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoodleDetailScreen(
    courseId: String,
    courseTitle: String,
    onBackClick: () -> Unit,
    onModuleClick: (CourseModule) -> Unit = {},
    onAssignmentClick: (MoodleAssignment) -> Unit = {},
    onForumClick: (MoodleForum) -> Unit = {},
    viewModel: MoodleViewModel = koinViewModel()
) {
    val state by viewModel.detailState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Материалы", "Задания", "Оценки", "Форумы", "Участники")

    LaunchedEffect(courseId, selectedTab) {
        viewModel.loadCourseDetail(courseId)
        viewModel.loadCourseTab(courseId, selectedTab)
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = courseTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    }
                )
                SecondaryTabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(title) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            when {
                state.courseId != courseId || selectedTab in state.loadingTabs -> {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text("Загружаем: ${tabs[selectedTab].lowercase()}")
                    }
                }
                state.tabErrors[selectedTab] != null -> ExpressiveErrorState(
                    message = state.tabErrors.getValue(selectedTab),
                    onUpdate = { viewModel.loadCourseTab(courseId, selectedTab, retry = true) }
                )
                selectedTab in state.loadedTabs -> {
                    when (selectedTab) {
                        0 -> CourseModulesList(state.sections, onModuleClick)
                        1 -> CourseAssignmentsList(state.assignments, onAssignmentClick)
                        2 -> CourseGradesList(state.grades)
                        3 -> CourseForumsList(state.forums, onForumClick)
                        4 -> CourseParticipantsList(
                            participants = state.participants,
                            hasMore = state.hasMoreParticipants,
                            isLoadingMore = state.isLoadingMore,
                            error = state.participantsError,
                            onLoadMore = {
                                viewModel.loadNextParticipantsPage(courseId)
                            }
                        )
                    }
                }
                else -> LoadingState()
            }
        }
    }
}

@Composable
private fun CourseModulesList(
    sections: List<CourseSection>,
    onModuleClick: (CourseModule) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    if (sections.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("В курсе пока нет материалов") }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(sections) { section ->
            // Первый раздел открыт по умолчанию
            var expanded by rememberSaveable { mutableStateOf(sections.firstOrNull() == section) }

            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Заголовок раздела стал кликабельным аккордеоном
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = !expanded }
                            .padding(16.dp)
                    ) {
                        Text(
                            text = section.name.ifEmpty { "Материалы раздела" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Раскрыть/Скрыть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Анимация раскрытия материалов внутри
                    AnimatedVisibility(visible = expanded) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            section.modules.forEach { module ->
                                ModuleItemExpressive(module) {
                                    onModuleClick(module)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CourseAssignmentsList(
    assignments: List<MoodleAssignment>,
    onAssignmentClick: (MoodleAssignment) -> Unit
) {
    if (assignments.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "В курсе нет заданий",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(assignments, key = { it.id }) { assignment ->
            Card(
                onClick = { onAssignmentClick(assignment) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(Cookie9Sided.toShape())
                            .background(Color(0xFFFF9800).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Assignment,
                            contentDescription = null,
                            tint = Color(0xFFFF9800),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = assignment.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = listOfNotNull(
                            assignment.dueText?.takeIf { it.isNotBlank() }?.let { "до $it" },
                            assignment.submission?.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (subtitle.isNotEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    when (assignment.status) {
                        AssignmentStatus.GRADED -> Text(
                            text = assignment.grade ?: "✓",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )

                        AssignmentStatus.SUBMITTED -> Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Сдано",
                            tint = MaterialTheme.colorScheme.tertiary
                        )

                        else -> Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseForumsList(
    forums: List<MoodleForum>,
    onForumClick: (MoodleForum) -> Unit
) {
    if (forums.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "В курсе нет форумов",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(forums, key = { it.id }) { forum ->
            Card(
                onClick = { onForumClick(forum) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Forum,
                        contentDescription = null,
                        tint = Color(0xFF9C27B0)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = forum.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CourseGradesList(grades: List<GradeItem>) {
    if (grades.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Оценок пока нет") }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(grades) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(Cookie9Sided.toShape())
                            .background(Color(0xFF4CAF50).copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        if (item.range.isNotEmpty()) {
                            Text("Диапазон: ${item.range}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text(
                        text = item.grade.ifEmpty { "-" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CourseParticipantsList(
    participants: List<ParticipantItem>,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    error: String?,
    onLoadMore: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(participants.size) { index ->
            val person = participants[index]

            if (index == participants.lastIndex && hasMore && !isLoadingMore && error == null) {
                LaunchedEffect(index) {
                    onLoadMore()
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = person.avatarUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(Cookie9Sided.toShape()),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(person.fullName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text(person.roles, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(person.lastAccess, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
        }

        if (participants.isEmpty()) {
            item { Text("Участники не найдены", modifier = Modifier.padding(16.dp)) }
        }
        if (error != null) {
            item {
                Column {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onLoadMore) { Text("Попробовать снова") }
                }
            }
        }
        if (isLoadingMore) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModuleItemExpressive(module: CourseModule, onClick: () -> Unit) {
    val theme = getModuleTheme(module.type)
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(Cookie9Sided.toShape())
                    .background(theme.color.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(theme.icon, null, tint = theme.color, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(module.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
                Text(theme.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                if (module.isCompleted) Icons.Default.CheckCircle else Icons.Default.ChevronRight,
                null,
                tint = if (module.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

private data class ModuleTheme(val icon: ImageVector, val color: Color, val label: String)

@Composable
private fun getModuleTheme(type: ModuleType) = when (type) {
    ModuleType.RESOURCE -> ModuleTheme(Icons.Default.Description, Color(0xFF2196F3), "Ресурс")
    ModuleType.ASSIGN -> ModuleTheme(Icons.Default.Assignment, Color(0xFFFF9800), "Задание")
    ModuleType.QUIZ -> ModuleTheme(Icons.Default.Quiz, Color(0xFFE91E63), "Тест")
    ModuleType.FORUM -> ModuleTheme(Icons.Default.Forum, Color(0xFF9C27B0), "Форум")
    ModuleType.FOLDER -> ModuleTheme(Icons.Default.Folder, Color(0xFF795548), "Папка")
    ModuleType.PAGE -> ModuleTheme(Icons.Default.Web, Color(0xFF00BCD4), "Страница")
    ModuleType.URL -> ModuleTheme(Icons.Default.Link, Color(0xFF4CAF50), "Ссылка")
    ModuleType.UNKNOWN -> ModuleTheme(Icons.Default.HelpOutline, Color.Gray, "Материал")
}
