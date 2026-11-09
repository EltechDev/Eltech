package com.rozetka.presentation.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

@Composable
internal fun GroupChatCard(link: String?) {
    if (link == null) return
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    Card(onClick = {
        try { uriHandler.openUri(link) } catch (_: IllegalArgumentException) {
            Toast.makeText(context, "Не удалось открыть MAX", Toast.LENGTH_SHORT).show()
        }
    }, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text("Чат группы в MAX", style = MaterialTheme.typography.titleMedium)
                Text("Общайтесь с одногруппниками", style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.Default.OpenInNew, contentDescription = "Открыть чат группы")
        }
    }
}
