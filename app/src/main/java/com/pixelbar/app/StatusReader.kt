package com.pixelbar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager

data class StatusData(
    val battery: Int = 100,
    val charging: Boolean = false,
    /** -1 = sem Wi-Fi, 1..3 = segmentos ativos */
    val wifiLevel: Int = 3,
    /** -1 = sem chip, 0..4 = barras ativas */
    val cellLevel: Int = 4,
    val timeMillis: Long = System.currentTimeMillis()
)

class StatusReader(
    ctx: Context,
    private val prefs: Prefs,
    private val onChange: (StatusData) -> Unit
) {
    private val app: Context = ctx.applicationContext
    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            refresh()
        }
    }

    private val poll = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 4000)
        }
    }

    fun start() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            app.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        } else {
            app.registerReceiver(receiver, f)
        }
        handler.post(poll)
    }

    fun stop() {
        try {
            app.unregisterReceiver(receiver)
        } catch (e: Exception) {
            // já removido
        }
        handler.removeCallbacks(poll)
    }

    fun refresh() {
        val d = if (prefs.demo) {
            StatusData(100, false, 3, 4, System.currentTimeMillis())
        } else {
            StatusData(battery(), charging(), wifiLevel(), cellLevel(), System.currentTimeMillis())
        }
        onChange(d)
    }

    private fun battery(): Int {
        val bm = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return if (v in 0..100) v else 100
    }

    private fun charging(): Boolean {
        val bm = app.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return bm.isCharging
    }

    @Suppress("DEPRECATION")
    private fun wifiLevel(): Int {
        return try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return -1
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return -1
            val wm = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val rssi = wm.connectionInfo.rssi
            val level = WifiManager.calculateSignalLevel(rssi, 4)
            if (level < 1) 1 else level
        } catch (e: Exception) {
            -1
        }
    }

    private fun cellLevel(): Int {
        val tm = app.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return -1
        if (tm.simState != TelephonyManager.SIM_STATE_READY) return -1
        return try {
            tm.signalStrength?.level ?: 4
        } catch (e: Exception) {
            4
        }
    }
} 
