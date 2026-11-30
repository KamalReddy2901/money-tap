package app.moneytap.phone.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small, non-sensitive preferences. Budgets are optional and off by default. */
data class AppSettings(
    val demoMode: Boolean = false,
    val monthlyBudgetPaise: Long? = null,
    val dailyTargetPaise: Long? = null,
    val warnAtPercent: Int = 80,
    val smsDetection: Boolean = false,
    val notificationDetection: Boolean = false,
    val autoConfirmTrusted: Boolean = false,
    val hideAmountsOnWatch: Boolean = false,
    val hideAmountsInNotifications: Boolean = false,
    val reviewNotifications: Boolean = true,
    val appLock: Boolean = false,
    val onboardingDone: Boolean = false,
    val unrecognisedBankMessages: Int = 0,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("money_tap_settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    private fun read() = AppSettings(
        demoMode = prefs.getBoolean("demoMode", false),
        monthlyBudgetPaise = prefs.getLong("monthlyBudgetPaise", -1).takeIf { it > 0 },
        dailyTargetPaise = prefs.getLong("dailyTargetPaise", -1).takeIf { it > 0 },
        warnAtPercent = prefs.getInt("warnAtPercent", 80),
        smsDetection = prefs.getBoolean("smsDetection", false),
        notificationDetection = prefs.getBoolean("notificationDetection", false),
        autoConfirmTrusted = prefs.getBoolean("autoConfirmTrusted", false),
        hideAmountsOnWatch = prefs.getBoolean("hideAmountsOnWatch", false),
        hideAmountsInNotifications = prefs.getBoolean("hideAmountsInNotifications", false),
        reviewNotifications = prefs.getBoolean("reviewNotifications", true),
        appLock = prefs.getBoolean("appLock", false),
        onboardingDone = prefs.getBoolean("onboardingDone", false),
        unrecognisedBankMessages = prefs.getInt("unrecognisedBankMessages", 0),
    )

    @Synchronized
    fun update(block: (AppSettings) -> AppSettings) {
        val n = block(_state.value)
        prefs.edit()
            .putBoolean("demoMode", n.demoMode)
            .putLong("monthlyBudgetPaise", n.monthlyBudgetPaise ?: -1)
            .putLong("dailyTargetPaise", n.dailyTargetPaise ?: -1)
            .putInt("warnAtPercent", n.warnAtPercent)
            .putBoolean("smsDetection", n.smsDetection)
            .putBoolean("notificationDetection", n.notificationDetection)
            .putBoolean("autoConfirmTrusted", n.autoConfirmTrusted)
            .putBoolean("hideAmountsOnWatch", n.hideAmountsOnWatch)
            .putBoolean("hideAmountsInNotifications", n.hideAmountsInNotifications)
            .putBoolean("reviewNotifications", n.reviewNotifications)
            .putBoolean("appLock", n.appLock)
            .putBoolean("onboardingDone", n.onboardingDone)
            .putInt("unrecognisedBankMessages", n.unrecognisedBankMessages)
            .apply()
        _state.value = n
    }

    fun clear() {
        prefs.edit().clear().apply()
        _state.value = AppSettings()
    }
}
