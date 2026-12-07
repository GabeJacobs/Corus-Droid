package fm.corus.android.ui.screens.subscription

import android.app.Activity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.revenuecat.purchases.Package
import dagger.hilt.android.lifecycle.HiltViewModel
import fm.corus.android.data.repository.PurchaseOutcome
import fm.corus.android.data.repository.SubscriptionRepository
import fm.corus.android.domain.MusicServicePreference
import fm.corus.android.service.AnalyticsService
import fm.corus.android.service.RemoteConfigService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PaywallSource(val subtitle: String, val analyticsName: String) {
    MAP("See taste matches near you on the map — people who share your music and film taste.", "map"),
    MAP_LISTEN("Keep listening around the world. Unlock unlimited Listen Mode with Corus Club.", "map_listen"),
    MAP_WATCH("Keep discovering films. Unlock unlimited Watch Mode with Corus Club.", "map_watch"),
    DEFAULT("Support Corus. Get Perks.", "default"),
    VINYL_PICKER("Customize your vinyl and more.", "vinyl_picker"),
    FRAME_PICKER("Customize your frame and more.", "frame_picker"),
    FLAIR_PICKER("Customize your badge flair and more.", "flair_picker"),
    SPIN_PICKER("Make your vinyl spin and more.", "spin_picker"),
    STYLE_PICKER("Customize your profile style and more.", "style_picker"),
    POST_LIMIT("Unlock all features. Support Corus.", "post_limit"),
    ONBOARDING("Discover from real people you match with. Support an independent community.", "onboarding"),
    THIRD_POST("Discover from real people you match with. Support an independent community.", "third_post"),
    FIRST_POST("Support Corus. Get Perks.", "first_post"),
    TENTH_POST("Support Corus. Get Perks.", "tenth_post"),
    PLAYLIST_LIMIT("Unlock playlist generation.", "playlist_limit"),
    SAVE_LIMIT("Unlock unlimited saves.", "save_limit"),
    LIVE_HOST("", "live_host"),
    LIVE_HISTORY("", "live_history"),
    LIVE_CHAT_PHOTO("", "live_chat_photo"),
    LIVE_EXPORT("", "live_export"),
    FAVORITE_LIMIT("Unlock unlimited favorites.", "favorite_people_cap"),
    GIFT("Get 3 Gifts to thank people for great recommendations.", "gift"),
    SETTINGS("Support Corus. Get Perks.", "settings"),
    NEW_RELEASE_FILTER("Unlock new release feeds.", "new_release_filter"),
    TASTE_DISCOVERY("Find your kind of people. Explore your full taste match list and discover what you have in common.", "taste_discovery"),
    STAY_CLOSE("Keep Balanced and Stay Close with Corus Club.", "stay_close"),
    STAY_CLOSE_BANNER("Keep Balanced and Stay Close with Corus Club.", "stay_close_banner"),
    TASTE_MATCHES(
        "Get an always-fresh feed of music and film from people who match your taste.",
        "taste_matches",
    ),
    /** Tapped the in-feed free-trial banner (`taste_matches_free_trial` RC).
     *  Shares the eyebrow/copy treatment with [TASTE_MATCHES]. */
    TASTE_MATCHES_BANNER(
        "Get an always-fresh feed of music and film from people who match your taste.",
        "taste_matches_banner",
    ),
}

