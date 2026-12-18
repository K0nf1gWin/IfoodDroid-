package com.k0nf1g.ifooddroid

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import java.util.UUID

val ZONE: ZoneId = ZoneId.of("America/Sao_Paulo")

enum class Turno(val label: String) {
    ALMOCO("Almoço"), TARDE("Tarde"), NOITE("Noite");

    companion object {
        fun forHour(h: Int): Turno = when {
            h < 15 -> ALMOCO
            h < 18 -> TARDE
            else -> NOITE
        }
    }
}

/** Um turno (período online). startMillis/endMillis = 0 quando foi lançado à mão. */
data class Shift(
    val id: String = UUID.randomUUID().toString(),
    val date: LocalDate,
    val turno: Turno,
    val horas: Double,
    val entregas: Int,
    val ganhos: Double,
    val gorjetas: Double,
    val km: Double,
    val obs: String = "",
    val startMillis: Long = 0L,
    val endMillis: Long = 0L
) {
    val total: Double get() = ganhos + gorjetas
    val porHora: Double get() = if (horas > 0) total / horas else 0.0
    val viaGps: Boolean get() = startMillis > 0 && endMillis > startMillis
}

/** Uma corrida (rota) registrada durante o modo online. */
data class Ride(
    val id: String = UUID.randomUUID().toString(),
    val shiftId: String,
    val millis: Long,
    val valor: Double,
    val gorjeta: Double,
    val km: Double,          // km rodados desde a corrida anterior (ou desde ficar online)
    val lat: Double?,
    val lng: Double?
) {
    val total: Double get() = valor + gorjeta
}

/** Ajustes: metas e custos da M10 Brabinha. */
data class Settings(
    val metaLivre: Double = 1300.0,      // lucro que você quer no mês (já tirando custos)
    val diasPorSemana: Int = 3,
    val bateriaKwh: Double = 1.2,        // 60V x 20Ah
    val autonomiaKm: Double = 40.0,
    val tarifaKwh: Double = 1.00,        // R$ por kWh (veja na conta de luz)
    val desgastePorKm: Double = 0.08,    // pneu, pastilha, vida da bateria
    val custoFixoMes: Double = 0.0       // internet do celular, bag, etc.
) {
    val metaSemana: Double get() = metaLivre / 4.33
    val metaDia: Double get() = if (diasPorSemana > 0) metaSemana / diasPorSemana else metaSemana
    /** Energia: kWh por km x tarifa, +10% de perda no carregador. */
    val energiaPorKm: Double get() = if (autonomiaKm > 0) bateriaKwh / autonomiaKm * tarifaKwh * 1.10 else 0.0
    val custoPorKm: Double get() = energiaPorKm + desgastePorKm
    val custoCargaCompleta: Double get() = bateriaKwh * tarifaKwh * 1.10
}

