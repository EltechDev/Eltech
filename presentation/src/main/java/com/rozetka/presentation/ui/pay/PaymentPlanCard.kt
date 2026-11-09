package com.rozetka.presentation.ui.pay

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rozetka.model.Paygraph
import java.math.BigDecimal

@Composable
fun PaymentPlanCard(paymentPlan: Paygraph, contractLabel: String = "") {
    val sum = paymentAmount(paymentPlan.sum)
    val paid = paymentAmount(paymentPlan.sumPay)
    val isPaid = sum != null && paid != null && sum > BigDecimal.ZERO && paid >= sum
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (paymentPlan.semestr.isNotBlank()) "${paymentPlan.semestr} семестр ${paymentPlan.year}"
                    else listOf(paymentPlan.dateStart, paymentPlan.dateEnd).filter { it.isNotBlank() }.joinToString(" — "),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                Text(listOf(contractLabel, paymentMoney(paymentPlan.sum),
                    paymentPlan.datePlan.takeIf { it.isNotBlank() }?.let { "до $it" }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!isPaid && paymentPlan.sumPay.isNotBlank()) Text("Оплачено: ${paymentMoney(paymentPlan.sumPay)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Surface(shape = RoundedCornerShape(10.dp), color = if (isPaid) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer) {
                Text(if (isPaid) "Оплачено" else "По графику", modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}
