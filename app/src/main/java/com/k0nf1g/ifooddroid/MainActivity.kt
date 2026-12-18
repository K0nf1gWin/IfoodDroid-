package com.k0nf1g.ifooddroid

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Asfalto.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Asfalto.toArgb())
        )
        Tracker.ensureLoaded(this)
        val store = Store(this)
        setContent { IfoodDroidTheme { App(store) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun App(store: Store) {
    var shifts by remember { mutableStateOf(store.loadShifts()) }
    var rides by remember { mutableStateOf(store.loadRides()) }
    var settings by remember { mutableStateOf(store.loadSettings()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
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
        rides = listOf(r) + rides
        store.saveRides(rides)
    }

    fun removeRide(r: Ride) {
        rides = rides.filterNot { it.id == r.id }
        store.saveRides(rides)
    }

    val titulos = listOf("IfoodDroid", "Resumo", "Simulador", "Análise", "Turnos")

    Scaffold(
        containerColor = Asfalto,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (showSettings) "Ajustes" else titulos[tab],
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    if (showSettings) {
                        IconButton(onClick = { showSettings = false }) { Icon(Icons.Default.ArrowBack, "Voltar") }
                    }
                },
                actions = {
                    if (!showSettings) {
                        IconButton(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "IfoodDroid: turnos e corridas (CSV)")
                                putExtra(Intent.EXTRA_TEXT, store.toCsv(shifts, rides))
                            }
                            context.startActivity(Intent.createChooser(send, "Exportar dados"))
                        }) { Icon(Icons.Default.IosShare, contentDescription = "Exportar CSV") }
                        IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Tune, contentDescription = "Ajustes") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Asfalto,
                    titleContentColor = Branco,
                    actionIconContentColor = Neblina,
                    navigationIconContentColor = Branco
                )
            )
        },
        bottomBar = {
            if (!showSettings) {
                NavigationBar(containerColor = AsfaltoClaro) {
                    val itens = listOf(
                        Icons.Default.ElectricMoped to "Online",
                        Icons.Default.Savings to "Resumo",
                        Icons.Default.Calculate to "Simular",
                        Icons.Default.Insights to "Análise",
                        Icons.Default.History to "Turnos"
                    )
                    itens.forEachIndexed { i, (ic, nome) ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(ic, null) },
                            label = { Text(nome, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Asfalto,
                                selectedTextColor = Poste,
                                indicatorColor = Poste,
                                unselectedIconColor = Neblina,
                                unselectedTextColor = Neblina
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (tab == 4 && !showSettings) {
                ExtendedFloatingActionButton(
                    onClick = { creating = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("Lançar turno") },
                    containerColor = Poste,
                    contentColor = Asfalto
                )
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(Asfalto)) {
            if (showSettings) {
                AjustesScreen(settings) { settings = it; store.saveSettings(it) }
            } else when (tab) {
                0 -> OnlineScreen(
                    shifts, rides, settings,
                    onAddRide = { addRide(it) },
                    onRemoveRide = { removeRide(it) },
                    onFinish = { saveShift(it) }
                )
                1 -> ResumoScreen(shifts, settings)
                2 -> SimuladorScreen(rides, settings)
                3 -> AnaliseScreen(shifts, rides, settings)
                4 -> TurnosScreen(shifts, rides, settings, onClick = { editing = it })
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
        while (true) {
            now = System.currentTimeMillis()
            delay(if (track.active) 1000 else 30_000)
        }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        permDenied = !ok
        Tracker.goOnline(context)
    }

    fun requestOnline() {
        val perms = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(perms.toTypedArray())
    }

    val agora = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZONE)
    val sessionRides = if (track.active) rides.filter { it.shiftId == track.shiftId } else emptyList()
    val horas = if (track.active) (now - track.startMillis) / 3_600_000.0 else 0.0
    val ganho = sessionRides.sumOf { it.total }
    val custo = track.km * settings.custoPorKm
    val lucro = ganho - custo
    val hoje = daySummary(shifts, settings, agora.toLocalDate())
    val semana = weekSummary(shifts, settings, agora.toLocalDate())

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!track.active) {
            PlanoCard(agora)

            Gauge(
                progress = if (settings.metaSemana > 0) semana.lucro / settings.metaSemana else 0.0,
                big = semana.lucro.reais(),
                small = "de ${settings.metaSemana.reais()}",
                caption = "lucro nesta semana"
            )

            Button(
                onClick = { requestOnline() },
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Poste, contentColor = Asfalto)
            ) {
                Icon(Icons.Default.PowerSettingsNew, null)
                Spacer(Modifier.width(10.dp))
                Text("Ficar online", style = Painel, fontSize = 22.sp)
            }
            Text(
                "Conta o tempo e mede os km pelo GPS. A cada entrega, toque em Corrida e digite o valor do iFood.",
                color = Neblina, fontSize = 13.sp
            )

            Bloco {
                GoalBar("Lucro do mês", monthSummary(shifts, settings, java.time.YearMonth.from(agora)).lucro, settings.metaLivre)
            }
            DicaHorario(shifts, rides)
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Lucro))
                Spacer(Modifier.width(8.dp))
                Text("Online", color = Lucro, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        track.gpsOk -> "GPS ok"
                        permDenied -> "Sem GPS: km não são medidos"
                        else -> "Procurando GPS…"
                    },
                    color = Neblina, fontSize = 13.sp
                )
            }

            Gauge(
                progress = if (settings.metaDia > 0) (hoje.lucro + lucro) / settings.metaDia else 0.0,
                big = horasMin(horas),
                small = lucro.reais(),
                caption = "${track.km.um()} km · ${sessionRides.size} corridas\nmeta do dia ${settings.metaDia.reais()}"
            )

            Button(
                onClick = { addingRide = true },
                modifier = Modifier.fillMaxWidth().height(72.dp),
                shape = RoundedCornerShape(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Poste, contentColor = Asfalto)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(8.dp))
                Text("Corrida", style = Painel, fontSize = 26.sp)
            }

            StatRow(
                Triple("ganho", ganho.reais(), null),
                Triple("custo M10", custo.reais(), null),
                Triple("por hora", (if (horas > 0.05) lucro / horas else 0.0).reais(), if (lucro >= 0) Lucro else Alerta)
            )

            slotAgora(agora)?.let { s ->
                val fim = agora.toLocalDate().atTime(s.end)
                val resta = Duration.between(agora, fim).toMinutes()
                Text("Turno do plano: ${s.label} · faltam ${resta / 60}h${String.format(BR, "%02d", resta % 60)}",
                    color = Poste, fontSize = 14.sp)
            }

            if (sessionRides.isNotEmpty()) {
                SectionTitle("Corridas deste turno")
                Bloco(padding = 6.dp) {
                    sessionRides.forEachIndexed { i, r ->
                        if (i > 0) HorizontalDivider(color = Faixa, modifier = Modifier.padding(horizontal = 10.dp))
                        val t = Instant.ofEpochMilli(r.millis).atZone(ZONE)
                        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(String.format(BR, "%02d:%02d", t.hour, t.minute), style = Painel, fontSize = 18.sp,
                                color = Neblina, modifier = Modifier.width(56.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.total.reais(), style = Painel, fontSize = 20.sp, color = Branco)
                                Text("${r.km.um()} km" + if (r.gorjeta > 0) " · gorjeta ${r.gorjeta.reais()}" else "",
                                    color = Neblina, fontSize = 12.sp)
                            }
                            IconButton(onClick = { onRemoveRide(r) }) {
                                Icon(Icons.Default.Close, "Apagar corrida", tint = Neblina)
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { confirmOff = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(26.dp)
            ) {
                Icon(Icons.Default.Stop, null, tint = Alerta)
                Spacer(Modifier.width(8.dp))
                Text("Ficar offline e salvar turno", color = Branco)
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
            containerColor = AsfaltoClaro,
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
                }) { Text("Salvar turno", color = Poste) }
            },
            dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Continuar online", color = Neblina) } }
        )
    }
}

