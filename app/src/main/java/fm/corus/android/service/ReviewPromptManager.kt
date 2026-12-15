package fm.corus.android.service

import android.app.Activity
import android.content.Context
import com.google.android.play.core.review.ReviewInfo
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class ReviewPromptManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val remoteConfig: RemoteConfigService,
    private val analytics: AnalyticsService,
) {
    private val prefs = context.getSharedPreferences("review_prompt", Context.MODE_PRIVATE)
    private val _readyUserId = MutableStateFlow<String?>(null)
    val readyUserId = _readyUserId.asStateFlow()
    private var deferredUntilNextVisit = false

    fun beginVisit(userId: String, now: Long = System.currentTimeMillis()) {
        deferredUntilNextVisit = false
        recordActiveDay(userId, now)
        refresh(userId)
    }

    fun recordPublishedPost(
        userId: String,
        deferUntilNextVisit: Boolean,
        now: Long = System.currentTimeMillis(),
    ) {
        recordActiveDay(userId, now)
        if (!remoteConfig.reviewPromptEnabled || prefs.getInt("days.$userId", 0) < REQUIRED_ACTIVE_DAYS ||
            !hasNeverRequestedReview()
        ) return

        prefs.edit().putBoolean("pending.$userId", true).apply()
        if (deferUntilNextVisit) deferredUntilNextVisit = true
        refresh(userId)
    }

    fun deferForThisVisit() {
        deferredUntilNextVisit = true
        _readyUserId.value = null
    }

    suspend fun requestIfReady(activity: Activity, userId: String, canPresent: () -> Boolean) {
        if (_readyUserId.value != userId) return
        requestOnce(activity, userId, ReviewTrigger.POST, canPresent)
    }

    suspend fun requestAfterLiveRoom(activity: Activity, userId: String, canPresent: () -> Boolean) {
        requestOnce(activity, userId, ReviewTrigger.LIVE, canPresent)
    }

    private suspend fun requestOnce(
        activity: Activity,
        userId: String,
        trigger: ReviewTrigger,
        canPresent: () -> Boolean,
    ) {
        if (!hasNeverRequestedReview() || !remoteConfig.reviewPromptEnabled) return
        val manager = ReviewManagerFactory.create(context)
        val info = suspendCancellableCoroutine<ReviewInfo?> { continuation ->
            manager.requestReviewFlow().addOnCompleteListener { task ->
                continuation.resume(if (task.isSuccessful) task.result else null)
            }
        }
        if (trigger == ReviewTrigger.POST && _readyUserId.value != userId) return
        if (info == null || !canPresent() || !activity.hasWindowFocus()) {
            if (trigger == ReviewTrigger.POST) deferForThisVisit()
            return
        }
        if (!consumeRequest(userId, trigger = trigger)) return

        manager.launchReviewFlow(activity, info)
        analytics.logEvent("review_prompt_requested", mapOf("trigger" to trigger.analyticsValue))
    }

    // Both entry points share the same preference, including requests made by older versions.
    @Synchronized
    internal fun consumeRequest(
        userId: String,
        now: Long = System.currentTimeMillis(),
        trigger: ReviewTrigger = ReviewTrigger.POST,
    ): Boolean {
        if (!hasNeverRequestedReview() || !remoteConfig.reviewPromptEnabled ||
            (trigger == ReviewTrigger.POST && _readyUserId.value != userId)
        ) return false

        prefs.edit().putLong(KEY_LAST_REQUEST, now).remove("pending.$userId").apply()
        _readyUserId.value = null
        return true
    }

    internal enum class ReviewTrigger(val analyticsValue: String) {
        POST("post_published"),
        LIVE("live_room_ended"),
    }

    private fun refresh(userId: String) {
        _readyUserId.value = userId.takeIf {
            !deferredUntilNextVisit && hasNeverRequestedReview() && prefs.getBoolean("pending.$userId", false)
        }
    }

    private fun recordActiveDay(userId: String, now: Long) {
        val today = now / DAY_MS
        if (today <= prefs.getLong("last_day.$userId", 0)) return
        val count = prefs.getInt("days.$userId", 0)
        val edit = prefs.edit().putLong("last_day.$userId", today)
        if (count < REQUIRED_ACTIVE_DAYS) {
            edit.putInt("days.$userId", count + 1)
        }
        edit.apply()
    }

    private fun hasNeverRequestedReview(): Boolean = !prefs.contains(KEY_LAST_REQUEST)

    private companion object {
        const val KEY_LAST_REQUEST = "last_prompt_date"
        const val REQUIRED_ACTIVE_DAYS = 2
        const val DAY_MS = 86_400_000L
    }
}
