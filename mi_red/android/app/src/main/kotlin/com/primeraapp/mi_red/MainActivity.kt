package com.primeraapp.mi_red

import android.content.ActivityNotFoundException
import android.content.Intent
import android.app.Activity
import android.net.Uri
import android.provider.ContactsContract
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var pickResult: MethodChannel.Result? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        // Abre un enlace en una app concreta (WhatsApp normal o Business), en
        // vez de dejar que Android elija la predeterminada.
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "mi_red/apps")
            .setMethodCallHandler { call, result ->
                if (call.method == "pickContact") {
                    pickContact(result)
                    return@setMethodCallHandler
                }
                if (call.method != "openIn") {
                    result.notImplemented()
                    return@setMethodCallHandler
                }
                val url = call.argument<String>("url")
                val pkg = call.argument<String>("package")
                if (url == null || pkg == null) {
                    result.success(false)
                    return@setMethodCallHandler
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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_CONTACT) return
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
    }
}
