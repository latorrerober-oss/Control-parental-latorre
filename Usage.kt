package cl.rober.controlparental

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import android.provider.Settings
import java.util.Calendar

object Usage {

    class Snapshot(
        /** App que está al frente ahora (o null). */
        val foreground: String?,
        /** Milisegundos de uso de hoy por paquete. */
        val todayMs: Map<String, Long>
    )

    fun hasUsageAccess(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasOverlay(c: Context) = Settings.canDrawOverlays(c)

    private fun startOfToday(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    /** Recorre los eventos desde las 00:00 y suma el tiempo que cada app estuvo al frente. */
    fun snapshot(c: Context): Snapshot {
        val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(startOfToday(), now)
        val e = UsageEvents.Event()

        val open = HashMap<String, Long>()
        val total = HashMap<String, Long>()
        var last: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    open[pkg] = e.timeStamp
                    last = pkg
                }
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    open.remove(pkg)?.let { total[pkg] = (total[pkg] ?: 0L) + (e.timeStamp - it) }
                    if (last == pkg) last = null
                }
                16 -> { // SCREEN_NON_INTERACTIVE: pantalla apagada, se cierra todo
                    for ((p, t) in open) total[p] = (total[p] ?: 0L) + (e.timeStamp - t)
                    open.clear()
                    last = null
                }
            }
        }
        for ((p, t) in open) total[p] = (total[p] ?: 0L) + (now - t)
        return Snapshot(last, total)
    }
}
