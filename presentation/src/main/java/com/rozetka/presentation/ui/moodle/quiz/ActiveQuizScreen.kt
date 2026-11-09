package com.rozetka.presentation.ui.moodle.quiz

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.rozetka.presentation.ui.pay.LoadingState
import com.rozetka.presentation.util.ExpressiveErrorState
import org.json.JSONObject
import org.json.JSONArray
import org.koin.androidx.compose.koinViewModel

private class QuizFormBridge(private val changed: (Map<String, String>, Int) -> Unit) {
    @JavascriptInterface fun changed(payload: String) {
        try {
            val result = JSONObject(payload)
            val entries = result.getJSONArray("answers")
            val answers = buildMap {
                for (index in 0 until entries.length()) {
                    val pair = entries.getJSONArray(index)
                    put(pair.getString(0), pair.getString(1))
                }
            }
            changed(answers, result.getInt("answered"))
        } catch (_: Exception) { /* Ignore malformed renderer messages; keep the last valid answers. */ }
    }
}

/** M3 shell with themed API question markup; all answers still go through REST. */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActiveQuizScreen(attemptUrl: String, quizTitle: String, onBackClick: () -> Unit,
    viewModel: ActiveQuizViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsState()
    val active = state as? ActiveQuizUiState.Active
    var confirmFinish by remember { mutableStateOf(false) }
    var renderer by remember { mutableStateOf<WebView?>(null) }
    val scheme = MaterialTheme.colorScheme
    fun Color.css() = "#%06X".format(toArgb() and 0xffffff)
    val colors = mapOf(
        "background" to scheme.surface.css(), "surface" to scheme.surfaceContainerLow.css(),
        "surfaceHigh" to scheme.surfaceContainerHigh.css(), "onSurface" to scheme.onSurface.css(),
        "onVariant" to scheme.onSurfaceVariant.css(), "outline" to scheme.outlineVariant.css(),
        "primary" to scheme.primary.css(), "onPrimary" to scheme.onPrimary.css(),
        "secondary" to scheme.secondaryContainer.css(), "onSecondary" to scheme.onSecondaryContainer.css()
    )
    LaunchedEffect(attemptUrl) { viewModel.loadAttempt(attemptUrl) }

    if (confirmFinish && active != null) AlertDialog(
        onDismissRequest = { confirmFinish = false },
        icon = { Icon(Icons.Rounded.TaskAlt, null) },
        title = { Text("Завершить тест?") },
        text = {
            val remaining = active.attempt.questions.size - active.answeredQuestions
            Text(if (remaining > 0) "Без ответа: $remaining. Отправить текущие ответы на проверку?"
                else "Все вопросы заполнены. Отправить ответы на проверку?")
        },
        confirmButton = { Button(onClick = {
            confirmFinish = false
            renderer?.evaluateJavascript("JSON.stringify(Array.from(new FormData(document.getElementById('quiz')).entries()))") { encoded ->
                try {
                    val entries = JSONArray(JSONArray("[" + encoded + "]").getString(0))
                    val answers = buildMap {
                        for (index in 0 until entries.length()) {
                            val pair = entries.getJSONArray(index)
                            put(pair.getString(0), pair.getString(1))
                        }
                    }
                    viewModel.submitRenderedAnswers(answers)
                } catch (_: Exception) { viewModel.renderFailed() }
            }
        }) { Text("Отправить") } },
        dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Продолжить") } }
    )
    Scaffold(
        containerColor = scheme.surface,
        topBar = {
            Column {
                TopAppBar(title = {
                    Text(quizTitle, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }, navigationIcon = {
                    IconButton(onClick = onBackClick) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
                })
                if (active != null) {
                    Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        shape = MaterialTheme.shapes.extraLarge, color = scheme.primaryContainer) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape())
                                    .background(scheme.onPrimaryContainer.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.TaskAlt, null, tint = scheme.onPrimaryContainer)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Ваш прогресс", style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold, color = scheme.onPrimaryContainer)
                                    Text("Ответов: ${active.answeredQuestions} из ${active.attempt.questions.size}",
                                        style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer)
                                }
                                Text("${active.answeredQuestions}/${active.attempt.questions.size}",
                                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                                    color = scheme.onPrimaryContainer)
                            }
                            LinearProgressIndicator(
                                progress = { active.answeredQuestions.toFloat() / active.attempt.questions.size.coerceAtLeast(1) },
                                modifier = Modifier.fillMaxWidth(), color = scheme.primary,
                                trackColor = scheme.onPrimaryContainer.copy(alpha = 0.12f))
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (active != null) Surface(color = scheme.surfaceContainer, tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    active.error?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodySmall) }
                    Button(onClick = { confirmFinish = true }, enabled = active.formReady && !active.submitting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = MaterialTheme.shapes.extraLarge) {
                        if (active.submitting) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(Icons.Rounded.CheckCircle, null)
                        Spacer(Modifier.width(10.dp))
                        Text(if (active.submitting) "Отправляем ответы…" else "Завершить тест",
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (val current = state) {
                ActiveQuizUiState.Loading -> LoadingState()
                ActiveQuizUiState.Finished -> Column(
                    Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = scheme.primary, modifier = Modifier.size(72.dp))
                    Spacer(Modifier.height(20.dp))
                    Text("Тест завершён", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Ответы отправлены на проверку", modifier = Modifier.padding(vertical = 12.dp), color = scheme.onSurfaceVariant)
                    Button(onClick = onBackClick) { Text("Вернуться к курсу") }
                }
                is ActiveQuizUiState.Error -> ExpressiveErrorState(message = current.message, onUpdate = onBackClick)
                is ActiveQuizUiState.Active -> key(current.attempt.attemptId, colors) {
                    AndroidView(modifier = Modifier.fillMaxSize().background(scheme.surface), factory = { context ->
                        WebView(context).apply {
                            renderer = this
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            settings.javaScriptEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            addJavascriptInterface(QuizFormBridge { answers, count ->
                                post { viewModel.updateRenderedAnswers(current.attempt.attemptId, answers, count) }
                            }, "QuizForm")
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = true
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val saved = JSONObject(current.selectedAnswers).toString()
                                    evaluateJavascript("""
                                        (function(){const saved=$saved;
                                          Array.from(document.getElementById('quiz').elements).forEach(function(input){
                                            if(!Object.prototype.hasOwnProperty.call(saved,input.name))return;
                                            if(input.type==='radio'||input.type==='checkbox')input.checked=input.value===saved[input.name];
                                            else input.value=saved[input.name];
                                          });
                                        })();
                                    """.trimIndent(), null)
                                    evaluateJavascript(quizFormObserver, null)
                                }
                            }
                            loadDataWithBaseURL("https://online.mospolytech.ru/",
                                quizDocument(current.attempt.questions.joinToString("\n") { it.html }, colors),
                                "text/html", "UTF-8", null)
                        }
                    }, onRelease = {
                        if (renderer === it) renderer = null
                        it.removeJavascriptInterface("QuizForm"); it.destroy()
                    })
                }
            }
        }
    }
}
