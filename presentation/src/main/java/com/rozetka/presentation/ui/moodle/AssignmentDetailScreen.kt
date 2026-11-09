package com.rozetka.presentation.ui.moodle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.model.AssignmentDetail
import com.rozetka.model.AssignmentStatus
import com.rozetka.presentation.ui.pay.LoadingState
import com.rozetka.presentation.util.ExpressiveErrorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AssignmentDetailUiState {
    object Loading : AssignmentDetailUiState
    data class Success(val detail: AssignmentDetail) : AssignmentDetailUiState
    data class Error(val message: String) : AssignmentDetailUiState
}

class AssignmentDetailViewModel(
    private val repository: MoodleRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<AssignmentDetailUiState>(AssignmentDetailUiState.Loading)
    val uiState: StateFlow<AssignmentDetailUiState> = _uiState.asStateFlow()

    private val _submitState = MutableStateFlow<SubmitState>(SubmitState.Idle)
    val submitState: StateFlow<SubmitState> = _submitState.asStateFlow()

    private var lastUrl: String = ""

    fun load(assignUrl: String) {
        lastUrl = assignUrl
        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
            _uiState.value = AssignmentDetailUiState.Error(error.toMoodleMessage())
        }) {
            _uiState.value = AssignmentDetailUiState.Loading
            val session = userRepository.getMoodleSession().orEmpty()
            val detail = repository.getAssignmentDetail(session, assignUrl)
            _uiState.value = if (detail == null) {
                AssignmentDetailUiState.Error("Не удалось загрузить задание")
            } else {
                AssignmentDetailUiState.Success(detail)
            }
        }
    }

    fun submit(text: String, acceptedStatement: Boolean) {
        val current = _uiState.value as? AssignmentDetailUiState.Success ?: return
        if (text.isBlank()) {
            _submitState.value = SubmitState.Failed("Текст ответа пустой")
            return
        }

        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error ->
            _submitState.value = SubmitState.Failed(error.toMoodleMessage())
        }) {
            _submitState.value = SubmitState.Sending
            val session = userRepository.getMoodleSession().orEmpty()
            val ok = repository.submitAssignmentText(session, current.detail.id, text, acceptedStatement)
            _submitState.value = if (ok) SubmitState.Sent else SubmitState.Failed("Не удалось отправить ответ")

            if (ok && lastUrl.isNotEmpty()) load(lastUrl)
        }
    }

    fun resetSubmitState() {
        _submitState.value = SubmitState.Idle
    }
}

sealed interface SubmitState {
    object Idle : SubmitState
    object Sending : SubmitState
    object Sent : SubmitState
    data class Failed(val message: String) : SubmitState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignmentDetailScreen(
    assignTitle: String,
    assignUrl: String,
    onBackClick: () -> Unit,
    viewModel: AssignmentDetailViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val submitState by viewModel.submitState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var answer by remember { mutableStateOf("") }
    var acceptedStatement by remember(assignUrl) { mutableStateOf(false) }

    LaunchedEffect(assignUrl) {
        if (assignUrl.isNotEmpty()) viewModel.load(assignUrl)
    }

    LaunchedEffect(submitState) {
        when (val state = submitState) {
            is SubmitState.Sent -> {
                snackbarHostState.showSnackbar("Ответ отправлен")
                answer = ""
                viewModel.resetSubmitState()
            }

            is SubmitState.Failed -> {
                snackbarHostState.showSnackbar(state.message)
                viewModel.resetSubmitState()
            }

            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = assignTitle.ifEmpty { "Задание" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (val state = uiState) {
                is AssignmentDetailUiState.Loading -> LoadingState()
                is AssignmentDetailUiState.Error -> ExpressiveErrorState(
                    message = state.message,
                    onUpdate = { viewModel.load(assignUrl) }
                )

                is AssignmentDetailUiState.Success -> {
                    val detail = state.detail
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (detail.courseName.isNotEmpty()) {
                            Text(
                                text = detail.courseName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusChip(detail.status)
                            detail.dueText?.let {
                                Text(
                                    text = "Срок: $it",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        detail.gradeText?.let {
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Оценка: $it",
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        val description = htmlToPlainText(detail.descriptionHtml)
                        if (description.isNotBlank()) {
                            Text(
                                text = "Описание",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = description, style = MaterialTheme.typography.bodyMedium)
                        }

                        detail.submissionText?.let {
                            Text(
                                text = "Ваш ответ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = it,
                                    modifier = Modifier.padding(12.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (detail.attachments.isNotEmpty()) {
                            Text(
                                text = "Файлы",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            detail.attachments.forEach { file ->
                                Text(
                                    text = "• ${file.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (detail.canSubmit && detail.isTextSubmission) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Ответ онлайн-текстом",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = answer,
                                onValueChange = { answer = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp),
                                placeholder = { Text("Введите ответ…") }
                            )
                            detail.submissionStatementHtml?.let { statement ->
                                HtmlText(statement)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    androidx.compose.material3.Checkbox(acceptedStatement, { acceptedStatement = it })
                                    Text("Подтверждаю заявление об авторстве")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (submitState is SubmitState.Sending) {
                                    Text("Отправка…", style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(12.dp))
                                }
                                Button(
                                    onClick = { viewModel.submit(answer, acceptedStatement) },
                                    enabled = submitState !is SubmitState.Sending && (detail.submissionStatementHtml == null || acceptedStatement)
                                ) {
                                    Text("Отправить ответ")
                                }
                            }
                        }

                        Spacer(Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: AssignmentStatus) {
    val (label, color) = when (status) {
        AssignmentStatus.GRADED -> "Оценено" to MaterialTheme.colorScheme.primary
        AssignmentStatus.SUBMITTED -> "Сдано" to MaterialTheme.colorScheme.tertiary
        AssignmentStatus.NOT_SUBMITTED -> "Не сдано" to MaterialTheme.colorScheme.error
        AssignmentStatus.UNKNOWN -> "Статус неизвестен" to MaterialTheme.colorScheme.outline
    }

    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))
    ) {
        Text(
            text = label,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun htmlToPlainText(html: String): String =
    html.replace(Regex("<br\\s*/?>"), "\n")
        .replace(Regex("</p>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
