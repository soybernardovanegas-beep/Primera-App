package co.finanzasia.app

import android.app.Application
import co.finanzasia.app.data.FinanceDatabase
import co.finanzasia.app.data.FinanceRepository

class FinanzasApp : Application() {
    val repository by lazy { FinanceRepository(FinanceDatabase.open(this)) }
}
