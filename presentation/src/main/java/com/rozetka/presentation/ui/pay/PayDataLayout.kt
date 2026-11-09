package com.rozetka.presentation.ui.pay

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rozetka.model.PayModel
import com.rozetka.presentation.R
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

internal fun paymentAmount(raw: String): BigDecimal? = raw
    .replace(Regex("[\\s\\u00a0\\u202f₽]"), "")
    .replace("руб.", "").replace(',', '.').toBigDecimalOrNull()

internal fun paymentMoney(raw: String): String = paymentAmount(raw)?.let {
    NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU")).apply {
        maximumFractionDigits = 2
    }.format(it) + " ₽"
} ?: raw.ifBlank { "—" }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayDataLayout(data: PayModel, contentPadding: PaddingValues) {
    val education = data.contracts.education
    val dormitory = data.contracts.dormitory
    val contracts = education + dormitory
    var total by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val student = contracts.firstOrNull()
    val groups = listOf("Обучение" to education, "Общежитие" to dormitory)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (student == null) {
            item {
                Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    Text("У вас нет активных договоров", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            item {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text(student.student.split(' ').filter { it.isNotBlank() }.take(2).map { it.first() }.joinToString(""),
                                modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(student.student.ifBlank { student.userFio }, style = MaterialTheme.typography.titleSmall)
                            if (student.userEmail.isNotBlank()) Text(student.userEmail, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            dormitory.firstOrNull()?.let { dorm ->
                                Text("Общежитие № ${dorm.dormNum}, комната ${dorm.dormRoom}", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf("Текущий", "Общий").forEachIndexed { index, label ->
                                SegmentedButton(selected = total == (index == 1), onClick = { total = index == 1 },
                                    shape = SegmentedButtonDefaults.itemShape(index, 2)) { Text(label) }
                            }
                        }
                        Text(if (total) "Общий баланс по договорам" else "Баланс на текущую дату",
                            style = MaterialTheme.typography.labelLarge)
                        val balances = contracts.map { if (total) it.balance else it.balanceCurrdate }
                        val parsed = balances.map(::paymentAmount)
                        Text(if (parsed.all { it != null }) paymentMoney(parsed.filterNotNull().fold(BigDecimal.ZERO, BigDecimal::add).toPlainString()) else "—",
                            style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                        groups.filter { it.second.isNotEmpty() }.forEach { (title, entries) ->
                            val amounts = entries.map { paymentAmount(if (total) it.balance else it.balanceCurrdate) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(if (amounts.all { it != null }) paymentMoney(amounts.filterNotNull().fold(BigDecimal.ZERO, BigDecimal::add).toPlainString()) else "—",
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            item { Text("Договоры", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(education) { DormitoryCard(it, isEducation = true) }
            items(dormitory) { DormitoryCard(it) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Платежи по договору", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Все", "Обучение", "Общежитие").forEachIndexed { index, label ->
                            FilterChip(selected = filter == index, onClick = { filter = index }, label = { Text(label) })
                        }
                    }
                }
            }
            val selectedGroups = groups.filterIndexed { index, _ -> filter == 0 || filter == index + 1 }
            val plans = selectedGroups.flatMap { (title, entries) -> entries.flatMap { contract ->
                contract.paygraph.map { Triple(title, contract.number, it) }
            } }
            if (plans.isEmpty()) item {
                Text("График платежей отсутствует", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(plans) { (title, number, plan) -> PaymentPlanCard(plan, "$title · № $number") }
        }
    }
}