@HiltViewModel
class CymbalClubViewModel @Inject constructor(
    private val subscriptionRepository: SubscriptionRepository,
    private val analyticsService: AnalyticsService,
    val remoteConfig: RemoteConfigService,
    // Exposed so the paywall can drop the "Export playlists" perk for YouTube
    // Music viewers, who have no playlist export path yet.
    val musicServicePreference: MusicServicePreference,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val isClubMember = subscriptionRepository.isClubMember
    val hasStoreSubscription = subscriptionRepository.hasStoreSubscription
    val packages = subscriptionRepository.packages
    val currentOffering = subscriptionRepository.currentOffering

    private val _isPurchasing = MutableStateFlow(false)
    val isPurchasing: StateFlow<Boolean> = _isPurchasing.asStateFlow()

    private val _purchaseResult = MutableStateFlow<PurchaseResult?>(null)
    val purchaseResult: StateFlow<PurchaseResult?> = _purchaseResult.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val source: PaywallSource = savedStateHandle.get<String>("source")
        ?.let { name -> PaywallSource.entries.find { it.name == name } }
        ?: PaywallSource.DEFAULT

    val defaultPlan: String
        get() = if (remoteConfig.paywallDefaultYearly) "yearly" else "monthly"

    init {
        subscriptionRepository.fetchOfferings()
        viewModelScope.launch { subscriptionRepository.checkStatus() }
    }

    // `source` defaults to the nav-arg source (the full-screen route), but the
    // bottom-sheet paywalls pass their own `source` param explicitly — otherwise
    // every sheet presentation would log/attribute as `default`.
    fun logPaywallShown(source: PaywallSource = this.source, pkg: Package): Boolean {
        if (!subscriptionRepository.trackClubPaywallImpression(source.analyticsName, pkg)) return false
        analyticsService.logPaywallShown(source.analyticsName, defaultPlan,
            pkg.presentedOfferingContext.offeringIdentifier, pkg.product.id)
        if (source == PaywallSource.ONBOARDING) {
            analyticsService.logOnboardingClubOfferShown()
        }
        return true
    }

    fun logPaywallDismissed(source: PaywallSource = this.source, method: String? = null) {
        analyticsService.logPaywallDismissed()
        if (source == PaywallSource.ONBOARDING && method != null) {
            analyticsService.logOnboardingClubOfferSkipped(method)
        }
    }

    fun purchase(activity: Activity, pkg: Package, planName: String, source: PaywallSource = this.source) {
        _isPurchasing.value = true
        _errorMessage.value = null
        val offeringID = pkg.presentedOfferingContext.offeringIdentifier
        val productID = pkg.product.id
        analyticsService.logPurchaseStarted(planName, source.analyticsName, offeringID, productID)
        viewModelScope.launch {
            // Never let the purchase fire against RevenueCat's anonymous id: make
            // sure the SDK is aliased to the Firebase UID first. Otherwise the
            // webhook skips the INITIAL_PURCHASE and the server never sets
            // isClubMember, blocking the just-paid user until they restart.
            subscriptionRepository.ensureIdentified()
            subscriptionRepository.purchase(activity, pkg, source.analyticsName) { outcome ->
                _isPurchasing.value = false
                when (outcome) {
                    is PurchaseOutcome.Success -> {
                        analyticsService.logPurchaseCompleted(planName, source.analyticsName, offeringID, productID)
                        if (source == PaywallSource.ONBOARDING) {
                            analyticsService.logOnboardingClubOfferSubscribed(planName)
                        }
                        _purchaseResult.value = PurchaseResult.Success
                    }
                    is PurchaseOutcome.Cancelled -> {
                        _purchaseResult.value = PurchaseResult.Cancelled
                    }
                    is PurchaseOutcome.Failed -> {
                        analyticsService.logPurchaseFailed(planName, outcome.error, offeringID, productID)
                        _errorMessage.value = "Something went wrong. Please try again."
                        _purchaseResult.value = PurchaseResult.Failed
                    }
                }
            }
        }
    }

    fun restorePurchases() {
        _isPurchasing.value = true
        _errorMessage.value = null
        subscriptionRepository.restorePurchases { success ->
            _isPurchasing.value = false
            if (success) {
                analyticsService.logPurchaseRestored()
                _purchaseResult.value = PurchaseResult.Restored
            } else {
                analyticsService.logPurchaseRestoreFailed("No active subscription found")
                _errorMessage.value = "No active subscription found."
                _purchaseResult.value = PurchaseResult.NothingToRestore
            }
        }
    }

    fun clearResult() {
        _purchaseResult.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    enum class PurchaseResult {
        Success, Failed, Cancelled, Restored, NothingToRestore
    }
}
