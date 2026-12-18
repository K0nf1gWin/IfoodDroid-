package com.k0nf1g.ifooddroid

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/** Estado compartilhado do modo online (app + serviço). */
object Tracker {
    private val _state = MutableStateFlow(TrackState())
    val state: StateFlow<TrackState> = _state.asStateFlow()
    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (!loaded) {
            _state.value = Store(context).loadTrack()
            loaded = true
        }
    }

    fun update(context: Context, f: (TrackState) -> TrackState) {
        ensureLoaded(context)
        val n = f(_state.value)
        _state.value = n
        Store(context).saveTrack(n)
    }

    fun goOnline(context: Context) {
        update(context) {
            TrackState(
                active = true,
                shiftId = UUID.randomUUID().toString(),
                startMillis = System.currentTimeMillis(),
                km = 0.0, kmAtLastRide = 0.0,
                lastLat = null, lastLng = null, gpsOk = false
            )
        }
        val i = Intent(context, TrackingService::class.java)
        ContextCompat.startForegroundService(context, i)
    }

    /** Para o serviço e devolve o estado final (para virar um turno). */
    fun goOffline(context: Context): TrackState {
        ensureLoaded(context)
        val final = _state.value
        context.stopService(Intent(context, TrackingService::class.java))
        update(context) { TrackState() }
        return final
    }

    fun markRide(context: Context): Double {
        ensureLoaded(context)
        val s = _state.value
        val km = (s.km - s.kmAtLastRide).coerceAtLeast(0.0)
        update(context) { it.copy(kmAtLastRide = it.km) }
        return km
    }
}

class TrackingService : Service() {
    private var lm: LocationManager? = null
    private var last: Location? = null
    private val handler = Handler(Looper.getMainLooper())

    private val listener = LocationListener { loc -> onLocation(loc) }

    private val tick = object : Runnable {
        override fun run() {
            notifyUpdate()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Tracker.ensureLoaded(this)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(), type)
        } catch (e: Exception) {
            // Sem permissão de localização o Android não deixa rodar em segundo plano.
            // O tempo do turno continua contando pelo app.
            stopSelf()
            return START_NOT_STICKY
        }
        startGps()
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startGps() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val m = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm = m
        try {
            m.removeUpdates(listener)
            if (m.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 4000L, 8f, listener, Looper.getMainLooper())
            }
            if (m.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                m.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 15000L, 30f, listener, Looper.getMainLooper())
            }
        } catch (e: Exception) {
            // GPS desligado ou sem permissão: o turno continua contando o tempo.
        }
    }

    private fun onLocation(loc: Location) {
        if (loc.hasAccuracy() && loc.accuracy > 40f) {
            Tracker.update(this) { it.copy(lastLat = loc.latitude, lastLng = loc.longitude) }
            return
        }
        val prev = last
        var add = 0.0
        if (prev != null) {
            val d = prev.distanceTo(loc).toDouble()           // metros
            val dt = (loc.time - prev.time).coerceAtLeast(1L) / 1000.0
            val speed = d / dt                               // m/s
            // ignora "pulos" do GPS (acima de ~90 km/h) e tremidas parado (< 5 m)
            if (speed >= 25.0 || d < 5.0) return
            add = d / 1000.0
        }
        last = loc
        Tracker.update(this) {
            it.copy(km = it.km + add, lastLat = loc.latitude, lastLng = loc.longitude, gpsOk = true)
        }
    }

    private fun notifyUpdate() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            nm.notify(NOTIF_ID, buildNotification())
        } catch (e: SecurityException) { }
    }

    private fun buildNotification(): Notification {
        val s = Tracker.state.value
        val min = if (s.startMillis > 0) (System.currentTimeMillis() - s.startMillis) / 60000 else 0
        val text = String.format(Locale("pt", "BR"), "%dh%02d online · %.1f km", min / 60, min % 60, s.km)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("IfoodDroid: você está online")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Modo online", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        try { lm?.removeUpdates(listener) } catch (e: Exception) { }
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "online"
        const val NOTIF_ID = 42
    }
}
