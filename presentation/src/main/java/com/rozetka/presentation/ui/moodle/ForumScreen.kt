package com.rozetka.presentation.ui.moodle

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Send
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
import com.rozetka.model.ForumDiscussion
import com.rozetka.model.ForumPostItem
import com.rozetka.presentation.ui.pay.LoadingState
import com.rozetka.presentation.util.ExpressiveErrorState
import com.rozetka.presentation.util.getNavigationBarHeightDp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ обсуждения

sealed interface ForumUiState {
    object Loading : ForumUiState
    data class Success(val discussions: List<ForumDiscussion>) : ForumUiState
    data class Error(val message: String) : ForumUiState
}

class ForumViewModel(
    private val repository: MoodleRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ForumUiState>(ForumUiState.Loading)
    val uiState: StateFlow<ForumUiState> = _uiState.asStateFlow()

    fun load(forumId: String) {
        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error -> _uiState.value = ForumUiState.Error(error.toMoodleMessage()) }) {
            _uiState.value = ForumUiState.Loading
            val session = userRepository.getMoodleSession().orEmpty()
            val discussions = repository.getForumDiscussions(session, forumId)
            _uiState.value = if (discussions.isEmpty()) {
                ForumUiState.Error("В этом форуме пока нет обсуждений")
            } else {
                ForumUiState.Success(discussions)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForumScreen(
    forumId: String,
    forumName: String,
    onBackClick: () -> Unit,
    onDiscussionClick: (ForumDiscussion) -> Unit,
    viewModel: ForumViewModel
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(forumId) {
        if (forumId.isNotEmpty()) viewModel.load(forumId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = forumName.ifEmpty { "Форум" },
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
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            when (val state = uiState) {
                is ForumUiState.Loading -> LoadingState()
                is ForumUiState.Success -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = getNavigationBarHeightDp() + 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.discussions, key = { it.id }) { discussion ->
                        Card(
                            onClick = { onDiscussionClick(discussion) },
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = discussion.subject,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = listOfNotNull(
                                        discussion.author.takeIf { it.isNotBlank() },
                                        discussion.replies.takeIf { it.isNotBlank() }?.let { "ответов: $it" },
                                        discussion.lastPost.takeIf { it.isNotBlank() }
                                    ).joinToString(" · ")
                                    if (meta.isNotEmpty()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                is ForumUiState.Error -> ExpressiveErrorState(
                    message = state.message,
                    onUpdate = { viewModel.load(forumId) }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ сообщения обсуждения

sealed interface DiscussionUiState {
    object Loading : DiscussionUiState
    data class Success(val posts: List<ForumPostItem>) : DiscussionUiState
    data class Error(val message: String) : DiscussionUiState
}

class DiscussionViewModel(
    private val repository: MoodleRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DiscussionUiState>(DiscussionUiState.Loading)
    val uiState: StateFlow<DiscussionUiState> = _uiState.asStateFlow()

    private val _replyState = MutableStateFlow<ReplyState>(ReplyState.Idle)
    val replyState: StateFlow<ReplyState> = _replyState.asStateFlow()

    fun load(discussionId: String) {
        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error -> _uiState.value = DiscussionUiState.Error(error.toMoodleMessage()) }) {
            _uiState.value = DiscussionUiState.Loading
            val session = userRepository.getMoodleSession().orEmpty()
            val posts = repository.getDiscussionPosts(session, discussionId)
            _uiState.value = if (posts.isEmpty()) {
                DiscussionUiState.Error("Не удалось загрузить сообщения")
            } else {
                DiscussionUiState.Success(posts)
            }
        }
    }

    fun reply(discussionId: String, subject: String, text: String) {
        val current = _uiState.value as? DiscussionUiState.Success ?: return
        val parentId = current.posts.lastOrNull()?.id ?: return

        viewModelScope.launch(kotlinx.coroutines.CoroutineExceptionHandler { _, error -> _replyState.value = ReplyState.Failed(error.toMoodleMessage()) }) {
            _replyState.value = ReplyState.Sending
            val session = userRepository.getMoodleSession().orEmpty()
            val ok = repository.replyToDiscussion(
                moodleSession = session,
                discussionId = discussionId,
                postId = parentId,
                subject = subject.ifBlank { "Re: обсуждение" },
                message = text
            )
            _replyState.value = if (ok) ReplyState.Sent else ReplyState.Failed("Не удалось отправить сообщение")
            if (ok) load(discussionId)
        }
    }

    fun resetReplyState() {
        _replyState.value = ReplyState.Idle
    }
}

sealed interface ReplyState {
    object Idle : ReplyState
    object Sending : ReplyState
    object Sent : ReplyState
    data class Failed(val message: String) : ReplyState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscussionScreen(
    discussionId: String,
    title: String,
    onBackClick: () -> Unit,
    viewModel: DiscussionViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val replyState by viewModel.replyState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var replyText by remember { mutableStateOf("") }

    LaunchedEffect(discussionId) {
        if (discussionId.isNotEmpty()) viewModel.load(discussionId)
    }

    LaunchedEffect(replyState) {
        when (val state = replyState) {
            is ReplyState.Sent -> {
                snackbarHostState.showSnackbar("Сообщение отправлено")
                replyText = ""
                viewModel.resetReplyState()
            }

            is ReplyState.Failed -> {
                snackbarHostState.showSnackbar(state.message)
                viewModel.resetReplyState()
            }

            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title.ifEmpty { "Обсуждение" },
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
                is DiscussionUiState.Loading -> LoadingState()
                is DiscussionUiState.Success -> Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.posts, key = { it.id }) { post ->
                            Card(
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = post.author.ifEmpty { "Участник" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (post.timeText.isNotBlank()) {
                                            Text(
                                                text = post.timeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (post.subject.isNotBlank()) {
                                        Text(
                                            text = htmlToPlainTextForForum(post.subject),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = htmlToPlainTextForForum(post.messageHtml),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 8.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = replyText,
                            onValueChange = { replyText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Ответить в обсуждении…") },
                            maxLines = 4
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { viewModel.reply(discussionId, "Re: $title", replyText) },
                            enabled = replyText.isNotBlank() && replyState !is ReplyState.Sending
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Отправить")
                        }
                    }
                }

                is DiscussionUiState.Error -> ExpressiveErrorState(
                    message = state.message,
                    onUpdate = { viewModel.load(discussionId) }
                )
            }
        }
    }
}

private fun htmlToPlainTextForForum(html: String): String =
    html.replace(Regex("<br\\s*/?>"), "\n")
        .replace(Regex("</p>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()
