package com.k0nf1g.ifooddroid

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val BR = Locale("pt", "BR")
private val moeda: NumberFormat = NumberFormat.getCurrencyInstance(BR)
fun Double.reais(): String = moeda.format(this)
fun Double.um(): String = String.format(BR, "%.1f", this)
private val dataFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private val IfoodRed = Color(0xFFEA1D2C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(this)
        setContent {
            val scheme = if (androidx.compose.foundation.isSystemInDarkTheme())
                darkColorScheme(primary = IfoodRed, secondary = IfoodRed)
            else lightColorScheme(primary = IfoodRed, secondary = IfoodRed)
            MaterialTheme(colorScheme = scheme) {
                App(store)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store) {
    var shifts by remember { mutableStateOf(store.loadShifts()) }
    var settings by remember { mutableStateOf(store.loadSettings()) }
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Shift?>(null) }
    var creating by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun saveShift(s: Shift) {
        val list = shifts.filterNot { it.id == s.id } + s
        shifts = list.sortedByDescending { it.date }
        store.saveShifts(shifts)
    }

    fun deleteShift(s: Shift) {
        shifts = shifts.filterNot { it.id == s.id }
        store.saveShifts(shifts)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("IfoodDroid", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Turnos IfoodDroid (CSV)")
                            putExtra(Intent.EXTRA_TEXT, store.toCsv(shifts))
                        }
                        context.startActivity(Intent.createChooser(send, "Exportar turnos"))
                    }) { Icon(Icons.Default.Share, contentDescription = "Exportar CSV") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = IfoodRed,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Dashboard, null) }, label = { Text("Resumo") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.List, null) }, label = { Text("Turnos") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Settings, null) }, label = { Text("Ajustes") })
            }
        },
        floatingActionButton = {
            if (tab != 2) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Novo turno") },
                    containerColor = IfoodRed,
                    contentColor = Color.White
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> ResumoScreen(shifts, settings)
                1 -> TurnosScreen(shifts, onClick = { editing = it })
                2 -> AjustesScreen(settings) { settings = it; store.saveSettings(it) }
            }
        }
    }

    if (creating) {
        ShiftDialog(null, onDismiss = { creating = false }, onSave = { saveShift(it); creating = false })
    }
    editing?.let { s ->
        ShiftDialog(
            s,
            onDismiss = { editing = null },
            onSave = { saveShift(it); editing = null },
            onDelete = { deleteShift(s); editing = null }
        )
    }
}

