package com.k0nf1g.ifooddroid

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Tracker.ensureLoaded(this)
        val store = Store(this)
        setContent {
            val scheme = if (isSystemInDarkTheme())
                darkColorScheme(primary = IfoodRed, secondary = IfoodRed)
            else lightColorScheme(primary = IfoodRed, secondary = IfoodRed)
            MaterialTheme(colorScheme = scheme) { App(store) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store) {
    var shifts by remember { mutableStateOf(store.loadShifts()) }
    var rides by remember { mutableStateOf(store.loadRides()) }
    var settings by remember { mutableStateOf(store.loadSettings()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Shift?>(null) }
    var creating by remember { mutableStateOf(false) }
    val context = LocalContext.current

    fun saveShift(s: Shift) {
        shifts = (shifts.filterNot { it.id == s.id } + s).sortedByDescending { it.date }
        store.saveShifts(shifts)
    }

    fun deleteShift(s: Shift) {
        shifts = shifts.filterNot { it.id == s.id }
        rides = rides.filterNot { it.shiftId == s.id }
        store.saveShifts(shifts)
        store.saveRides(rides)
    }

    fun addRide(r: Ride) {
        rides = (listOf(r) + rides)
        store.saveRides(rides)
    }

    fun removeRide(r: Ride) {
        rides = rides.filterNot { it.id == r.id }
        store.saveRides(rides)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("IfoodDroid", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "IfoodDroid: turnos e corridas (CSV)")
                            putExtra(Intent.EXTRA_TEXT, store.toCsv(shifts, rides))
                        }
                        context.startActivity(Intent.createChooser(send, "Exportar dados"))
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
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.TwoWheeler, null) }, label = { Text("Online") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Dashboard, null) }, label = { Text("Resumo") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Insights, null) }, label = { Text("Análise") })
                NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Default.History, null) }, label = { Text("Turnos") })
                NavigationBarItem(tab == 4, { tab = 4 }, { Icon(Icons.Default.Settings, null) }, label = { Text("Ajustes") })
            }
        },
        floatingActionButton = {
            if (tab == 3) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Lançar à mão") },
                    containerColor = IfoodRed,
                    contentColor = Color.White
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> OnlineScreen(
                    shifts, rides, settings,
                    onAddRide = { addRide(it) },
                    onRemoveRide = { removeRide(it) },
                    onFinish = { saveShift(it) }
                )
                1 -> ResumoScreen(shifts, settings)
                2 -> AnaliseScreen(shifts, rides, settings)
                3 -> TurnosScreen(shifts, rides, settings, onClick = { editing = it })
                4 -> AjustesScreen(settings) { settings = it; store.saveSettings(it) }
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
fun OnlineScreen(
    shifts: List<Shift>,
    rides: List<Ride>,
    settings: Settings,
    onAddRide: (Ride) -> Unit,
    onRemoveRide: (Ride) -> Unit,
    onFinish: (Shift) -> Unit
) {
    val context = LocalContext.current
    val track by Tracker.state.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var addingRide by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }
    var permDenied by remember { mutableStateOf(false) }

    LaunchedEffect(track.active) {
        while (track.active) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        permDenied = !ok
        // Fica online mesmo sem GPS: o tempo e as corridas continuam contando.
        Tracker.goOnline(context)
    }

    fun requestOnline() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(perms.toTypedArray())
    }

    val sessionRides = rides.filter { it.shiftId == track.shiftId && track.active }
    val horas = if (track.active) (now - track.startMillis) / 3_600_000.0 else 0.0
    val ganho = sessionRides.sumOf { it.total }
    val custo = track.km * settings.custoPorKm
    val lucro = ganho - custo
    val hoje = daySummary(shifts, settings, LocalDate.now(ZONE))

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!track.active) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Você está offline", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Ao ficar online, o app conta o tempo e mede os km pelo GPS do celular. " +
                            "A cada pedido entregue, toque em \"+ Corrida\" e coloque o valor que o iFood mostrou."
                    )
                    Button(
                        onClick = { requestOnline() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Verde)
                    ) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Ficar online", fontSize = 18.sp)
                    }
                }
            }
            GoalBar("Lucro hoje", hoje.lucro, settings.metaDia)
            val semana = weekSummary(shifts, settings, LocalDate.now(ZONE))
            GoalBar("Lucro na semana", semana.lucro, settings.metaSemana)
            DicaHorario(shifts, rides)
        } else {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Verde.copy(alpha = 0.12f))) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Circle, null, tint = Verde, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ONLINE", fontWeight = FontWeight.Bold, color = Verde)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (track.gpsOk) "GPS ok" else if (permDenied) "Sem GPS" else "Procurando GPS…",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(horasMin(horas), fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text("${track.km.um()} km rodados · ${sessionRides.size} corridas")
                }
            }

            Button(
                onClick = { addingRide = true },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IfoodRed)
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(8.dp))
                Text("Corrida", fontSize = 20.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Ganho", ganho.reais(), Modifier.weight(1f))
                Stat("Custo M10", custo.reais(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Lucro", lucro.reais(), Modifier.weight(1f), color = if (lucro >= 0) Verde else IfoodRed)
                Stat("R$/hora", (if (horas > 0.05) lucro / horas else 0.0).reais(), Modifier.weight(1f))
            }
            GoalBar("Meta do dia (lucro)", hoje.lucro + lucro, settings.metaDia)

            if (sessionRides.isNotEmpty()) {
                SectionTitle("Corridas deste turno")
                sessionRides.forEach { r ->
                    val t = Instant.ofEpochMilli(r.millis).atZone(ZONE)
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(String.format(BR, "%02d:%02d", t.hour, t.minute), fontWeight = FontWeight.SemiBold)
                                Text("${r.km.um()} km" + if (r.gorjeta > 0) " · gorjeta ${r.gorjeta.reais()}" else "",
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text(r.total.reais(), fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onRemoveRide(r) }) { Icon(Icons.Default.Delete, "Apagar corrida") }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { confirmOff = true },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Default.Stop, null)
                Spacer(Modifier.width(8.dp))
                Text("Ficar offline e salvar turno")
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (addingRide) {
        RideDialog(onDismiss = { addingRide = false }) { valor, gorjeta ->
            val km = Tracker.markRide(context)
            val st = Tracker.state.value
            onAddRide(
                Ride(
                    shiftId = st.shiftId,
                    millis = System.currentTimeMillis(),
                    valor = valor, gorjeta = gorjeta, km = km,
                    lat = st.lastLat, lng = st.lastLng
                )
            )
            addingRide = false
        }
    }

    if (confirmOff) {
        AlertDialog(
            onDismissRequest = { confirmOff = false },
            title = { Text("Ficar offline?") },
            text = { Text("O turno vai ser salvo com ${horasMin(horas)}, ${track.km.um()} km e ${sessionRides.size} corridas.") },
            confirmButton = {
                TextButton(onClick = {
                    val final = Tracker.goOffline(context)
                    val end = System.currentTimeMillis()
                    val rs = rides.filter { it.shiftId == final.shiftId }
                    val start = Instant.ofEpochMilli(final.startMillis).atZone(ZONE)
                    onFinish(
                        Shift(
                            id = final.shiftId,
                            date = start.toLocalDate(),
                            turno = Turno.forHour(start.hour),
                            horas = (end - final.startMillis) / 3_600_000.0,
                            entregas = rs.size,
                            ganhos = rs.sumOf { it.valor },
                            gorjetas = rs.sumOf { it.gorjeta },
                            km = final.km,
                            startMillis = final.startMillis,
                            endMillis = end
                        )
                    )
                    confirmOff = false
                }) { Text("Salvar turno") }
            },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Continuar online") } }
        )
    }
}

@Composable
fun DicaHorario(shifts: List<Shift>, rides: List<Ride>) {
    val slots = slotStats(shifts, rides).filter { it.value.horasOnline >= 0.5 }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Melhores horários", fontWeight = FontWeight.Bold)
            if (slots.size < 3) {
                Text(
                    "Ainda sem dados suficientes. Enquanto isso, os picos do delivery costumam ser " +
                        "almoço (11h–14h) e janta (18h30–22h30), com sexta, sábado e domingo à noite mais fortes.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                slots.entries.sortedByDescending { it.value.porHora }.take(3).forEach { (k, v) ->
                    Line("${DIAS[k.dow]} ${k.hour}h–${k.hour + 1}h", v.porHora.reais() + "/h")
                }
            }
        }
    }
}

@Composable
fun RideDialog(onDismiss: () -> Unit, onSave: (Double, Double) -> Unit) {
    var valor by remember { mutableStateOf("") }
    var gorjeta by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova corrida") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Valor da rota (R$)", valor) { valor = it }
                NumField("Gorjeta (R$)", gorjeta) { gorjeta = it }
                Text("Os km e o lugar são pegos do GPS.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = (valor.toNum() ?: 0.0) > 0.0,
                onClick = { onSave(valor.toNum() ?: 0.0, gorjeta.toNum() ?: 0.0) }
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
