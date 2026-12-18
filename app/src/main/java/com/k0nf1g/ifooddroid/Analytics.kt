package com.k0nf1g.ifooddroid

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor

data class PeriodSummary(
    val ganho: Double,
    val horas: Double,
    val entregas: Int,
    val km: Double,
    val turnos: Int,
    val custoKm: Double,
    val custoFixo: Double
) {
    val custo: Double get() = custoKm + custoFixo
    val lucro: Double get() = ganho - custo
    val porHora: Double get() = if (horas > 0) ganho / horas else 0.0
    val lucroPorHora: Double get() = if (horas > 0) lucro / horas else 0.0
    val porEntrega: Double get() = if (entregas > 0) ganho / entregas else 0.0
}

fun summarize(shifts: List<Shift>, s: Settings, from: LocalDate, toExclusive: LocalDate, fixedShare: Double): PeriodSummary {
    val m = shifts.filter { !it.date.isBefore(from) && it.date.isBefore(toExclusive) }
    val km = m.sumOf { it.km }
    return PeriodSummary(
        ganho = m.sumOf { it.total },
        horas = m.sumOf { it.horas },
        entregas = m.sumOf { it.entregas },
        km = km,
        turnos = m.size,
        custoKm = km * s.custoPorKm,
        custoFixo = if (m.isEmpty()) 0.0 else s.custoFixoMes * fixedShare
    )
}

fun monthSummary(shifts: List<Shift>, s: Settings, ym: YearMonth) =
    summarize(shifts, s, ym.atDay(1), ym.plusMonths(1).atDay(1), 1.0)

fun weekSummary(shifts: List<Shift>, s: Settings, day: LocalDate): PeriodSummary {
    val start = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return summarize(shifts, s, start, start.plusDays(7), 1.0 / 4.33)
}

fun daySummary(shifts: List<Shift>, s: Settings, day: LocalDate) =
    summarize(shifts, s, day, day.plusDays(1), 0.0)

/** R$/hora de cada turno, com todo o histórico. */
fun porHoraPorTurno(shifts: List<Shift>): Map<Turno, Double> =
    Turno.entries.associateWith { t ->
        val x = shifts.filter { it.turno == t }
        val h = x.sumOf { it.horas }
        if (h > 0) x.sumOf { it.total } / h else 0.0
    }

// ---------------- Preço das corridas ----------------

data class RideStats(
    val n: Int,
    val media: Double,
    val mediana: Double,
    val min: Double,
    val max: Double,
    val mediaGorjeta: Double,
    val porKm: Double,
    val kmMedio: Double,
    val curtas: Double,   // média até 3 km
    val medias: Double,   // 3 a 6 km
    val longas: Double    // acima de 6 km
)

fun rideStats(rides: List<Ride>): RideStats? {
    if (rides.isEmpty()) return null
    val v = rides.map { it.valor }.sorted()
    val mediana = if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
    val comKm = rides.filter { it.km > 0.2 }
    fun avg(l: List<Ride>) = if (l.isEmpty()) 0.0 else l.sumOf { it.valor } / l.size
    return RideStats(
        n = rides.size,
        media = v.average(),
        mediana = mediana,
        min = v.first(),
        max = v.last(),
        mediaGorjeta = rides.sumOf { it.gorjeta } / rides.size,
        porKm = if (comKm.isEmpty()) 0.0 else comKm.sumOf { it.valor } / comKm.sumOf { it.km },
        kmMedio = if (comKm.isEmpty()) 0.0 else comKm.sumOf { it.km } / comKm.size,
        curtas = avg(comKm.filter { it.km <= 3.0 }),
        medias = avg(comKm.filter { it.km > 3.0 && it.km <= 6.0 }),
        longas = avg(comKm.filter { it.km > 6.0 })
    )
}

// ---------------- Melhores horários ----------------

/** Uma "janela": dia da semana (1=seg..7=dom) e hora (0..23). */
data class Slot(val dow: Int, val hour: Int)

data class SlotStat(val horasOnline: Double, val ganho: Double, val corridas: Int) {
    val porHora: Double get() = if (horasOnline > 0) ganho / horasOnline else 0.0
}

/**
 * Cruza o tempo online (dos turnos com GPS) com o valor das corridas,
 * hora a hora. Só entra quem usou o modo online.
 */
fun slotStats(shifts: List<Shift>, rides: List<Ride>): Map<Slot, SlotStat> {
    val horas = HashMap<Slot, Double>()
    shifts.filter { it.viaGps }.forEach { sh ->
        var t = sh.startMillis
        while (t < sh.endMillis) {
            val z = Instant.ofEpochMilli(t).atZone(ZONE)
            val nextHour = z.withMinute(0).withSecond(0).withNano(0).plusHours(1).toInstant().toEpochMilli()
            val end = minOf(nextHour, sh.endMillis)
            val slot = Slot(z.dayOfWeek.value, z.hour)
            horas[slot] = (horas[slot] ?: 0.0) + (end - t) / 3_600_000.0
            t = end
        }
    }
    val ganho = HashMap<Slot, Double>()
    val cont = HashMap<Slot, Int>()
    rides.forEach { r ->
        val z = Instant.ofEpochMilli(r.millis).atZone(ZONE)
        val slot = Slot(z.dayOfWeek.value, z.hour)
        ganho[slot] = (ganho[slot] ?: 0.0) + r.total
        cont[slot] = (cont[slot] ?: 0) + 1
    }
    return (horas.keys + ganho.keys).associateWith {
        SlotStat(horas[it] ?: 0.0, ganho[it] ?: 0.0, cont[it] ?: 0)
    }
}

/** Soma por hora do dia (todos os dias juntos). */
fun byHour(slots: Map<Slot, SlotStat>): Map<Int, SlotStat> =
    slots.entries.groupBy { it.key.hour }.mapValues { (_, l) ->
        SlotStat(l.sumOf { it.value.horasOnline }, l.sumOf { it.value.ganho }, l.sumOf { it.value.corridas })
    }

/** Soma por dia da semana. */
fun byDow(slots: Map<Slot, SlotStat>): Map<Int, SlotStat> =
    slots.entries.groupBy { it.key.dow }.mapValues { (_, l) ->
        SlotStat(l.sumOf { it.value.horasOnline }, l.sumOf { it.value.ganho }, l.sumOf { it.value.corridas })
    }

// ---------------- Regiões ----------------

data class Region(val lat: Double, val lng: Double, val corridas: Int, val media: Double)

/** Agrupa onde você estava ao registrar cada corrida, em quadrados de ~1 km. */
fun regions(rides: List<Ride>): List<Region> =
    rides.filter { it.lat != null && it.lng != null }
        .groupBy { Pair(floor(it.lat!! * 100) / 100, floor(it.lng!! * 100) / 100) }
        .map { (k, l) -> Region(k.first + 0.005, k.second + 0.005, l.size, l.sumOf { it.total } / l.size) }
        .sortedByDescending { it.corridas }

val DIAS = listOf("", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")
