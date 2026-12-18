package fm.corus.android.age

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen
import androidx.lifecycle.lifecycleScope
import fm.corus.android.service.AnalyticsService
import fm.corus.android.service.RemoteConfigService
import fm.corus.android.ui.theme.CorusTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Called once during onCreate, before auth, deep links or the share composer. */
internal fun ComponentActivity.startWithAgeGate(
    config: RemoteConfigService,
    analytics: AnalyticsService,
    freshLaunch: Boolean,
    splash: SplashScreen? = null,
    start: (needsBirthday: Boolean) -> Unit,
) {
    if (!config.androidAgeGateEnabled) {
        start(false)
        return
    }
    val gate = PlayAgeGate.forActivity(this)
    var checking = true
    splash?.setKeepOnScreenCondition { checking }
    if (freshLaunch) analytics.logEvent("age_gate_check_started")
    lifecycleScope.launch {
        // The old play_recheck marker also covered timeouts and unverified users.
        // Only a confirmed restriction should survive an offline restart.
        val marker = File(noBackupFilesDir, "eligibility_recheck")
        val blocked = withContext(Dispatchers.IO) { marker.exists() }
        val decision = gate.evaluate(previouslyBlocked = blocked)
        withContext(Dispatchers.IO) {
            if (decision == GateDecision.Allow && blocked) marker.delete()
            if (decision == GateDecision.Underage && !blocked) {
                try {
                    marker.createNewFile()
                } catch (_: java.io.IOException) {
                    // Still enforce the restriction if storage is full.
                }
            }
        }
        if (isFinishing) return@launch
        when (decision) {
            GateDecision.Underage -> setContent {
                CorusTheme(darkTheme = isSystemInDarkTheme()) {
                    AgeGateScreen(::finish)
                }
            }
            GateDecision.Birthday -> start(true)
            GateDecision.Allow -> start(false)
        }
        checking = false
    }
}
