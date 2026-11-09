package com.rozetka.presentation.ui.createApplication

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.rozetka.model.CreateApplicationUiState
import com.rozetka.presentation.navigation.Screen
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateApplicationScreen(
    applicationId: String,
    navController: NavController,
    viewModel: CreateApplicationViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val submitState by viewModel.submitState.collectAsStateWithLifecycle()
    val prefillError by viewModel.prefillError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    LaunchedEffect(Unit) { viewModel.clearSubmitState() }
    LaunchedEffect(submitState) {
        if (submitState is SubmitApplicationState.Success) {
            Toast.makeText(context, (submitState as SubmitApplicationState.Success).message, Toast.LENGTH_LONG).show()
            viewModel.clearSubmitState()
            navController.navigate(Screen.DigitalService.route) {
                popUpTo(Screen.DigitalService.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { viewModel.addFile(it.path?.substringAfterLast("/") ?: "file") }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        getApplicationTitle(applicationId),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface

                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = { viewModel.submit(applicationId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                    enabled = submitState !is SubmitApplicationState.Loading,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (submitState is SubmitApplicationState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        if (submitState is SubmitApplicationState.Loading) "Отправляем…" else "Отправить заявку",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    ) { p ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(p),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            prefillError?.let { message ->
                item {
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
            item {
                ExpressiveSectionCard {
                    when (applicationId) {
                        "arbitrary-request" -> {
                            ContactFields(uiState, viewModel)
                            ArbitraryFields(uiState, viewModel)
                        }
                        "student-status", "certificate-of-attendance", "accounting" -> {
                            ContactFields(uiState, viewModel)
                            CertificateFields(uiState, viewModel)
                        }

                        "financial-support" -> {
                            ContactFields(uiState, viewModel)
                            FinancialFields(uiState, viewModel)
                        }

                        "social-agencies", "paper-call", "retake-for-diploma",
                        "changing-personal-data", "restoring-the-magnetic-pass",
                        "clarification-of-passport-data", "state-accreditation",
                        "holidays-after-training", "provision-academic-leave",
                        "exit-academic-leave", "independently-deducted",
                        "extension-attestation" -> {
                            ContactFields(uiState, viewModel)
                            CertificateFields(uiState, viewModel)
                        }

                        else -> {
                            ContactFields(uiState, viewModel)
                            GenericFields(uiState, viewModel)
                        }
                    }
                }
            }

            if (isAttachmentAllowed(applicationId)) {
                item {
                    AttachmentBlockExpressive(
                        files = uiState.attachedFiles,
                        onAttachClick = { filePickerLauncher.launch("*/*") },
                        onRemoveFile = { viewModel.removeFile(it) }
                    )
                }
            }

            item {
                ExpressiveSectionCard(title = "Дополнительно") {
                    OutlinedTextField(
                        value = uiState.comment,
                        onValueChange = { viewModel.updateComment(it) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Комментарий") },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            item {
                when (val state = submitState) {
                    is SubmitApplicationState.Error -> ExpressiveSectionCard(title = "Ошибка") {
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    is SubmitApplicationState.Success -> ExpressiveSectionCard(title = "Готово") {
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    else -> Unit
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun ExpressiveSectionCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
fun ContactFields(s: CreateApplicationUiState, v: CreateApplicationViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Контактные данные",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = s.phone,
            onValueChange = { v.updatePhone(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Телефон") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = s.email,
            onValueChange = { v.updateEmail(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("E-mail") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun GenericFields(s: CreateApplicationUiState, v: CreateApplicationViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Параметры заявки",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = s.subject,
            onValueChange = { v.updateSubject(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Тема") },
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = s.body,
            onValueChange = { v.updateBody(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Описание") },
            minLines = 3,
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun AttachmentBlockExpressive(
    files: List<String>,
    onAttachClick: () -> Unit,
    onRemoveFile: (String) -> Unit
) {
    ExpressiveSectionCard(title = "Прикрепленные файлы") {
        FilledTonalButton(
            onClick = onAttachClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.AttachFile, null)
            Spacer(Modifier.width(8.dp))
            Text("Выбрать файл")
        }

        files.forEach { fileName ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.AttachFile,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    maxLines = 1
                )
                IconButton(onClick = { onRemoveFile(fileName) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ArbitraryFields(s: CreateApplicationUiState, v: CreateApplicationViewModel) {
    val departments by v.departments.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            "Параметры запроса",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (departments.isNotEmpty()) expanded = it }
        ) {
            OutlinedTextField(
                value = departments.find { it.id == s.selectedDepartmentId }?.name.orEmpty(),
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                label = { Text("Подразделение для обращения") },
                placeholder = { Text("Выберите подразделение") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                shape = RoundedCornerShape(12.dp)
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                departments.forEach { department ->
                    DropdownMenuItem(
                        text = { Text(department.name) },
                        onClick = {
                            v.updateDepartment(department.id)
                            expanded = false
                        }
                    )
                }
            }
        }
        OutlinedTextField(
            value = s.subject,
            onValueChange = { v.updateSubject(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Тематика") },
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = s.body,
            onValueChange = { v.updateBody(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Суть") },
            minLines = 4,
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun CertificateFields(s: CreateApplicationUiState, v: CreateApplicationViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Способ получения",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        listOf("в электронном виде", "лично", "на почтовый адрес").forEach { method ->
            Surface(
                onClick = { v.updateDelivery(method) },
                shape = RoundedCornerShape(12.dp),
                color = if (s.deliveryMethod == method) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(s.deliveryMethod == method, null)
                    Text(method, Modifier.padding(start = 12.dp))
                }
            }
        }
        OutlinedTextField(
            value = s.placeOfDemand,
            onValueChange = { v.updatePlace(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Место предъявления") },
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = s.numCopies,
            onValueChange = { v.updateCopies(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Количество копий") },
            shape = RoundedCornerShape(12.dp)
        )
    }
}

@Composable
fun FinancialFields(s: CreateApplicationUiState, v: CreateApplicationViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            "Банковские реквизиты",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        OutlinedTextField(
            value = s.bankAccount,
            onValueChange = { v.updateBankAccount(it) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Номер счета") },
            shape = RoundedCornerShape(12.dp)
        )
    }
}

fun isAttachmentAllowed(id: String): Boolean = when(id) {
    "arbitrary-request", "financial-support", "changing-personal-data" -> true
    else -> false
}

fun getApplicationTitle(id: String): String = when (id) {
    "accounting" -> "Бухгалтерия"
    "certificate-of-attendance" -> "Справка об обучении"
    "student-status" -> "О прохождении обучения"
    "arbitrary-request" -> "Произвольный запрос"
    "financial-support" -> "Дотация"
    "social-agencies" -> "Справка в соцучреждения"
    "paper-call" -> "Справка-вызов"
    "retake-for-diploma" -> "Пересдача для диплома с отличием"
    "changing-personal-data" -> "Изменение персональных данных"
    "restoring-the-magnetic-pass" -> "Восстановление пропуска"
    "clarification-of-passport-data" -> "Уточнение паспортных данных"
    "state-accreditation" -> "Лицензии и аккредитация"
    "holidays-after-training" -> "Каникулы после обучения"
    "provision-academic-leave" -> "Академический отпуск"
    "exit-academic-leave" -> "Выход из академотпуска"
    "independently-deducted" -> "Отчисление по собственному желанию"
    "extension-attestation" -> "Продление аттестации"
    else -> "Новая заявка"
}
