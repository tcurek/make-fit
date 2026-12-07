package com.makefit

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.*
import android.os.*
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.time.Instant
import java.time.ZoneId

object StepTracking {
    fun preferences(context: Context) = context.getSharedPreferences("step_tracking", Context.MODE_PRIVATE)
    fun enabled(context: Context) = preferences(context).getBoolean("enabled", false)
    fun supported(context: Context) = (context.getSystemService(Context.SENSOR_SERVICE) as SensorManager)
        .getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    fun permitted(context: Context) = Build.VERSION.SDK_INT < 29 || ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
    fun error(context: Context): String? = preferences(context).getString("error", null)
    fun stop(context: Context) {
        preferences(context).edit().putBoolean("enabled", false).putBoolean("needs_baseline", true).remove("error").apply()
        context.stopService(Intent(context, StepTrackingService::class.java))
    }
    fun start(context: Context) {
        if (!enabled(context)) preferences(context).edit().putBoolean("needs_baseline", true).apply()
        preferences(context).edit().putBoolean("enabled", true).remove("error").apply()
        resume(context)
    }
    fun resume(context: Context) {
        if (!enabled(context)) return
        if (!permitted(context) || !supported(context)) {
            fail(context, "Step tracking needs activity permission and a phone with a step sensor.")
            return
        }
        try { ContextCompat.startForegroundService(context, Intent(context, StepTrackingService::class.java)) }
        catch (_: RuntimeException) { fail(context, "Could not start tracking. Open Make Fit and enable step tracking again.") }
    }
    fun fail(context: Context, message: String) {
        preferences(context).edit().putBoolean("enabled", false).putBoolean("needs_baseline", true).putString("error", message).apply()
    }
}

class StepTrackingService : Service(), SensorEventListener {
    private data class StepReading(val counter: Long, val date: String, val hour: Int, val epochMinute: Long, val timeMillis: Long)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val readings = Channel<StepReading>(Channel.UNLIMITED)
    private lateinit var sensors: SensorManager
    private var registered = false
    override fun onBind(intent: Intent?) = null
    override fun onCreate() {
        super.onCreate()
        sensors = getSystemService(SENSOR_SERVICE) as SensorManager
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!StepTracking.enabled(this) || !StepTracking.permitted(this)) { stopSelf(); return START_NOT_STICKY }
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("steps", "Step tracking", NotificationManager.IMPORTANCE_LOW))
            val open = PendingIntent.getActivity(this, 301, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val notification = NotificationCompat.Builder(this, "steps").setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Make Fit step tracking").setContentText("Counting your daily steps · manage in Profile")
                .setContentIntent(open).setOngoing(true).setSilent(true).build()
            if (Build.VERSION.SDK_INT >= 34) startForeground(302, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
            else startForeground(302, notification)
            if (!registered) {
                registered = true
                scope.launch {
                    try {
                        val repository = Repository(FitDatabase.get(this@StepTrackingService))
                        val prefs = StepTracking.preferences(this@StepTrackingService)
                        if (prefs.getBoolean("needs_baseline", true)) {
                            repository.db.withTransaction { repository.dao.clearCheckpoint() }
                            prefs.edit().putBoolean("needs_baseline", false).apply()
                        }
                        val sensor = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
                        check(sensor != null && sensors.registerListener(this@StepTrackingService, sensor, SensorManager.SENSOR_DELAY_NORMAL, 0)) { "This phone could not start its step sensor." }
                        val boot = Settings.Global.getInt(contentResolver, Settings.Global.BOOT_COUNT, 0)
                        for (reading in readings) {
                            if (StepTracking.enabled(this@StepTrackingService)) {
                                val delta = repository.recordSteps(reading.counter, boot, reading.date, reading.hour, reading.epochMinute)
                                if (delta > 0L) Reminders.recordMovement(this@StepTrackingService, reading.timeMillis)
                            }
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) {
                        StepTracking.fail(this@StepTrackingService, "Step tracking stopped. Please enable it again.")
                        stopSelf()
                    }
                }
            }
        } catch (_: RuntimeException) {
            StepTracking.fail(this, "Step tracking could not start. Check activity permission and try again.")
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }
    override fun onSensorChanged(event: SensorEvent) {
        val value = event.values.firstOrNull() ?: return
        if (!value.isFinite() || value < 0) return
        // Use measurement time, not delivery time, when the phone batches events.
        val time = System.currentTimeMillis() - (SystemClock.elapsedRealtimeNanos() - event.timestamp) / 1_000_000
        val zoned = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault())
        readings.trySend(StepReading(value.toLong(), zoned.toLocalDate().toString(), zoned.hour, Math.floorDiv(time, 60_000L), time))
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onDestroy() {
        sensors.unregisterListener(this)
        readings.close()
        scope.cancel()
        super.onDestroy()
    }
}

class StepBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) StepTracking.resume(context)
    }
}
