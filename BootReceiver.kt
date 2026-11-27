package cl.rober.controlparental

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reinicia la vigilancia cuando se enciende el aparato. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED && Store.enabled(context)) {
            try {
                context.startForegroundService(Intent(context, MonitorService::class.java))
            } catch (_: Exception) { }
        }
    }
}
