package com.k0nf1g.ifooddroid

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

enum class Turno(val label: String) {
    ALMOCO("Almoço"), TARDE("Tarde"), NOITE("Noite")
}

data class Shift(
    val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val turno: Turno,
    val horas: Double,
    val entregas: Int,
    val ganhos: Double,
    val gorjetas: Double,
    val km: Double,
    val obs: String = ""
) {
    val total: Double get() = ganhos + gorjetas
    val porHora: Double get() = if (horas > 0) total / horas else 0.0
}

data class Settings(
    val metaLivre: Double = 1300.0,
    val reservaDesgaste: Double = 100.0
) {
    val metaBruta: Double get() = metaLivre + reservaDesgaste
}

data class MonthSummary(
    val ganho: Double,
    val horas: Double,
    val entregas: Int,
    val km: Double,
    val turnos: Int
) {
    val porHora: Double get() = if (horas > 0) ganho / horas else 0.0
    val porEntrega: Double get() = if (entregas > 0) ganho / entregas else 0.0
}

fun summarize(shifts: List<Shift>, month: YearMonth): MonthSummary {
    val m = shifts.filter { YearMonth.from(it.date) == month }
    return MonthSummary(
        ganho = m.sumOf { it.total },
        horas = m.sumOf { it.horas },
        entregas = m.sumOf { it.entregas },
        km = m.sumOf { it.km },
        turnos = m.size
    )
}

/** R$/hora de cada turno, usando todo o histórico. */
fun porHoraPorTurno(shifts: List<Shift>): Map<Turno, Double> =
    Turno.entries.associateWith { t ->
        val s = shifts.filter { it.turno == t }
        val h = s.sumOf { it.horas }
        if (h > 0) s.sumOf { it.total } / h else 0.0
    }

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("ifooddroid", Context.MODE_PRIVATE)

    fun loadShifts(): List<Shift> {
        val raw = prefs.getString("shifts", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Shift(
                    id = o.getString("id"),
                    date = LocalDate.parse(o.getString("date")),
                    turno = Turno.valueOf(o.getString("turno")),
                    horas = o.optDouble("horas", 0.0),
                    entregas = o.optInt("entregas", 0),
                    ganhos = o.optDouble("ganhos", 0.0),
                    gorjetas = o.optDouble("gorjetas", 0.0),
                    km = o.optDouble("km", 0.0),
                    obs = o.optString("obs", "")
                )
            }.sortedByDescending { it.date }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveShifts(list: List<Shift>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("date", s.date.toString())
                put("turno", s.turno.name)
                put("horas", s.horas)
                put("entregas", s.entregas)
                put("ganhos", s.ganhos)
                put("gorjetas", s.gorjetas)
                put("km", s.km)
                put("obs", s.obs)
            })
        }
        prefs.edit().putString("shifts", arr.toString()).apply()
    }

    fun loadSettings(): Settings = Settings(
        metaLivre = prefs.getFloat("metaLivre", 1300f).toDouble(),
        reservaDesgaste = prefs.getFloat("reserva", 100f).toDouble()
    )

    fun saveSettings(s: Settings) {
        prefs.edit()
            .putFloat("metaLivre", s.metaLivre.toFloat())
            .putFloat("reserva", s.reservaDesgaste.toFloat())
            .apply()
    }

    /** CSV para abrir na planilha (separado por ;, padrão brasileiro). */
    fun toCsv(list: List<Shift>): String = buildString {
        appendLine("Data;Turno;Horas;Entregas;Ganhos iFood;Gorjetas;Km;Total;R$/hora;Obs")
        list.sortedBy { it.date }.forEach { s ->
            appendLine(
                listOf(
                    s.date.toString(), s.turno.label, br(s.horas), s.entregas.toString(),
                    br(s.ganhos), br(s.gorjetas), br(s.km), br(s.total), br(s.porHora),
                    s.obs.replace(";", ",").replace("\n", " ")
                ).joinToString(";")
            )
        }
    }

    private fun br(v: Double) = String.format(java.util.Locale.US, "%.2f", v).replace('.', ',')
}
