package ir.padino.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import ir.padino.app.ads.TapsellConsentManager
import ir.padino.app.ui.PadinoApp
import ir.padino.app.ui.PadinoViewModel
import ir.padino.app.ui.theme.PadinoTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PadinoViewModel by viewModels {
        PadinoViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TapsellConsentManager.attach(this)
        setContent {
            PadinoTheme {
                PadinoApp(
                    viewModel = viewModel,
                    tapsellConfigured = BuildConfig.TAPSELL_CONFIGURED,
                    onAdConsentChoice = { allowed ->
                        TapsellConsentManager.saveChoice(this, allowed)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TapsellConsentManager.attach(this)
    }

    override fun onDestroy() {
        TapsellConsentManager.detach(this)
        super.onDestroy()
    }
}
