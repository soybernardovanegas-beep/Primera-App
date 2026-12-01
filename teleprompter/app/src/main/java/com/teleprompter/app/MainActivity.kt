package com.teleprompter.app

import android.Manifest
import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Pantalla principal: pegar/editar el guion y lanzar el teleprompter flotante. */
class MainActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var editor: EditText
    private lateinit var permissionBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        rootLayout.addView(TextView(this).apply {
            text = "Teleprompter"
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        rootLayout.addView(TextView(this).apply {
            text = "Pega tu guion, toca Iniciar, abre WhatsApp y graba tu nota de voz leyendo."
            setPadding(0, dp(4), 0, dp(12))
        })

        editor = EditText(this).apply {
            hint = "Escribe o pega aquí lo que vas a decir…"
            gravity = Gravity.TOP
            setText(prefs.script)
            textSize = 18f
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { prefs.script = s?.toString() ?: "" }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        rootLayout.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))

        val row1 = LinearLayout(this)
        row1.addView(button("Pegar") { paste() }, weight())
        row1.addView(button("Borrar") { editor.setText("") }, weight())
        rootLayout.addView(row1)

        permissionBtn = button("Permitir mostrar sobre otras apps") { requestOverlayPermission() }
        rootLayout.addView(permissionBtn)

        val row2 = LinearLayout(this)
        row2.addView(button("▶ Iniciar") { start() }, weight())
        row2.addView(button("■ Detener") {
            startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_STOP))
        }, weight())
        rootLayout.addView(row2)

        rootLayout.addView(button("Abrir WhatsApp") { openWhatsApp() })
        setContentView(rootLayout)

        handleShared(intent)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShared(intent)
    }

    override fun onResume() {
        super.onResume()
        permissionBtn.visibility =
            if (Settings.canDrawOverlays(this)) android.view.View.GONE else android.view.View.VISIBLE
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply { text = label; setOnClickListener { onClick() } }

    private fun weight() = LinearLayout.LayoutParams(0, -2, 1f)

    private fun handleShared(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) {
            i.getStringExtra(Intent.EXTRA_TEXT)?.let { editor.setText(it) }
        }
    }

    private fun paste() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)
        if (text.isNullOrBlank()) toast("El portapapeles está vacío") else editor.setText(text)
    }

    private fun requestOverlayPermission() {
        startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
        )
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            toast("Primero concede el permiso de superposición")
            requestOverlayPermission()
            return
        }
        if (prefs.script.isBlank()) { toast("Pega primero tu guion"); return }
        startForegroundService(Intent(this, OverlayService::class.java))
        openWhatsApp()
    }

    private fun openWhatsApp() {
        val intent = listOf("com.whatsapp", "com.whatsapp.w4b")
            .firstNotNullOfOrNull { packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) toast("WhatsApp no está instalado") else startActivity(intent)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
