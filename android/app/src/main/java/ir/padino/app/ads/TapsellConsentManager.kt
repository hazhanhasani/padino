package ir.padino.app.ads

import android.app.Activity
import android.os.Handler
import android.os.Looper
import java.lang.ref.WeakReference
import ir.tapsell.mediation.Tapsell

object TapsellConsentManager {
    private const val PREFS = "padino_privacy"
    private const val KEY_AD_CONSENT = "ad_consent"

    @Volatile
    private var initialized = false
    @Volatile
    private var activityRef: WeakReference<Activity>? = null

    fun onSdkInitialized() {
        initialized = true
        applyStoredChoice()
    }

    fun attach(activity: Activity) {
        activityRef = WeakReference(activity)
        applyStoredChoice()
    }

    fun detach(activity: Activity) {
        if (activityRef?.get() === activity) activityRef = null
    }

    fun hasChoice(activity: Activity): Boolean =
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).contains(KEY_AD_CONSENT)

    fun saveChoice(activity: Activity, allowed: Boolean) {
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AD_CONSENT, allowed)
            .apply()
        activityRef = WeakReference(activity)
        if (initialized) applyChoice(activity, allowed)
    }

    private fun applyStoredChoice() {
        val activity = activityRef?.get() ?: return
        val prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
        if (!initialized || !prefs.contains(KEY_AD_CONSENT)) return
        val allowed = prefs.getBoolean(KEY_AD_CONSENT, false)
        Handler(Looper.getMainLooper()).post {
            val current = activityRef?.get() ?: return@post
            if (!current.isFinishing && !current.isDestroyed) applyChoice(current, allowed)
        }
    }

    private fun applyChoice(activity: Activity, allowed: Boolean) {
        if (!activity.isFinishing && !activity.isDestroyed) {
            Tapsell.setUserConsent(activity, allowed)
        }
    }
}