/** Estado do modo online, salvo para sobreviver se o Android fechar o app. */
data class TrackState(
    val active: Boolean = false,
    val shiftId: String = "",
    val startMillis: Long = 0L,
    val km: Double = 0.0,
    val kmAtLastRide: Double = 0.0,
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val gpsOk: Boolean = false
)

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ifooddroid", Context.MODE_PRIVATE)

    // ---------- Turnos ----------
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
                    obs = o.optString("obs", ""),
                    startMillis = o.optLong("start", 0L),
                    endMillis = o.optLong("end", 0L)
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
                put("start", s.startMillis)
                put("end", s.endMillis)
            })
        }
        prefs.edit().putString("shifts", arr.toString()).apply()
    }

    // ---------- Corridas ----------
    fun loadRides(): List<Ride> {
        val raw = prefs.getString("rides", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Ride(
                    id = o.getString("id"),
                    shiftId = o.getString("shiftId"),
                    millis = o.getLong("millis"),
                    valor = o.optDouble("valor", 0.0),
                    gorjeta = o.optDouble("gorjeta", 0.0),
                    km = o.optDouble("km", 0.0),
                    lat = if (o.has("lat")) o.getDouble("lat") else null,
                    lng = if (o.has("lng")) o.getDouble("lng") else null
                )
            }.sortedByDescending { it.millis }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveRides(list: List<Ride>) {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("shiftId", r.shiftId)
                put("millis", r.millis)
                put("valor", r.valor)
                put("gorjeta", r.gorjeta)
                put("km", r.km)
                r.lat?.let { put("lat", it) }
                r.lng?.let { put("lng", it) }
            })
        }
        prefs.edit().putString("rides", arr.toString()).apply()
    }

    // ---------- Ajustes ----------
    fun loadSettings(): Settings {
        val d = Settings()
        return Settings(
            metaLivre = getD("metaLivre", d.metaLivre),
            diasPorSemana = prefs.getInt("diasPorSemana", d.diasPorSemana),
            bateriaKwh = getD("bateriaKwh", d.bateriaKwh),
            autonomiaKm = getD("autonomiaKm", d.autonomiaKm),
            tarifaKwh = getD("tarifaKwh", d.tarifaKwh),
            desgastePorKm = getD("desgastePorKm", d.desgastePorKm),
            custoFixoMes = getD("custoFixoMes", d.custoFixoMes)
        )
    }

    fun saveSettings(s: Settings) {
        prefs.edit()
            .putD("metaLivre", s.metaLivre)
            .putInt("diasPorSemana", s.diasPorSemana)
            .putD("bateriaKwh", s.bateriaKwh)
            .putD("autonomiaKm", s.autonomiaKm)
            .putD("tarifaKwh", s.tarifaKwh)
            .putD("desgastePorKm", s.desgastePorKm)
            .putD("custoFixoMes", s.custoFixoMes)
            .apply()
    }

    // ---------- Modo online ----------
    fun loadTrack(): TrackState = TrackState(
        active = prefs.getBoolean("t_active", false),
        shiftId = prefs.getString("t_shift", "") ?: "",
        startMillis = prefs.getLong("t_start", 0L),
        km = getD("t_km", 0.0),
        kmAtLastRide = getD("t_kmRide", 0.0),
        lastLat = if (prefs.contains("t_lat")) getD("t_lat", 0.0) else null,
        lastLng = if (prefs.contains("t_lng")) getD("t_lng", 0.0) else null,
        gpsOk = false
    )

    fun saveTrack(t: TrackState) {
        val e = prefs.edit()
            .putBoolean("t_active", t.active)
            .putString("t_shift", t.shiftId)
            .putLong("t_start", t.startMillis)
            .putD("t_km", t.km)
            .putD("t_kmRide", t.kmAtLastRide)
        if (t.lastLat != null && t.lastLng != null) e.putD("t_lat", t.lastLat).putD("t_lng", t.lastLng)
        else e.remove("t_lat").remove("t_lng")
        e.apply()
    }

    private fun getD(key: String, def: Double): Double =
        java.lang.Double.longBitsToDouble(prefs.getLong(key, java.lang.Double.doubleToRawLongBits(def)))

    private fun android.content.SharedPreferences.Editor.putD(key: String, v: Double) =
        putLong(key, java.lang.Double.doubleToRawLongBits(v))

    // ---------- Exportar ----------
    fun toCsv(shifts: List<Shift>, rides: List<Ride>): String = buildString {
        appendLine("TURNOS")
        appendLine("Data;Turno;Horas;Entregas;Ganhos iFood;Gorjetas;Km;Total;R$/hora;Obs")
        shifts.sortedBy { it.date }.forEach { s ->
            appendLine(
                listOf(
                    s.date.toString(), s.turno.label, br(s.horas), s.entregas.toString(),
                    br(s.ganhos), br(s.gorjetas), br(s.km), br(s.total), br(s.porHora),
                    s.obs.replace(";", ",").replace("\n", " ")
                ).joinToString(";")
            )
        }
        appendLine()
        appendLine("CORRIDAS")
        appendLine("Data;Hora;Valor;Gorjeta;Km;Latitude;Longitude")
        rides.sortedBy { it.millis }.forEach { r ->
            val dt = Instant.ofEpochMilli(r.millis).atZone(ZONE)
            appendLine(
                listOf(
                    dt.toLocalDate().toString(),
                    String.format(Locale.US, "%02d:%02d", dt.hour, dt.minute),
                    br(r.valor), br(r.gorjeta), br(r.km),
                    r.lat?.let { String.format(Locale.US, "%.5f", it) } ?: "",
                    r.lng?.let { String.format(Locale.US, "%.5f", it) } ?: ""
                ).joinToString(";")
            )
        }
    }

    private fun br(v: Double) = String.format(Locale.US, "%.2f", v).replace('.', ',')
}
