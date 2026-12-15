package com.primeraapp.vaistudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.primeraapp.vaistudio.app.ui.AppRoot
import com.primeraapp.vaistudio.design.VaiTheme

class MainActivity : ComponentActivity() {
    private val vm: ProjectViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        askNotifications()
        setContent { VaiTheme { AppRoot(vm) } }
    }

    /** Al salir de la app (o cambiar a otra) se escribe ya lo pendiente, sin esperar al autoguardado. */
    override fun onStart() { super.onStart(); TaskService.inForeground = true }

    override fun onStop() {
        TaskService.inForeground = false
        vm.saveNow()
        super.onStop()
    }

    /** Android 13+: sin este permiso la notificación de progreso no se ve (el servicio funciona igual). Se pide una sola vez. */
    private fun askNotifications() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val prefs = getSharedPreferences("vai", MODE_PRIVATE)
        if (prefs.getBoolean("askedNotif", false)) return
        prefs.edit().putBoolean("askedNotif", true).apply()
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 7)
    }
}
