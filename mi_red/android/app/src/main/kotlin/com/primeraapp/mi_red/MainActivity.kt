package com.primeraapp.mi_red

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.RecognizerIntent
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var pickResult: MethodChannel.Result? = null
    private var dictateResult: MethodChannel.Result? = null
    private var channel: MethodChannel? = null
    private var pendingAction: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingAction = actionOf(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val action = actionOf(intent) ?: return
        val c = channel
        if (c != null) c.invokeMethod("launchAction", action) else pendingAction = action
    }

    private fun actionOf(intent: Intent?): String? =
        if (intent?.action == MiRedWidget.ACTION_SESSION) "sesion" else null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val c = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "mi_red/apps")
        channel = c
        c.setMethodCallHandler { call, result ->
            when (call.method) {
                "pickContact" -> pickContact(result)
                "dictate" -> dictate(call.argument<String>("prompt") ?: "", result)
                "takeLaunchAction" -> {
                    result.success(pendingAction)
                    pendingAction = null
                }
                "updateWidget" -> {
                    getSharedPreferences(MiRedWidget.PREFS, Context.MODE_PRIVATE).edit()
                        .putString("fecha", call.argument<String>("fecha") ?: "")
                        .putInt("faltan", call.argument<Int>("faltan") ?: 0)
                        .putInt("seguimientos", call.argument<Int>("seguimientos") ?: 0)
                        .putInt("citas", call.argument<Int>("citas") ?: 0)
                        .apply()
                    val mgr = AppWidgetManager.getInstance(this)
                    val ids = mgr.getAppWidgetIds(ComponentName(this, MiRedWidget::class.java))
                    if (ids.isNotEmpty()) MiRedWidget.update(this, mgr, ids)
                    result.success(true)
                }
                "openIn" -> openIn(call.argument<String>("url"), call.argument<String>("package"), result)
                else -> result.notImplemented()
            }
        }
    }

    // Abre un enlace en una app concreta (WhatsApp normal o Business), en
    // vez de dejar que Android elija la predeterminada.
    private fun openIn(url: String?, pkg: String?, result: MethodChannel.Result) {
        if (url == null || pkg == null) {
            result.success(false)
            return
        }
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            result.success(true)
        } catch (e: ActivityNotFoundException) {
            result.success(false)
        }
    }

    // Abre la lista de contactos del teléfono para elegir uno. El selector de
    // Android da acceso solo al contacto elegido: no hace falta el permiso de
    // leer todos los contactos.
    private fun pickContact(result: MethodChannel.Result) {
        pickResult?.success(null)
        pickResult = result
        try {
            startActivityForResult(
                Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI),
                PICK_CONTACT
            )
        } catch (e: ActivityNotFoundException) {
            pickResult = null
            result.success(null)
        }
    }

    // Dictado de Google: la app de Google graba y convierte la voz en texto,
    // así que Mi Red no necesita el permiso del micrófono.
    private fun dictate(prompt: String, result: MethodChannel.Result) {
        dictateResult?.success(null)
        dictateResult = result
        try {
            startActivityForResult(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt),
                DICTATE
            )
        } catch (e: ActivityNotFoundException) {
            dictateResult = null
            result.error("sin_dictado", "Este teléfono no tiene el dictado de Google", null)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            PICK_CONTACT -> onContactPicked(resultCode, data)
            DICTATE -> {
                val result = dictateResult ?: return
                dictateResult = null
                val text = if (resultCode == Activity.RESULT_OK)
                    data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() else null
                result.success(text)
            }
        }
    }

    private fun onContactPicked(resultCode: Int, data: Intent?) {
        val result = pickResult ?: return
        pickResult = null
        val uri = data?.data
        if (resultCode != Activity.RESULT_OK || uri == null) {
            result.success(null)
            return
        }
        try {
            contentResolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) {
                    result.success(mapOf("name" to (c.getString(0) ?: ""), "phone" to (c.getString(1) ?: "")))
                    return
                }
            }
            result.success(null)
        } catch (e: Exception) {
            result.success(null)
        }
    }

    companion object {
        private const val PICK_CONTACT = 4711
        private const val DICTATE = 4712
    }
}
