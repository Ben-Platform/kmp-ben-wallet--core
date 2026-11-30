package xyz.myben.wallet.core.auth

import android.app.Activity
import java.lang.ref.WeakReference

/**
 * Holds a weak reference to the current foreground Activity so Koin singletons
 * never leak an Activity across configuration changes while still providing an
 * Activity Context for Credential Manager's bottom sheet UI.
 */
class AndroidActivityProvider {
    var currentActivity: WeakReference<Activity>? = null
        private set

    fun setActivity(activity: Activity?) {
        currentActivity = activity?.let { WeakReference(it) }
    }

    fun requireActivity(): Activity =
        currentActivity?.get()
            ?: error("No active Activity attached. Call AndroidActivityProvider.setActivity() in MainActivity.")
}