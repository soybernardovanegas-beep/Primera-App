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
        setContent { VaiTheme { AppRoot(vm) } }
    }

    /** Al salir de la app (o cambiar a otra) se escribe ya lo pendiente, sin esperar al autoguardado. */
    override fun onStop() {
        vm.saveNow()
        super.onStop()
    }
}
