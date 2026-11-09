package com.rozetka.presentation.ui.pay

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.rozetka.model.Dormitory
import com.rozetka.presentation.R
import com.rozetka.presentation.util.shareImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DormitoryCard(dormitory: Dormitory, isEducation: Boolean = false) {
    var expanded by rememberSaveable(dormitory.id) { mutableStateOf(true) }
    var showPayment by rememberSaveable(dormitory.id) { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val qr = dormitory.qrCurrent.ifBlank { dormitory.qrTotal }
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(onClick = { expanded = !expanded }, color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                        Icon(if (isEducation) Icons.Default.School else Icons.Default.Home,
                            contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(10.dp).size(24.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("${if (isEducation) "Обучение" else "Общежитие"} № ${dormitory.number}",
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (dormitory.createDate.isNotBlank()) Text("от ${dormitory.createDate}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Свернуть договор" else "Развернуть договор")
                }
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Реквизиты договора", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ContractDetail("Номер", dormitory.number)
                    ContractDetail("Дата", dormitory.createDate)
                    ContractDetail(if (isEducation) "Срок обучения" else "Проживание",
                        listOf(dormitory.startDate, dormitory.endDatePlan).filter { it.isNotBlank() }.joinToString(" — "))
                    if (!isEducation) ContractDetail("Комната", listOf(dormitory.dormNum, dormitory.dormRoom)
                        .filter { it.isNotBlank() }.joinToString(", "))
                    ContractDetail("Баланс", paymentMoney(dormitory.balance))
                    if (dormitory.file.startsWith("https://") || dormitory.file.startsWith("http://")) {
                        TextButton(onClick = {
                            try {
                                uriHandler.openUri(dormitory.file)
                            } catch (_: IllegalArgumentException) {
                                Toast.makeText(context, "Не удалось открыть договор", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.download_contract_button))
                        }
                    }
                }
            }
            Button(onClick = { showPayment = true }, enabled = qr.isNotBlank(),
                modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (qr.isBlank()) "QR-код недоступен" else "Оплатить по договору")
            }
        }
    }
    if (showPayment) {
        ModalBottomSheet(onDismissRequest = { showPayment = false }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp).navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.qr_payment_title), style = MaterialTheme.typography.headlineSmall)
                Text("Договор № ${dormitory.number}", style = MaterialTheme.typography.bodyMedium)
                Surface(color = Color.White, shape = RoundedCornerShape(24.dp)) {
                    AsyncImage(model = qr, contentDescription = stringResource(R.string.qr_code_content_description),
                        modifier = Modifier.size(260.dp).padding(20.dp))
                }
                Text(stringResource(R.string.qr_code_instruction), textAlign = TextAlign.Center)
                OutlinedButton(onClick = { shareImage(context, qr) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.share_button))
                }
            }
        }
    }
}

@Composable
private fun ContractDetail(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, modifier = Modifier.weight(1.4f), style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End)
    }
}
