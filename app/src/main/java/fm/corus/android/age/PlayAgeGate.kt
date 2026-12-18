package fm.corus.android.age

import android.app.Activity
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.ApplicableAgeFeaturesRequest
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.ApplicableAgeFeature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal enum class GateDecision { Allow, Underage, Birthday }

// No Play responses, install IDs or derived age groups leave this check.
internal class PlayAgeGate(
    private val mandatory: suspend () -> Boolean,
    private val access: suspend () -> Int?,
    private val range: suspend () -> Pair<Int?, Int?>,
) {
    suspend fun evaluate(previouslyBlocked: Boolean = false): GateDecision {
        val fallback = if (previouslyBlocked) GateDecision.Underage else GateDecision.Birthday
        return try {
            withTimeoutOrNull(3000L) {
                // Only request a range where sharing is silent. Unresolved status
                // (including VERIFICATION_REQUIRED) never starts an external activity.
                if (!mandatory() || access() != AgeSignalsStatus.SHARED) {
                    return@withTimeoutOrNull fallback
                }
                val (lower, upper) = range()
                when {
                    lower != null && (lower < 0 || (upper != null && lower > upper)) -> fallback
                    upper != null && upper in 0..12 -> GateDecision.Underage
                    lower != null && lower >= 13 -> GateDecision.Allow
                    else -> fallback
                }
            } ?: fallback
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            fallback
        } catch (_: Exception) {
            fallback
        }
    }

    companion object {
        fun forActivity(activity: Activity): PlayAgeGate {
            val manager by lazy { AgeSignalsManagerFactory.create(activity.applicationContext) }
            return PlayAgeGate(
                mandatory = {
                    val request = ApplicableAgeFeaturesRequest.builder().build()
                    manager.getApplicableAgeFeatures(request).await().features()
                        .contains(ApplicableAgeFeature.MANDATORY_SHARING)
                },
                access = {
                    // Voluntary access may trigger a Play dialog. Never request it here.
                    val request = AgeSignalsAccessRequest.builder().setActivity(activity).build()
                    manager.requestAgeSignalsAccess(request).await().ageSignalsStatus()
                },
                range = {
                    val result = manager.checkAgeSignals(AgeSignalsRequest.builder().build()).await()
                    // Significant change approval is not the same as general app consent.
                    result.ageLower() to result.ageUpper()
                },
            )
        }
    }
}