@Composable
fun ResumoScreen(shifts: List<Shift>, settings: Settings) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val sum = summarize(shifts, month)
    val livre = sum.ganho - settings.reservaDesgaste
    val falta = (settings.metaBruta - sum.ganho).coerceAtLeast(0.0)
    val pct = if (settings.metaBruta > 0) (sum.ganho / settings.metaBruta).coerceIn(0.0, 1.0) else 0.0
    val porTurno = porHoraPorTurno(shifts)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Default.ChevronLeft, "Mês anterior") }
            Text(
                month.month.getDisplayName(TextStyle.FULL, BR).replaceFirstChar { it.uppercase() } + " " + month.year,
                Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
            IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Default.ChevronRight, "Próximo mês") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ganho no mês", style = MaterialTheme.typography.labelLarge)
                Text(sum.ganho.reais(), fontSize = 32.sp, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { pct.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(10.dp),
                    color = IfoodRed
                )
                Text("${(pct * 100).toInt()}% da meta bruta de ${settings.metaBruta.reais()}")
                Text(
                    if (falta > 0) "Faltam ${falta.reais()}" else "Meta batida! 🎉",
                    fontWeight = FontWeight.SemiBold
                )
                Text("Livre (tirando desgaste): ${livre.reais()}")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("R$ / hora", sum.porHora.reais(), Modifier.weight(1f))
            Stat("R$ / entrega", sum.porEntrega.reais(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Horas", sum.horas.um(), Modifier.weight(1f))
            Stat("Entregas", sum.entregas.toString(), Modifier.weight(1f))
            Stat("Km", sum.km.um(), Modifier.weight(1f))
        }

        Text("Qual turno rende mais (geral)", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
        val melhor = porTurno.filterValues { it > 0 }.maxByOrNull { it.value }?.key
        Turno.entries.forEach { t ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.label + if (t == melhor) "  ⭐" else "", Modifier.weight(1f))
                    Text(porTurno[t]!!.reais() + "/h", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TurnosScreen(shifts: List<Shift>, onClick: (Shift) -> Unit) {
    if (shifts.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nenhum turno ainda.\nToque em \"Novo turno\" depois de rodar.", modifier = Modifier.padding(24.dp))
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(shifts, key = { it.id }) { s ->
            Card(Modifier.fillMaxWidth().clickable { onClick(s) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.date.format(dataFmt) + " · " +
                                s.date.dayOfWeek.getDisplayName(TextStyle.SHORT, BR) + " · " + s.turno.label,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("${s.horas.um()} h · ${s.entregas} entregas · ${s.km.um()} km",
                            style = MaterialTheme.typography.bodySmall)
                        if (s.obs.isNotBlank()) Text(s.obs, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(s.total.reais(), fontWeight = FontWeight.Bold)
                        Text(s.porHora.reais() + "/h", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun AjustesScreen(settings: Settings, onChange: (Settings) -> Unit) {
    var meta by remember { mutableStateOf(settings.metaLivre.toInput()) }
    var reserva by remember { mutableStateOf(settings.reservaDesgaste.toInput()) }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Metas", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        NumField("Meta do mês (livre), R$", meta) { meta = it }
        NumField("Reserva para desgaste por mês, R$", reserva) { reserva = it }
        Button(onClick = {
            onChange(Settings(meta.toNum() ?: settings.metaLivre, reserva.toNum() ?: settings.reservaDesgaste))
        }, colors = ButtonDefaults.buttonColors(containerColor = IfoodRed)) { Text("Salvar") }
        Text(
            "A meta bruta é a meta livre + a reserva. O app guarda tudo só no seu celular. " +
                "Use o botão de compartilhar no topo para exportar os turnos em CSV.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun ShiftDialog(
    initial: Shift?,
    onDismiss: () -> Unit,
    onSave: (Shift) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now()) }
    var turno by remember { mutableStateOf(initial?.turno ?: defaultTurno()) }
    var horas by remember { mutableStateOf(initial?.horas?.toInput() ?: "") }
    var entregas by remember { mutableStateOf(initial?.entregas?.toString() ?: "") }
    var ganhos by remember { mutableStateOf(initial?.ganhos?.toInput() ?: "") }
    var gorjetas by remember { mutableStateOf(initial?.gorjetas?.toInput() ?: "") }
    var km by remember { mutableStateOf(initial?.km?.toInput() ?: "") }
    var obs by remember { mutableStateOf(initial?.obs ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Novo turno" else "Editar turno") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                        date.year, date.monthValue - 1, date.dayOfMonth).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.CalendarMonth, null)
                    Spacer(Modifier.width(8.dp))
                    Text(date.format(dataFmt) + " (" + date.dayOfWeek.getDisplayName(TextStyle.SHORT, BR) + ")")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Turno.entries.forEach { t ->
                        FilterChip(selected = turno == t, onClick = { turno = t }, label = { Text(t.label) })
                    }
                }
                NumField("Horas rodadas", horas) { horas = it }
                NumField("Entregas", entregas, integer = true) { entregas = it }
                NumField("Ganhos do iFood (R$)", ganhos) { ganhos = it }
                NumField("Gorjetas (R$)", gorjetas) { gorjetas = it }
                NumField("Km rodados", km) { km = it }
                OutlinedTextField(obs, { obs = it }, label = { Text("Obs. (chuva, promoção...)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    Shift(
                        id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                        date = date, turno = turno,
                        horas = horas.toNum() ?: 0.0,
                        entregas = entregas.toIntOrNull() ?: 0,
                        ganhos = ganhos.toNum() ?: 0.0,
                        gorjetas = gorjetas.toNum() ?: 0.0,
                        km = km.toNum() ?: 0.0,
                        obs = obs.trim()
                    )
                )
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Excluir", color = IfoodRed) }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir turno?") },
            text = { Text("Isso não pode ser desfeito.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Excluir", color = IfoodRed) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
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

private fun defaultTurno(): Turno {
    val h = java.time.LocalTime.now().hour
    return when {
        h < 15 -> Turno.ALMOCO
        h < 18 -> Turno.TARDE
        else -> Turno.NOITE
    }
}

fun String.toNum(): Double? = trim().replace(',', '.').toDoubleOrNull()
fun Double.toInput(): String = if (this == 0.0) "" else
    (if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()).replace('.', ',')
