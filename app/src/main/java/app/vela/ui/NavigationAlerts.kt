package app.vela.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf

/**
 * Master switch for audible navigation warnings. Per-category switches remain authoritative too.
 * The legacy alerts-only mode is migrated once so existing users keep their previous alert choice.
 */
object NavigationAlerts {
    val on = mutableStateOf(true)

    fun init(context: Context) {
        val prefs = context.getSharedPreferences("vela_settings", Context.MODE_PRIVATE)
        if (!prefs.contains(KEY)) {
            val legacyEnabled = prefs.getBoolean("spoken_alerts_only", true)
            prefs.edit().putBoolean(KEY, legacyEnabled).apply()
        }
        on.value = prefs.getBoolean(KEY, true)
    }

    fun set(context: Context, enabled: Boolean) {
        on.value = enabled
        context.getSharedPreferences("vela_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY, enabled)
            .apply()
    }

    private const val KEY = "navigation_alerts_enabled"
}
