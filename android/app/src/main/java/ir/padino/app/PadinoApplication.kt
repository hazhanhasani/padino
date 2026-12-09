package ir.padino.app

import android.app.Application
import ir.padino.app.ads.TapsellConsentManager
import ir.tapsell.mediation.Tapsell

class PadinoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.TAPSELL_CONFIGURED) {
            Tapsell.setInitializationListener {
                TapsellConsentManager.onSdkInitialized()
            }
            Tapsell.initialize(this)
        }
    }
}
