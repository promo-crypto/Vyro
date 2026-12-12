package com.vyrostream

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Destination(val id: String, val platform: String, val url: String, val key: String, val enabled: Boolean = true) {
    fun fullUrl() = url.trimEnd('/') + "/" + key
}

/** Stream keys are stored encrypted (Android Keystore backed). Never hardcoded. */
class DestinationStore(ctx: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        ctx, "vyro_destinations",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    companion object {
        val PLATFORMS = setOf("youtube", "facebook", "tiktok", "x", "custom")
        fun validate(platform: String, url: String, key: String): String? {
            if (platform !in PLATFORMS) return "অজানা প্ল্যাটফর্ম"
            if (!(url.startsWith("rtmp://") || url.startsWith("rtmps://"))) return "URL অবশ্যই rtmp:// বা rtmps:// দিয়ে শুরু হতে হবে"
            if (url.any { it.isWhitespace() }) return "URL-এ স্পেস থাকা যাবে না"
            if (key.isBlank() || key.any { it.isWhitespace() }) return "Stream Key সঠিক নয়"
            if (url.length > 300 || key.length > 300) return "URL/Key অনেক বড়"
            return null
        }
    }

    fun all(): List<Destination> {
        val arr = JSONArray(prefs.getString("list", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Destination(o.getString("id"), o.getString("platform"), o.getString("url"), o.getString("key"), o.optBoolean("enabled", true))
        }
    }

    fun hasEnabled() = all().any { it.enabled }

    fun add(platform: String, url: String, key: String): Destination {
        val d = Destination(UUID.randomUUID().toString(), platform, url.trim(), key.trim())
        save(all() + d); return d
    }

    fun remove(id: String) = save(all().filter { it.id != id })

    private fun save(list: List<Destination>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("platform", it.platform).put("url", it.url).put("key", it.key).put("enabled", it.enabled)) }
        prefs.edit().putString("list", arr.toString()).apply()
    }
}
