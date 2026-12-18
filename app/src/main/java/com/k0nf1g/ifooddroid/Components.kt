package com.k0nf1g.ifooddroid

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

val BR: Locale = Locale("pt", "BR")
private val moeda: NumberFormat = NumberFormat.getCurrencyInstance(BR)
fun Double.reais(): String = moeda.format(this)
fun Double.um(): String = String.format(BR, "%.1f", this)
val dataFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

val IfoodRed = Color(0xFFEA1D2C)
val Verde = Color(0xFF1B8A3A)

fun String.toNum(): Double? = trim().replace(',', '.').toDoubleOrNull()
fun Double.toInput(): String = if (this == 0.0) "" else
    (if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()).replace('.', ',')

fun horasMin(h: Double): String {
    val m = (h * 60).toLong()
    return String.format(BR, "%dh%02d", m / 60, m % 60)
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color? = null) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                value, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = color ?: MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 10.dp))
}

@Composable
fun Line(left: String, right: String, bold: Boolean = false, rightColor: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(left, Modifier.weight(1f), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(
            right, fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = rightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun GoalBar(label: String, atual: Double, meta: Double) {
    val pct = if (meta > 0) (atual / meta).coerceIn(0.0, 1.0) else 0.0
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text("${atual.reais()} / ${meta.reais()}", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { pct.toFloat() },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = if (pct >= 1.0) Verde else IfoodRed
        )
    }
}

@Composable
fun NumField(label: String, value: String, integer: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (!integer && (it == ',' || it == '.')) }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}
