package com.labkowski.remote

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/** Android turns wireless debugging off at every restart. This turns it back on, only if the user asked for that. */
object Debugging {
    private fun prefs(c: Context) = c.getSharedPreferences("debugging", Context.MODE_PRIVATE)
    fun wanted(c: Context) = prefs(c).getBoolean("keep", false)
    fun setWanted(c: Context, on: Boolean) { prefs(c).edit().putBoolean("keep", on).commit() }
    fun allowed(c: Context) = c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
    fun apply(c: Context) {
        if (!wanted(c) || !allowed(c)) return
        runCatching { if (Settings.Global.getInt(c.contentResolver, "adb_wifi_enabled", 0) != 1) Settings.Global.putInt(c.contentResolver, "adb_wifi_enabled", 1) }.onFailure { Log.w("RemoteButtons", "wireless debugging", it) }
    }
    /** Android refuses to turn it on before Wi-Fi is connected, so keep trying for about two minutes. */
    fun afterBoot(c: Context, tries: Int = 24, done: () -> Unit = {}) {
        if (!wanted(c)) { done(); return }
        val cm = c.getSystemService(ConnectivityManager::class.java)
        if (cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) apply(c)
        if (tries > 0) Handler(Looper.getMainLooper()).postDelayed({ if (Settings.Global.getInt(c.contentResolver, "adb_wifi_enabled", 0) == 1) done() else afterBoot(c, tries - 1, done) }, 5000) else done()
    }
}
class BootReceiver : BroadcastReceiver() {
    // The button service also starts at boot and outlives this receiver, so it does the waiting; this covers the case where it is off.
    override fun onReceive(c: Context, i: Intent) { if (i.action == Intent.ACTION_BOOT_COMPLETED) Debugging.afterBoot(c.applicationContext) }
}
