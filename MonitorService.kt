package cl.rober.controlparental

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Revisa cada 1,5 s qué app está al frente y bloquea si ya pasó su límite diario. */
class MonitorService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var overlay: View? = null
    private var overlayPkg: String? = null

    private val tick = object : Runnable {
        override fun run() {
            try { check() } catch (_: Exception) { }
            handler.postDelayed(this, 1500)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(1, buildNotification())
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        hideOverlay()
        super.onDestroy()
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel("monitor", "Vigilancia", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(this, "monitor")
            .setContentTitle("Control Parental activo")
            .setContentText("Vigilando los límites de uso")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build()
    }

    private fun check() {
        if (!Usage.hasUsageAccess(this) || !Usage.hasOverlay(this)) return
        val snap = Usage.snapshot(this)
        val fg = snap.foreground
        if (fg == null || fg == packageName) { hideOverlay(); return }

        val limitMin = Store.limit(this, fg)
        if (limitMin <= 0) { hideOverlay(); return }

        val usedMs = snap.todayMs[fg] ?: 0L
        if (usedMs >= limitMin * 60_000L) showOverlay(fg, limitMin) else hideOverlay()
    }

    private fun appName(pkg: String): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) { pkg }

    private fun showOverlay(pkg: String, limitMin: Int) {
        if (overlay != null && overlayPkg == pkg) return
        hideOverlay()

        val dp = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F2102A43"))
            setPadding((32 * dp).toInt(), 0, (32 * dp).toInt(), 0)
            isClickable = true // se traga los toques
        }
        root.addView(TextView(this).apply {
            text = "Tiempo agotado"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "${appName(pkg)} tiene un límite de $limitMin min por día y ya se usó.\nVuelve mañana."
            textSize = 18f
            setTextColor(Color.parseColor("#D0D8E0"))
            gravity = Gravity.CENTER
            setPadding(0, (16 * dp).toInt(), 0, (32 * dp).toInt())
        })
        root.addView(Button(this).apply {
            text = "Ir al inicio"
            setOnClickListener { goHome() }
        })

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        )
        (getSystemService(Context.WINDOW_SERVICE) as WindowManager).addView(root, lp)
        overlay = root
        overlayPkg = pkg
    }

    private fun hideOverlay() {
        overlay?.let {
            try { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) }
            catch (_: Exception) { }
        }
        overlay = null
        overlayPkg = null
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        hideOverlay()
    }
}
