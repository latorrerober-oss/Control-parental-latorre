package cl.rober.controlparental

import android.content.Context

/** Guarda PIN, límites (minutos por día, por app) y si la vigilancia está activa. */
object Store {
    private fun p(c: Context) = c.getSharedPreferences("control", Context.MODE_PRIVATE)

    fun pin(c: Context): String? = p(c).getString("pin", null)
    fun setPin(c: Context, pin: String) = p(c).edit().putString("pin", pin).apply()

    fun enabled(c: Context) = p(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("enabled", v).apply()

    /** Minutos permitidos por día para el paquete; 0 = sin límite. */
    fun limit(c: Context, pkg: String): Int = p(c).getInt("lim_$pkg", 0)
    fun setLimit(c: Context, pkg: String, minutes: Int) {
        val e = p(c).edit()
        if (minutes <= 0) e.remove("lim_$pkg") else e.putInt("lim_$pkg", minutes)
        e.apply()
    }
}