/** Mostra o próximo horário do plano de janeiro. */
@Composable
fun PlanoCard(agora: LocalDateTime) {
    val noTurno = slotAgora(agora)
    val (quando, slot) = proximoSlot(agora)
    Bloco {
        if (noTurno != null) {
            Text("Agora é horário do seu plano", color = Poste, fontWeight = FontWeight.SemiBold)
            Text(noTurno.label, style = Painel, fontSize = 26.sp, color = Branco)
        } else {
            Text(
                if (agora.toLocalDate().isBefore(INICIO_PLANO)) "Seu plano começa em janeiro" else "Próximo turno",
                color = Neblina, fontSize = 14.sp
            )
            val dia = quando.toLocalDate()
            val quandoTxt = when (dia) {
                agora.toLocalDate() -> "Hoje"
                agora.toLocalDate().plusDays(1) -> "Amanhã"
                else -> dia.dayOfWeek.getDisplayName(TextStyle.FULL, BR).replaceFirstChar { it.uppercase() } +
                    ", " + dia.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"))
            }
            Text("$quandoTxt, ${slot.label.substringAfter(' ')}", style = Painel, fontSize = 26.sp, color = Branco)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PLANO.forEach { s ->
                val ativo = s == noTurno || (noTurno == null && s == slot)
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp))
                        .background(if (ativo) Poste else Faixa)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        "${DIAS[s.dow.value]} ${s.start.hour}h",
                        fontSize = 12.sp, color = if (ativo) Asfalto else Neblina, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun DicaHorario(shifts: List<Shift>, rides: List<Ride>) {
    val slots = slotStats(shifts, rides).filter { it.value.horasOnline >= 0.5 }
    Bloco {
        Text("Onde você ganha mais", style = Painel, fontSize = 18.sp, color = Branco)
        Spacer(Modifier.height(4.dp))
        if (slots.size < 3) {
            Text(
                "Depois de alguns turnos, aqui aparecem os seus melhores horários. Por enquanto, os picos do " +
                    "delivery são o almoço (11h–14h) e a janta (18h30–22h30), com sexta, sábado e domingo à noite mais fortes.",
                color = Neblina, fontSize = 13.sp
            )
        } else {
            slots.entries.sortedByDescending { it.value.porHora }.take(3).forEach { (k, v) ->
                Line("${DIAS[k.dow]} ${k.hour}h–${k.hour + 1}h", v.porHora.reais() + "/h")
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
        containerColor = AsfaltoClaro,
        title = { Text("Nova corrida") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Valor da rota (R$)", valor) { valor = it }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7.0, 8.5, 10.0).forEach { v ->
                        AssistChip(onClick = { valor = v.toInput() }, label = { Text(v.reais()) })
                    }
                }
                NumField("Gorjeta (R$)", gorjeta) { gorjeta = it }
                Text("Os km e o lugar vêm do GPS.", color = Neblina, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(
                enabled = (valor.toNum() ?: 0.0) > 0.0,
                onClick = { onSave(valor.toNum() ?: 0.0, gorjeta.toNum() ?: 0.0) }
            ) { Text("Salvar corrida", color = Poste) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Neblina) } }
    )
}
