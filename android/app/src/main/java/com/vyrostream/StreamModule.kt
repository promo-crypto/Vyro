package com.vyrostream

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule

class StreamModule(private val rc: ReactApplicationContext) : ReactContextBaseJavaModule(rc), ActivityEventListener {
    private val REQ = 7001
    private var pending: Promise? = null
    private var pendingPreset = "balanced"
    private val store by lazy { DestinationStore(rc) }

    init {
        rc.addActivityEventListener(this)
        StreamEvents.sink = { name, data ->
            val m = Arguments.createMap()
            data.forEach { (k, v) -> when (v) { is String -> m.putString(k, v); is Double -> m.putDouble(k, v); is Int -> m.putInt(k, v); is Boolean -> m.putBoolean(k, v) } }
            rc.getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java).emit(name, m)
        }
    }

    override fun getName() = "StreamEngine"
    @ReactMethod fun addListener(n: String) {}
    @ReactMethod fun removeListeners(c: Int) {}

    @ReactMethod fun addDestination(platform: String, url: String, key: String, p: Promise) {
        val err = DestinationStore.validate(platform, url.trim(), key.trim())
        if (err != null) { p.reject("INVALID", err); return }
        val d = store.add(platform, url, key)
        p.resolve(d.id)
    }

    @ReactMethod fun removeDestination(id: String, p: Promise) { store.remove(id); p.resolve(true) }

    /** Keys are never sent back to JS — only masked info. */
    @ReactMethod fun listDestinations(p: Promise) {
        val arr = Arguments.createArray()
        store.all().forEach {
            arr.pushMap(Arguments.createMap().apply {
                putString("id", it.id); putString("platform", it.platform); putString("url", it.url)
                putString("keyMasked", "••••" + it.key.takeLast(3)); putBoolean("enabled", it.enabled)
            })
        }
        p.resolve(arr)
    }

    @ReactMethod fun requestStart(preset: String, p: Promise) {
        // GATE 1: no destination => do NOT even ask for screen-capture permission
        if (!store.hasEnabled()) { p.reject("NO_DESTINATION", "আগে অন্তত একটি প্ল্যাটফর্ম যোগ করুন"); return }
        if (StreamEvents.live) { p.reject("ALREADY_LIVE", "ইতিমধ্যে লাইভ চলছে"); return }
        val act = currentActivity ?: run { p.reject("NO_ACTIVITY", "Activity নেই"); return }
        pending = p; pendingPreset = preset
        val mpm = rc.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        act.startActivityForResult(mpm.createScreenCaptureIntent(), REQ)
    }

    @ReactMethod fun stopStream(p: Promise) {
        rc.startService(Intent(rc, StreamService::class.java).setAction(StreamService.ACTION_STOP)); p.resolve(true)
    }

    @ReactMethod fun isLive(p: Promise) = p.resolve(StreamEvents.live)

    override fun onActivityResult(a: Activity, requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQ) return
        val p = pending ?: return; pending = null
        if (resultCode != Activity.RESULT_OK || data == null) { p.reject("DENIED", "স্ক্রিন ক্যাপচার পারমিশন দেওয়া হয়নি"); return }
        val i = Intent(rc, StreamService::class.java).setAction(StreamService.ACTION_START)
            .putExtra("resultCode", resultCode).putExtra("data", data).putExtra("preset", pendingPreset)
        if (Build.VERSION.SDK_INT >= 26) rc.startForegroundService(i) else rc.startService(i)
        p.resolve(true)
    }
    override fun onNewIntent(i: Intent) {}
}
