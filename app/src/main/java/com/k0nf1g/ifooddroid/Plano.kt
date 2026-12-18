package com.k0nf1g.ifooddroid

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Um horário fixo da semana em que você roda. */
data class PlanSlot(val dow: DayOfWeek, val start: LocalTime, val end: LocalTime) {
    val horas: Double get() = (end.toSecondOfDay() - start.toSecondOfDay()) / 3600.0
    val label: String get() = "${DIAS[dow.value]} ${fmt(start)}–${fmt(end)}"
    private fun fmt(t: LocalTime) = if (t.minute == 0) "${t.hour}h" else String.format(BR, "%dh%02d", t.hour, t.minute)
}

/** O plano de janeiro: sexta à noite, sábado almoço e noite, domingo à noite. */
val PLANO = listOf(
    PlanSlot(DayOfWeek.FRIDAY, LocalTime.of(20, 0), LocalTime.of(22, 30)),
    PlanSlot(DayOfWeek.SATURDAY, LocalTime.of(11, 0), LocalTime.of(14, 0)),
    PlanSlot(DayOfWeek.SATURDAY, LocalTime.of(20, 0), LocalTime.of(22, 30)),
    PlanSlot(DayOfWeek.SUNDAY, LocalTime.of(20, 0), LocalTime.of(22, 30))
)

val INICIO_PLANO: LocalDate = LocalDate.of(2027, 1, 1)

val HORAS_SEMANA_PLANO: Double get() = PLANO.sumOf { it.horas }

/** O horário do plano em que você está agora, se estiver em um. */
fun slotAgora(now: LocalDateTime): PlanSlot? {
    if (now.toLocalDate().isBefore(INICIO_PLANO)) return null
    return PLANO.firstOrNull { it.dow == now.dayOfWeek && !now.toLocalTime().isBefore(it.start) && now.toLocalTime().isBefore(it.end) }
}

/** Próximo horário do plano a partir de agora (ou do início do plano). */
fun proximoSlot(now: LocalDateTime): Pair<LocalDateTime, PlanSlot> {
    var base = if (now.toLocalDate().isBefore(INICIO_PLANO)) INICIO_PLANO.atStartOfDay() else now
    for (d in 0..7) {
        val dia = base.toLocalDate().plusDays(d.toLong())
        val candidatos = PLANO.filter { it.dow == dia.dayOfWeek }.sortedBy { it.start }
        for (s in candidatos) {
            val inicio = dia.atTime(s.start)
            if (inicio.isAfter(base) || inicio.isEqual(base)) return inicio to s
        }
    }
    base = base.plusDays(7)
    return base to PLANO.first()
}
