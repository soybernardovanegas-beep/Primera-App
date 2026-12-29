package co.finanzasia.app

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import co.finanzasia.app.ui.FinanzasRoot
import co.finanzasia.app.ui.FinanzasViewModel
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val viewModel: FinanzasViewModel by viewModels {
        FinanzasViewModel.factory((application as FinanzasApp).repository)
    }

    /** La app está en español aunque el teléfono use otro idioma (afecta los selectores de fecha). */
    override fun attachBaseContext(newBase: Context) {
        val locale = Locale.forLanguageTag("es-CO")
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration).apply { setLocale(locale) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { FinanzasRoot(viewModel) }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }
}
