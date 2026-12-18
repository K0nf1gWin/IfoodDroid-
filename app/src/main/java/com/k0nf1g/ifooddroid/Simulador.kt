package com.k0nf1g.ifooddroid

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Simulador: mexe nos números e vê quanto o plano rende.
 * Começa com o plano de janeiro (10h30 por semana) e com as suas médias, quando houver.
 */
@Composable
fun SimuladorScreen(rides: List<Ride>, settings: Settings) {
    val stats = remember(rides) { rideStats(rides) }

    var horasSemana by remember { mutableFloatStateOf(HORAS_SEMANA_PLANO.toFloat()) }
    var rotasHora by remember { mutableFloatStateOf(2.2f) }
    var valorRota by remember { mutableFloatStateOf((stats?.media ?: 8.5).toFloat()) }
    var gorjeta by remember { mutableFloatStateOf((stats?.mediaGorjeta ?: 0.5).toFloat()) }
    var kmRota by remember { mutableFloatStateOf(if ((stats?.kmMedio ?: 0.0) > 0.5) stats!!.kmMedio.toFloat() else 4f) }
    var chuva by remember { mutableStateOf(false) }

    val fatorChuva = if (chuva) 1.3 else 1.0
    val rotasSemana = horasSemana * rotasHora * fatorChuva
    val ganhoSemana = rotasSemana * (valorRota + gorjeta)
    val kmSemana = rotasSemana * kmRota
    val energia = kmSemana * settings.energiaPorKm
    val desgaste = kmSemana * settings.desgastePorKm
    val fixoSemana = settings.custoFixoMes / 4.33
    val lucroSemana = ganhoSemana - energia - desgaste - fixoSemana
    val lucroMes = lucroSemana * 4.33
    val lucroHora = if (horasSemana > 0) lucroSemana / horasSemana else 0.0
    val horasParaMeta = if (lucroHora > 0) settings.metaLivre / 4.33 / lucroHora else Double.NaN

    // Maior turno do plano (sábado: almoço + noite no mesmo dia)
    val horasMaiorDia = PLANO.groupBy { it.dow }.values.maxOf { l -> l.sumOf { it.horas } }
    val kmMaiorDia = horasMaiorDia * rotasHora * fatorChuva * kmRota
    val cargas = if (settings.autonomiaKm > 0) kmMaiorDia / settings.autonomiaKm else 0.0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Quanto o seu plano rende", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (stats != null) "Começa com as suas médias de ${stats.n} corridas. Mexa para testar."
            else "Começa com valores típicos de bike no iFood. Depois de rodar, ele usa as suas médias.",
            color = Neblina, fontSize = 14.sp
        )

        Bloco {
            Text("Lucro no mês", color = Neblina, fontSize = 14.sp)
            Text(
                lucroMes.reais(), style = Painel, fontSize = 48.sp,
                color = if (lucroMes >= settings.metaLivre) Lucro else Branco
            )
            GoalBar("Meta do mês", lucroMes, settings.metaLivre)
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    lucroMes >= settings.metaLivre -> "Bate a meta com ${horasMin(horasSemana.toDouble())} por semana."
                    horasParaMeta.isNaN() -> "Com esses números não sobra lucro."
                    else -> "Para bater a meta, seriam ${horasMin(horasParaMeta)} por semana nesse ritmo."
                },
                fontSize = 14.sp, color = Branco
            )
        }

        StatRow(
            Triple("por semana", lucroSemana.reais(), null),
            Triple("por hora", lucroHora.reais(), null),
            Triple("rotas/semana", rotasSemana.roundToInt().toString(), null)
        )

        SectionTitle("Ajuste os números")
        Bloco(padding = 14.dp) {
            SliderField("Horas por semana", horasMin(horasSemana.toDouble()), horasSemana, 2f..30f, steps = 55) {
                horasSemana = (it * 2).roundToInt() / 2f
            }
            TextButton(onClick = { horasSemana = HORAS_SEMANA_PLANO.toFloat() }) {
                Text("Voltar ao plano (${horasMin(HORAS_SEMANA_PLANO)})", color = Poste)
            }
            SliderField("Rotas por hora", String.format(BR, "%.1f", rotasHora), rotasHora, 0.5f..4f) {
                rotasHora = (it * 10).roundToInt() / 10f
            }
            SliderField("Valor médio da rota", valorRota.toDouble().reais(), valorRota, 7f..20f) {
                valorRota = (it * 4).roundToInt() / 4f
            }
            SliderField("Gorjeta média por rota", gorjeta.toDouble().reais(), gorjeta, 0f..5f) {
                gorjeta = (it * 4).roundToInt() / 4f
            }
            SliderField("Km por rota (ida e volta)", String.format(BR, "%.1f km", kmRota), kmRota, 1f..12f) {
                kmRota = (it * 2).roundToInt() / 2f
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fim de semana com chuva", color = Branco)
                    Text("Costuma ter mais pedido e menos entregador: +30% de rotas.", color = Neblina, fontSize = 12.sp)
                }
                Switch(
                    checked = chuva, onCheckedChange = { chuva = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Poste, checkedThumbColor = Asfalto)
                )
            }
        }

        SectionTitle("Para onde vai o dinheiro (semana)")
        Bloco {
            Line("Ganho (rotas + gorjetas)", ganhoSemana.reais())
            Line("Energia da M10 (${kmSemana.um()} km)", "- " + energia.reais())
            Line("Desgaste (pneu, freio, bateria)", "- " + desgaste.reais())
            if (fixoSemana > 0) Line("Custos fixos", "- " + fixoSemana.reais())
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Faixa)
            Line("Lucro", lucroSemana.reais(), bold = true, rightColor = if (lucroSemana >= 0) Lucro else Alerta)
        }

        SectionTitle("A bateria aguenta?")
        Bloco {
            Line("Dia mais longo do plano", horasMin(horasMaiorDia))
            Line("Km nesse dia", "${kmMaiorDia.um()} km")
            Line("Autonomia da M10", "${settings.autonomiaKm.um()} km")
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    cargas <= 0.8 -> "Uma carga dá conta, com folga."
                    cargas <= 1.0 -> "Fica no limite. Carregue entre o almoço e a noite."
                    else -> "Precisa de ${ceil(cargas).toInt()} cargas: carregue no intervalo entre os turnos."
                },
                color = if (cargas <= 1.0) Lucro else Poste, fontSize = 14.sp
            )
        }

        SectionTitle("O plano de janeiro")
        Bloco {
            PLANO.forEach { Line(it.label, horasMin(it.horas)) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = Faixa)
            Line("Total por semana", horasMin(HORAS_SEMANA_PLANO), bold = true)
        }
        Text(
            "É uma estimativa. Os números de verdade aparecem no Resumo depois que você começar a rodar.",
            color = Neblina, fontSize = 12.sp
        )
        Spacer(Modifier.height(24.dp))
    }
}
