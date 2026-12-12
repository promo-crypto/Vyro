package com.vyrostream

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpDisplay

object StreamEvents {
    @Volatile var sink: ((String, Map<String, Any?>) -> Unit)? = null
    fun emit(name: String, data: Map<String, Any?> = emptyMap()) { sink?.invoke(name, data) }
    @Volatile var live = false
}

class StreamService : Service(), ConnectChecker {
    companion object {
        const val ACTION_START = "vyro.START"
        const val ACTION_STOP = "vyro.STOP"
        private const val CH = "vyro_stream"
        private const val NID = 1001
    }

    private var display: RtmpDisplay? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { shutdown(); return START_NOT_STICKY }
            ACTION_START -> start(intent)
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun start(intent: Intent) {
        // SERVICE-LEVEL GATE: no destination => refuse to start (cannot be bypassed from UI)
        val dest = DestinationStore(this).all().firstOrNull { it.enabled }
        if (dest == null) {
            StreamEvents.emit("onError", mapOf("code" to "NO_DESTINATION", "message" to "কোনো স্ট্রিমিং প্ল্যাটফর্ম যোগ করা নেই"))
            stopSelf(); return
        }
        val resultCode = intent.getIntExtra("resultCode", 0)
        @Suppress("DEPRECATION") val data: Intent? = intent.getParcelableExtra("data")
        if (data == null || resultCode != Activity.RESULT_OK) { stopSelf(); return }

        createChannel()
        val notif = buildNotification("লাইভ শুরু হচ্ছে…")
        val micOk = ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= 29) {
            var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (micOk) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            startForeground(NID, notif, type)
        } else startForeground(NID, notif)

        val preset = intent.getStringExtra("preset") ?: "balanced"
        val (shortSide, fps, bitrate) = when (preset) {
            "low" -> Triple(480, 24, 1_000_000)
            "high" -> Triple(1080, 30, 4_500_000)
            else -> Triple(720, 30, 2_500_000) // default 720p30
        }
        val dm = resources.displayMetrics
        val scale = shortSide.toFloat() / minOf(dm.widthPixels, dm.heightPixels)
        val w = (dm.widthPixels * scale).toInt() / 2 * 2
        val h = (dm.heightPixels * scale).toInt() / 2 * 2

        try {
            val d = RtmpDisplay(this, true, this)
            d.setIntentResult(resultCode, data)
            d.glInterface?.let { } // GL pipeline hook for zoom/effects (Module 5)
            val audioOk = if (micOk) d.prepareAudio(128 * 1000, 44100, true, true, true) else true
            val videoOk = d.prepareVideo(w, h, fps, bitrate, 0, dm.densityDpi)
            if (!audioOk || !videoOk) throw IllegalStateException("এনকোডার প্রস্তুত করা যায়নি")
            display = d
            d.startStream(dest.fullUrl())
        } catch (e: Exception) {
            StreamEvents.emit("onError", mapOf("code" to "START_FAILED", "message" to (e.message ?: "unknown")))
            shutdown()
        }
    }

    private fun shutdown() {
        try { display?.let { if (it.isStreaming) it.stopStream() } } catch (_: Exception) {}
        display = null
        StreamEvents.live = false
        StreamEvents.emit("onState", mapOf("state" to "stopped"))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CH, "VYRO Live", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun buildNotification(text: String): Notification {
        val stop = PendingIntent.getService(this, 0, Intent(this, StreamService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("VYRO STREAM").setContentText(text).setOngoing(true)
            .addAction(0, "Stop", stop).build()
    }

    private fun updateNotif(text: String) =
        getSystemService(NotificationManager::class.java).notify(NID, buildNotification(text))

    // ---- ConnectChecker ----
    override fun onConnectionStarted(url: String) { StreamEvents.emit("onState", mapOf("state" to "connecting")) }
    override fun onConnectionSuccess() {
        StreamEvents.live = true
        StreamEvents.emit("onState", mapOf("state" to "live")); updateNotif("লাইভ চলছে")
    }
    override fun onConnectionFailed(reason: String) {
        val d = display
        if (d != null && d.reTry(5000, reason)) {  // auto-reconnect
            StreamEvents.emit("onState", mapOf("state" to "reconnecting")); updateNotif("পুনরায় সংযোগ হচ্ছে…")
        } else {
            StreamEvents.emit("onError", mapOf("code" to "CONNECTION_FAILED", "message" to reason)); shutdown()
        }
    }
    override fun onNewBitrate(bitrate: Long) { StreamEvents.emit("onBitrate", mapOf("bps" to bitrate.toDouble())) }
    override fun onDisconnect() { StreamEvents.emit("onState", mapOf("state" to "disconnected")) }
    override fun onAuthError() { StreamEvents.emit("onError", mapOf("code" to "AUTH", "message" to "Stream Key ভুল")); shutdown() }
    override fun onAuthSuccess() {}

    override fun onDestroy() { try { display?.stopStream() } catch (_: Exception) {}; super.onDestroy() }
}
