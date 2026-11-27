package cl.rober.controlparental

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var root: LinearLayout
    private var unlocked = false
    private var filter = ""

    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(16), px(32), px(16), px(24))
        }
        scroll.addView(root)
        setContentView(scroll)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        unlocked = false // pide PIN cada vez que se abre
        render()
    }

    private fun render() {
        root.removeAllViews()
        if (!unlocked) { renderPin(); return }
        renderMain()
    }

    // ---------- PIN ----------
    private fun renderPin() {
        val saved = Store.pin(this)
        root.addView(title(if (saved == null) "Crea un PIN de padre/madre" else "Ingresa tu PIN"))
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "PIN (4 a 8 números)"
            gravity = Gravity.CENTER
        }
        root.addView(input)
        val msg = TextView(this).apply { setTextColor(0xFFB00020.toInt()) }
        root.addView(msg)
        root.addView(Button(this).apply {
            text = if (saved == null) "Guardar PIN" else "Entrar"
            setOnClickListener {
                val v = input.text.toString()
                if (saved == null) {
                    if (v.length in 4..8) { Store.setPin(this@MainActivity, v); unlocked = true; render() }
                    else msg.text = "El PIN debe tener entre 4 y 8 números"
                } else {
                    if (v == saved) { unlocked = true; render() } else msg.text = "PIN incorrecto"
                }
            }
        })
    }

    // ---------- Pantalla principal ----------
    private fun renderMain() {
        root.addView(title("Control Parental"))

        // Permisos
        val hasUsage = Usage.hasUsageAccess(this)
        val hasOverlay = Usage.hasOverlay(this)
        root.addView(permRow("1. Acceso a estadísticas de uso", hasUsage) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })
        root.addView(permRow("2. Mostrar sobre otras apps", hasOverlay) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        })

        // Activar / desactivar
        val on = Store.enabled(this)
        root.addView(Button(this).apply {
            text = if (on) "Vigilancia ACTIVA — tocar para desactivar" else "Activar vigilancia"
            isEnabled = hasUsage && hasOverlay
            setOnClickListener {
                if (on) {
                    stopService(Intent(this@MainActivity, MonitorService::class.java))
                    Store.setEnabled(this@MainActivity, false)
                } else {
                    Store.setEnabled(this@MainActivity, true)
                    startForegroundService(Intent(this@MainActivity, MonitorService::class.java))
                }
                render()
            }
        })

        root.addView(title("Límites diarios (minutos)", 18f))
        root.addView(TextView(this).apply {
            text = "0 o vacío = sin límite. Ej.: YouTube 60, otras apps 30."
            setPadding(0, 0, 0, px(8))
        })

        val search = EditText(this).apply { hint = "Buscar app…"; setText(filter) }
        root.addView(search)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { filter = s.toString(); fillList(list) }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        fillList(list)
    }

    private fun fillList(list: LinearLayout) {
        list.removeAllViews()
        val usage = if (Usage.hasUsageAccess(this)) Usage.snapshot(this).todayMs else emptyMap()
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launch, 0)
            .map { it.activityInfo.packageName to it.loadLabel(packageManager).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .filter { filter.isBlank() || it.second.contains(filter, ignoreCase = true) }
            .sortedWith(
                compareByDescending<Pair<String, String>> { Store.limit(this, it.first) > 0 }
                    .thenBy { it.second.lowercase() }
            )

        for ((pkg, label) in apps) {
            val usedMin = ((usage[pkg] ?: 0L) / 60000L).toInt()
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, px(6), 0, px(6))
            }
            row.addView(TextView(this).apply {
                text = "$label\nhoy: $usedMin min"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            val cur = Store.limit(this, pkg)
            row.addView(EditText(this).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                hint = "0"
                gravity = Gravity.CENTER
                setText(if (cur > 0) cur.toString() else "")
                layoutParams = LinearLayout.LayoutParams(px(80), LinearLayout.LayoutParams.WRAP_CONTENT)
                addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(s: Editable?) {
                        Store.setLimit(this@MainActivity, pkg, s.toString().toIntOrNull() ?: 0)
                    }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                })
            })
            list.addView(row)
        }
    }

    // ---------- helpers de UI ----------
    private fun title(t: String, size: Float = 24f) = TextView(this).apply {
        text = t
        textSize = size
        setPadding(0, px(12), 0, px(8))
    }

    private fun permRow(label: String, ok: Boolean, onClick: () -> Unit): View =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = (if (ok) "✅ " else "⚠️ ") + label
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (!ok) addView(Button(this@MainActivity).apply { text = "Dar permiso"; setOnClickListener { onClick() } })
        }
}
