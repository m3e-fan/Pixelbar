package com.pixelbar.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager

/**
 * Desenha a barra por cima da barra de status do sistema.
 * Toques passam direto (FLAG_NOT_TOUCHABLE), então puxar a central de notificações continua funcionando.
 */
class OverlayService : Service() {

    private var view: PixelStatusBarView? = null
    private var reader: StatusReader? = null
    private var wm: WindowManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()

        val manager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        wm = manager
        val pr = Prefs(this)
        val v = PixelStatusBarView(this)
        v.applyPrefs(pr, true)
        view = v

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            statusBarHeight(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        try {
            manager.addView(v, lp)
        } catch (e: Exception) {
            stopSelf()
            return
        }

        val rd = StatusReader(this, pr) { v.data = it }
        reader = rd
        rd.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        view?.applyPrefs(Prefs(this), true)
        return START_STICKY
    }

    override fun onDestroy() {
        reader?.stop()
        view?.let {
            try {
                wm?.removeView(it)
            } catch (e: Exception) {
                // já removida
            }
        }
        super.onDestroy()
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) {
            resources.getDimensionPixelSize(id)
        } else {
            (24 * resources.displayMetrics.density).toInt()
        }
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("pixelbar", "Barra de status", NotificationManager.IMPORTANCE_MIN)
        )
        val n = Notification.Builder(this, "pixelbar")
            .setContentTitle("PixelBar ativo")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }
} 
