package com.k0nf1g.ifooddroid

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// ======================= RESUMO =======================

@Composable
fun ResumoScreen(shifts: List<Shift>, settings: Settings) {
    var month by remember { mutableStateOf(YearMonth.now(ZONE)) }
    val m = monthSummary(shifts, settings, month)
    val falta = (settings.metaLivre - m.lucro).coerceAtLeast(0.0)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Lucro do mês", style = MaterialTheme.typography.labelLarge)
                Text(m.lucro.reais(), style = Painel, fontSize = 44.sp,
                    color = if (m.lucro >= 0) Verde else IfoodRed)
                GoalBar("Meta do mês", m.lucro, settings.metaLivre)
                Text(if (falta > 0) "Faltam ${falta.reais()}" else "Meta batida! 🎉", fontWeight = FontWeight.SemiBold)
                if (falta > 0 && m.lucroPorHora > 0) {
                    Text("No seu ritmo (${m.lucroPorHora.reais()}/h), faltam umas ${horasMin(falta / m.lucroPorHora)} online.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("De onde vem e para onde vai", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Line("Ganhos (rotas + gorjetas)", m.ganho.reais())
                Line("Energia (${m.km.um()} km)", "- " + (m.km * settings.energiaPorKm).reais())
                Line("Desgaste da M10", "- " + (m.km * settings.desgastePorKm).reais())
                if (settings.custoFixoMes > 0) Line("Custos fixos", "- " + m.custoFixo.reais())
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Line("Lucro", m.lucro.reais(), bold = true, rightColor = if (m.lucro >= 0) Verde else IfoodRed)
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Lucro/hora", m.lucroPorHora.reais(), Modifier.weight(1f))
            Stat("R$/entrega", m.porEntrega.reais(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat("Horas", horasMin(m.horas), Modifier.weight(1f))
            Stat("Entregas", m.entregas.toString(), Modifier.weight(1f))
            Stat("Km", m.km.um(), Modifier.weight(1f))
        }

        SectionTitle("Metas")
        val w = weekSummary(shifts, settings, LocalDate.now(ZONE))
        val d = daySummary(shifts, settings, LocalDate.now(ZONE))
        GoalBar("Hoje", d.lucro, settings.metaDia)
        GoalBar("Esta semana", w.lucro, settings.metaSemana)
        GoalBar("Este mês", monthSummary(shifts, settings, YearMonth.now(ZONE)).lucro, settings.metaLivre)
        Spacer(Modifier.height(24.dp))
    }
}

// ======================= ANÁLISE =======================

@Composable
fun AnaliseScreen(shifts: List<Shift>, rides: List<Ride>, settings: Settings) {
    val context = LocalContext.current
    val stats = rideStats(rides)
    val slots = slotStats(shifts, rides)
    val porHora = byHour(slots)
    val porDia = byDow(slots)
    val regs = regions(rides)
    val turnos = porHoraPorTurno(shifts)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle("Preço das corridas")
        if (stats == null) {
            Text("Registre corridas no modo online para ver as médias.", style = MaterialTheme.typography.bodySmall)
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Line("Corridas registradas", stats.n.toString())
                    Line("Valor médio", stats.media.reais(), bold = true)
                    Line("Valor do meio (mediana)", stats.mediana.reais())
                    Line("Menor / maior", "${stats.min.reais()} / ${stats.max.reais()}")
                    Line("Gorjeta média", stats.mediaGorjeta.reais())
                    if (stats.porKm > 0) {
                        Line("Média por km", stats.porKm.reais() + "/km")
                        Line("Km médio por corrida", stats.kmMedio.um() + " km")
                        val custo = stats.kmMedio * settings.custoPorKm
                        Line("Custo médio da M10 por corrida", custo.reais())
                    }
                    if (stats.curtas > 0) Line("Curtas (até 3 km)", stats.curtas.reais())
                    if (stats.medias > 0) Line("Médias (3 a 6 km)", stats.medias.reais())
                    if (stats.longas > 0) Line("Longas (acima de 6 km)", stats.longas.reais())
                }
            }
        }

        SectionTitle("Melhores horários (lucro por hora online)")
        val top = slots.filter { it.value.horasOnline >= 0.5 }.entries.sortedByDescending { it.value.porHora }.take(6)
        if (top.isEmpty()) {
            Text("Use o modo online em horários diferentes para o app descobrir onde você ganha mais.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    top.forEachIndexed { i, (k, v) ->
                        Line("${i + 1}. ${DIAS[k.dow]} ${k.hour}h–${k.hour + 1}h  (${v.corridas} corridas)", v.porHora.reais() + "/h", bold = i == 0)
                    }
                }
            }
        }

        if (porHora.isNotEmpty()) {
            SectionTitle("Por hora do dia")
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    val max = porHora.values.maxOf { it.porHora }.coerceAtLeast(1.0)
                    porHora.toSortedMap().forEach { (h, v) ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(String.format(Locale.US, "%02dh", h), Modifier.width(40.dp))
                            LinearProgressIndicator(
                                progress = { (v.porHora / max).toFloat() },
                                modifier = Modifier.weight(1f).height(8.dp),
                                color = Poste, trackColor = Faixa
                            )
                            Text(v.porHora.reais(), Modifier.width(92.dp).padding(start = 8.dp), fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        if (porDia.isNotEmpty()) {
            SectionTitle("Por dia da semana")
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    porDia.toSortedMap().forEach { (d, v) ->
                        Line("${DIAS[d]} · ${horasMin(v.horasOnline)} online · ${v.corridas} corridas", v.porHora.reais() + "/h")
                    }
                }
            }
        }

        SectionTitle("Por turno (todo o histórico)")
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                val melhor = turnos.filterValues { it > 0 }.maxByOrNull { it.value }?.key
                Turno.entries.forEach { t ->
                    Line(t.label + if (t == melhor) "  ⭐" else "", turnos[t]!!.reais() + "/h")
                }
            }
        }

        SectionTitle("Regiões onde mais saiu corrida")
        if (regs.isEmpty()) {
            Text("As regiões aparecem quando você registra corridas com o GPS ligado.",
                style = MaterialTheme.typography.bodySmall)
        } else {
            regs.take(8).forEachIndexed { i, r ->
                Card(Modifier.fillMaxWidth().clickable {
                    val uri = Uri.parse("geo:${r.lat},${r.lng}?q=${r.lat},${r.lng}(Região ${i + 1})")
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (e: Exception) { }
                }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Place, null, tint = Poste)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Região ${i + 1}: ${r.corridas} corridas", fontWeight = FontWeight.SemiBold)
                            Text("Média ${r.media.reais()} · toque para abrir no mapa", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        SectionTitle("Referência do iFood")
        Text(
            "Mínimo por rota em 2025: R$ 7,00 de bike (até 4 km) e R$ 7,50 de moto, + R$ 1,50 por km a mais " +
                "e R$ 3 por pedido extra na mesma rota. Confira no app do iFood se mudou.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ======================= TURNOS =======================

@Composable
fun TurnosScreen(shifts: List<Shift>, rides: List<Ride>, settings: Settings, onClick: (Shift) -> Unit) {
    if (shifts.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Nenhum turno ainda.\nUse o modo online ou lance um turno à mão.", modifier = Modifier.padding(24.dp))
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(shifts, key = { it.id }) { s ->
            val custo = s.km * settings.custoPorKm
            val lucro = s.total - custo
            Card(Modifier.fillMaxWidth().clickable { onClick(s) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            s.date.format(dataFmt) + " · " +
                                s.date.dayOfWeek.getDisplayName(TextStyle.SHORT, BR) + " · " + s.turno.label +
                                if (s.viaGps) "  📍" else "",
                            fontWeight = FontWeight.SemiBold
                        )
                        Text("${horasMin(s.horas)} · ${s.entregas} entregas · ${s.km.um()} km",
                            style = MaterialTheme.typography.bodySmall)
                        Text("Custo M10 ${custo.reais()}", style = MaterialTheme.typography.bodySmall)
                        if (s.obs.isNotBlank()) Text(s.obs, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(lucro.reais(), fontWeight = FontWeight.Bold, color = if (lucro >= 0) Verde else IfoodRed)
                        Text(
                            (if (s.horas > 0) lucro / s.horas else 0.0).reais() + "/h",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

// ======================= AJUSTES =======================

@Composable
fun AjustesScreen(settings: Settings, onChange: (Settings) -> Unit) {
    var meta by remember { mutableStateOf(settings.metaLivre.toInput()) }
    var dias by remember { mutableStateOf(settings.diasPorSemana.toString()) }
    var bateria by remember { mutableStateOf(settings.bateriaKwh.toInput()) }
    var autonomia by remember { mutableStateOf(settings.autonomiaKm.toInput()) }
    var tarifa by remember { mutableStateOf(settings.tarifaKwh.toInput()) }
    var desgaste by remember { mutableStateOf(settings.desgastePorKm.toInput()) }
    var fixo by remember { mutableStateOf(settings.custoFixoMes.toInput()) }
    var salvo by remember { mutableStateOf(false) }

    val preview = Settings(
        metaLivre = meta.toNum() ?: settings.metaLivre,
        diasPorSemana = dias.toIntOrNull()?.coerceIn(1, 7) ?: settings.diasPorSemana,
        bateriaKwh = bateria.toNum() ?: settings.bateriaKwh,
        autonomiaKm = autonomia.toNum() ?: settings.autonomiaKm,
        tarifaKwh = tarifa.toNum() ?: settings.tarifaKwh,
        desgastePorKm = desgaste.toNum() ?: 0.0,
        custoFixoMes = fixo.toNum() ?: 0.0
    )

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionTitle("Metas")
        NumField("Lucro que quero no mês (R$)", meta) { meta = it; salvo = false }
        NumField("Dias que rodo por semana", dias, integer = true) { dias = it; salvo = false }
        Text("Meta por semana: ${preview.metaSemana.reais()} · por dia rodado: ${preview.metaDia.reais()}",
            style = MaterialTheme.typography.bodySmall)

        SectionTitle("Custos da M10 Brabinha")
        NumField("Bateria (kWh) — 60V × 20Ah = 1,2", bateria) { bateria = it; salvo = false }
        NumField("Autonomia real (km por carga)", autonomia) { autonomia = it; salvo = false }
        NumField("Tarifa de luz (R$ por kWh)", tarifa) { tarifa = it; salvo = false }
        NumField("Desgaste por km (pneu, freio, bateria)", desgaste) { desgaste = it; salvo = false }
        NumField("Custos fixos por mês (internet, bag…)", fixo) { fixo = it; salvo = false }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Line("Carga completa", preview.custoCargaCompleta.reais())
                Line("Energia por km", String.format(BR, "R$ %.3f", preview.energiaPorKm))
                Line("Custo total por km", String.format(BR, "R$ %.3f", preview.custoPorKm), bold = true)
            }
        }
        Text(
            "A tarifa está na sua conta da CPFL (valor total ÷ kWh consumidos). " +
                "Para a autonomia, anote quantos km você roda até a bateria acabar. " +
                "O desgaste é uma estimativa: ajuste quando trocar pneu ou pastilha.",
            style = MaterialTheme.typography.bodySmall
        )

        Button(
            onClick = { onChange(preview); salvo = true },
            colors = ButtonDefaults.buttonColors(containerColor = Poste, contentColor = Asfalto),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (salvo) "Salvo ✓" else "Salvar ajustes") }

        Text(
            "Seus dados e sua localização ficam só neste celular. Nada é enviado para ninguém. " +
                "Use o botão de compartilhar no topo para exportar em CSV.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ======================= LANÇAR / EDITAR TURNO =======================

@Composable
fun ShiftDialog(
    initial: Shift?,
    onDismiss: () -> Unit,
    onSave: (Shift) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now(ZONE)) }
    var turno by remember { mutableStateOf(initial?.turno ?: Turno.forHour(java.time.LocalTime.now(ZONE).hour)) }
    var horas by remember { mutableStateOf(initial?.horas?.let { String.format(Locale.US, "%.2f", it).replace('.', ',') } ?: "") }
    var entregas by remember { mutableStateOf(initial?.entregas?.toString() ?: "") }
    var ganhos by remember { mutableStateOf(initial?.ganhos?.toInput() ?: "") }
    var gorjetas by remember { mutableStateOf(initial?.gorjetas?.toInput() ?: "") }
    var km by remember { mutableStateOf(initial?.km?.let { String.format(Locale.US, "%.1f", it).replace('.', ',') } ?: "") }
    var obs by remember { mutableStateOf(initial?.obs ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Lançar turno" else "Editar turno") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    DatePickerDialog(context, { _, y, mo, d -> date = LocalDate.of(y, mo + 1, d) },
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
                NumField("Horas online", horas) { horas = it }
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
                        obs = obs.trim(),
                        startMillis = initial?.startMillis ?: 0L,
                        endMillis = initial?.endMillis ?: 0L
                    )
                )
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Excluir", color = Alerta) }
                }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir turno?") },
            text = { Text("O turno e as corridas dele serão apagados. Isso não pode ser desfeito.") },
            confirmButton = { TextButton(onClick = onDelete) { Text("Excluir", color = Alerta) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}
