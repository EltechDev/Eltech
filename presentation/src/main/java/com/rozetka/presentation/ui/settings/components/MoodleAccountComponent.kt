package com.rozetka.presentation.ui.settings.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import com.rozetka.presentation.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rozetka.domain.repository.MoodleRepository
import com.rozetka.domain.repository.UserRepository
import com.rozetka.presentation.ui.moodle.toMoodleMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

@Composable
fun MoodleAccountComponent(
    userRepository: UserRepository = koinInject(),
    moodleRepository: MoodleRepository = koinInject()
) {
    var session by remember { mutableStateOf<String?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var disconnecting by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val expansionDescription = stringResource(
        if (expanded) R.string.settings_accounts_expanded else R.string.settings_accounts_collapsed
    )
    val scope = rememberCoroutineScope()

    LaunchedEffect(userRepository) {
        try {
            session = userRepository.getMoodleSession()?.takeIf { it.isNotBlank() }
            loaded = true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            error = e.toMoodleMessage()
        }
    }
    LaunchedEffect(session, retry) {
        email = null
        if (session != null) {
            error = null
            try {
                email = moodleRepository.getAccountEmail(session!!)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                error = e.toMoodleMessage()
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .semantics { stateDescription = expansionDescription }
                    .clickable(onClickLabel = if (expanded) stringResource(R.string.settings_moodle_collapse) else stringResource(R.string.settings_moodle_expand)) {
                        expanded = !expanded
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painter = painterResource(R.drawable.moodle_595b40b75ba036ed117d67bb),
                        modifier = Modifier.size(32.dp), contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.settings_moodle_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            !loaded && error == null -> stringResource(R.string.settings_loading)
                            session != null -> email?.takeIf { it.isNotBlank() } ?: stringResource(R.string.settings_connected)
                            loaded -> stringResource(R.string.settings_not_connected)
                            else -> stringResource(R.string.settings_account_load_failed)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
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
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        when {
                            !loaded && error == null -> CircularProgressIndicator(Modifier.size(24.dp))
                            session != null -> {
                                Text(stringResource(R.string.settings_connected), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary)
                                email?.let { address ->
                                    SelectionContainer {
                                        Text(address.ifBlank { stringResource(R.string.settings_moodle_no_email) },
                                            style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                TextButton(onClick = { confirmDisconnect = true }, enabled = !disconnecting,
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                                    Text(stringResource(R.string.settings_disconnect_account))
                                }
                            }
                            loaded -> Text(stringResource(R.string.settings_account_not_connected), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            error?.let {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    if (session != null) TextButton(onClick = { retry++ }) { Text(stringResource(R.string.settings_retry)) }
                }
            }
        }
    }
    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { if (!disconnecting) confirmDisconnect = false },
            title = { Text(stringResource(R.string.settings_moodle_disconnect_title)) },
            text = { Text(stringResource(R.string.settings_moodle_disconnect_message)) },
            confirmButton = {
                TextButton(enabled = !disconnecting, onClick = {
                    disconnecting = true
                    scope.launch {
                        try {
                            userRepository.saveMoodleSession("")
                            session = null
                            email = null
                            error = null
                            confirmDisconnect = false
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            error = e.toMoodleMessage()
                            confirmDisconnect = false
                        } finally { disconnecting = false }
                    }
                }) { Text(stringResource(R.string.settings_disconnect)) }
            },
            dismissButton = {
                TextButton(enabled = !disconnecting, onClick = { confirmDisconnect = false }) { Text(stringResource(R.string.settings_cancel)) }
            }
        )
    }
}
