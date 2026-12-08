package com.mjuspy.controletv.tv

import android.content.Context
import androidx.core.content.edit

class TvStore(context: Context) {
    private val prefs = context.getSharedPreferences("tv", Context.MODE_PRIVATE)

    fun lastHost(): String? = prefs.getString("host", null)

    fun setLastHost(host: String?) = prefs.edit {
        if (host == null) remove("host") else putString("host", host)
    }

    fun name(host: String): String? = prefs.getString("name_$host", null)

    fun saveName(host: String, name: String) = prefs.edit { putString("name_$host", name) }

    fun clientKey(host: String): String? = prefs.getString("key_$host", null)

    fun saveClientKey(host: String, key: String) = prefs.edit { putString("key_$host", key) }

    fun clearClientKey(host: String) = prefs.edit { remove("key_$host") }

    fun macs(host: String): List<String> =
        prefs.getString("mac_$host", null)?.split(',')?.filter { it.isNotBlank() } ?: emptyList()

    fun saveMacs(host: String, macs: List<String>) = prefs.edit { putString("mac_$host", macs.joinToString(",")) }

    fun migrate(from: String, to: String) {
        val key = clientKey(from)
        val macs = macs(from)
        val name = name(from)
        prefs.edit {
            if (key != null) putString("key_$to", key)
            if (macs.isNotEmpty()) putString("mac_$to", macs.joinToString(","))
            if (name != null) putString("name_$to", name)
        }
    }

    fun pinnedFingerprint(host: String): String? = prefs.getString("cert_$host", null)

    fun savePinnedFingerprint(host: String, fingerprint: String) = prefs.edit { putString("cert_$host", fingerprint) }
}
