package fm.corus.android.ui.screens.subscription

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.models.Period
import fm.corus.android.R
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.components.VennDiagramIcon
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.bottomSheetMaxHeight
import fm.corus.android.domain.PlaylistTrialField
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Currency

internal object ClubOnboardingPaywallContract {
    val vinylSize = 112.dp
    val extraBenefitMinimumContentHeight = 440.dp
    val expandedBenefitMinimumContentHeight = 560.dp
    val subtitleMaxWidth = 280.dp
    val closeTapTargetSize = 48.dp

    // Mid-height phones need less decorative space so the review attribution
    // stays above the scroll viewport's edge and the pinned purchase controls.
    fun headerVerticalPadding(contentHeight: Dp): Dp =
        if (contentHeight < expandedBenefitMinimumContentHeight) 20.dp else 36.dp

    data class PlayStoreReview(val quote: Int, val name: Int)

    val playStoreReviews = listOf(
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_toby_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_toby_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_voidlike_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_voidlike_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_audible_orange_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_audible_orange_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_freakybr0_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_freakybr0_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_eh7429_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_eh7429_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_russell_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_russell_name,
        ),
        PlayStoreReview(
            fm.corus.android.localization.CorusStrings.club_onboarding_review_dakota_quote,
            fm.corus.android.localization.CorusStrings.club_onboarding_review_dakota_name,
        ),
    )

    fun renewalStringResource(hasTrial: Boolean): Int = if (hasTrial) {
        fm.corus.android.localization.CorusStrings.club_onboarding_renewal
    } else {
        fm.corus.android.localization.CorusStrings.club_onboarding_renewal_no_trial
    }

    fun showsReviews(contentHeight: Dp): Boolean =
        contentHeight >= extraBenefitMinimumContentHeight

    fun showsSocialProof(contentHeight: Dp): Boolean =
        contentHeight >= expandedBenefitMinimumContentHeight &&
            !showsReviews(contentHeight)

    val benefitStringResources get() = benefitStringResources(false)

    fun benefitStringResources(freePrivateHosting: Boolean) = listOf(
        if (freePrivateHosting) fm.corus.android.localization.CorusStrings.club_host_public_listening_rooms
        else fm.corus.android.localization.CorusStrings.club_host_live_listening_rooms,
        fm.corus.android.localization.CorusStrings.club_feature_unlock_all_taste_matches,
        R.string.club_onboarding_customize_profile,
    )
}

// Inside a ModalBottomSheet, LocalContext.current is a ContextWrapper around the
// Activity, not the Activity itself, so a direct `as? Activity` cast returns null
// and purchase() never fires. Walk the wrapper chain to find the host Activity.
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// --- Trial detection helpers ---

private fun trialDurationText(context: Context, pkg: Package?): String? =
    fm.corus.android.ui.components.clubTrialDurationText(context, pkg?.product?.defaultOption?.freePhase?.billingPeriod)

private fun ctaText(context: Context, selectedPackage: Package?, isClubMember: Boolean): String {
    if (isClubMember) return context.getString(fm.corus.android.localization.CorusStrings.club_cta_member)
    val trial = trialDurationText(context, selectedPackage)
    return if (trial != null) context.getString(R.string.club_cta_try_free_format, trial) else context.getString(fm.corus.android.localization.CorusStrings.club_cta_join)
}

private fun monthlyDetailText(context: Context, pkg: Package?, price: String): String {
    val trial = trialDurationText(context, pkg)
    return if (trial != null) context.getString(R.string.club_monthly_detail_trial_format, trial, price)
    else context.getString(R.string.club_monthly_detail_billed_format, price)
}

private fun yearlyDetailText(context: Context, pkg: Package?, price: String, monthlyEquivalent: String): String {
    val trial = trialDurationText(context, pkg)
    return if (trial != null) context.getString(R.string.club_yearly_detail_trial_format, trial, price)
    else context.getString(R.string.club_yearly_detail_only_format, monthlyEquivalent)
}

private fun liveHostYearlyDetailText(context: Context, pkg: Package?): String {
    val price = pkg?.product?.price ?: return context.getString(R.string.club_live_host_plan_unavailable)
    val trial = trialDurationText(context, pkg)
    if (trial != null) return context.getString(R.string.club_yearly_detail_trial_format, trial, price.formatted)

    val equivalent = runCatching {
        val billingCurrency = Currency.getInstance(price.currencyCode)
        NumberFormat.getCurrencyInstance(context.resources.configuration.locales[0]).apply {
            currency = billingCurrency
            minimumFractionDigits = billingCurrency.defaultFractionDigits.coerceAtLeast(0)
            maximumFractionDigits = minimumFractionDigits
        }.format(price.amountMicros / 12_000_000.0)
    }.getOrNull()
    return if (equivalent == null) context.getString(R.string.club_live_host_yearly_billed)
    else context.getString(R.string.club_live_host_yearly_equivalent, equivalent)
}

private fun onboardingPlanDetailText(context: Context, pkg: Package?, noTrialText: String): String {
    val trial = trialDurationText(context, pkg)
    return trial?.let { context.getString(R.string.club_plan_detail_trial_only, it) } ?: noTrialText
}

// Percent saved by the yearly plan vs. 12× the monthly plan, computed live from
// the RevenueCat prices so remote price changes are reflected. Returns null when
// prices aren't loaded yet or the discount is negligible (<5%), so the caller
// shows no badge rather than a stale hardcoded percentage.
private fun savingsBadge(monthly: Package?, yearly: Package?): String? {
    val m = monthly?.product?.price?.amountMicros ?: return null
    val y = yearly?.product?.price?.amountMicros ?: return null
    if (m <= 0L) return null
    val yearlyAsMonthly = y / 12.0
    if (yearlyAsMonthly >= m) return null
    val pct = Math.round((1.0 - yearlyAsMonthly / m) * 100).toInt()
    if (pct < 5) return null
    return "SAVE $pct%"
}

@Composable
private fun playlistLimitSubtitle(context: PlaylistTrialField?): String {
    return when (context) {
        PlaylistTrialField.Feed -> stringResource(fm.corus.android.localization.CorusStrings.paywall_playlist_limit_feed)
        PlaylistTrialField.OwnProfile -> stringResource(fm.corus.android.localization.CorusStrings.paywall_playlist_limit_feed)
        PlaylistTrialField.OtherProfile -> stringResource(fm.corus.android.localization.CorusStrings.paywall_playlist_limit_feed)
        PlaylistTrialField.Hashtag -> stringResource(fm.corus.android.localization.CorusStrings.paywall_playlist_limit_feed)
        null -> stringResource(fm.corus.android.localization.CorusStrings.club_subtitle_playlist_limit)
    }
}

/**
 * The FULL-SCREEN paywall's flexible middle region: the header + feature list,
 * sitting between the close button and the pinned plan cards / CTA.
 *
 * The column min-height-matches its viewport, but content starts at the top. This
 * avoids manufacturing a large gap above the vinyl on tall phones while retaining
 * overflow scrolling for compact screens and large accessibility text.
 *
 * (The sheet variant instead wraps its height to the content, so it needs no
 * centering — see CymbalClubOfferSheet.)
 */
@Composable
internal fun ColumnScope.CenteredScrollRegion(
    verticalPadding: (availableHeight: Dp) -> Dp,
    content: @Composable ColumnScope.(availableHeight: Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
    ) {
        val availableHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(vertical = verticalPadding(availableHeight)),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content(availableHeight) }
    }
}

@Composable
internal fun ClubCloseButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(ClubOnboardingPaywallContract.closeTapTargetSize),
    ) {
        Icon(
            Icons.Filled.Close,
            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.concert_close),
            tint = CorusColors.Secondary,
        )
    }
}

// --- Full-screen paywall ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CymbalClubOfferScreen(
    viewModel: CymbalClubViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    sourceOverride: PaywallSource? = null,
) {
    val source = sourceOverride ?: viewModel.source
    val isOnboarding = source == PaywallSource.ONBOARDING
    val hostingConfigRevision by viewModel.remoteConfig.revision.collectAsState()
    val freePrivateHosting = remember(hostingConfigRevision) { viewModel.remoteConfig.liveFreePrivateHostingEnabled }
    val packages by viewModel.packages.collectAsState()
    val isPurchasing by viewModel.isPurchasing.collectAsState()
    val purchaseResult by viewModel.purchaseResult.collectAsState()
    val isClubMember by viewModel.isClubMember.collectAsState()
    val hasStoreSubscription by viewModel.hasStoreSubscription.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val context = LocalContext.current
    val activity = context.findActivity()

    var selectedPlan by remember { mutableStateOf(viewModel.defaultPlan) }
    var userSelectedPlan by remember { mutableStateOf(false) }
    var didLogOnboardingSkip by remember { mutableStateOf(false) }

    val logDismissal: (String?) -> Unit = { method ->
        if (!isOnboarding || !didLogOnboardingSkip) {
            if (isOnboarding) didLogOnboardingSkip = true
            viewModel.logPaywallDismissed(source, method)
        }
    }

    val monthlyPackage = packages.firstOrNull { it.identifier == "\$rc_monthly" }
    val yearlyPackage = packages.firstOrNull { it.identifier == "\$rc_annual" }
    val selectedPackage = if (selectedPlan == "yearly") yearlyPackage else monthlyPackage
    TrackClubPaywallExposure(viewModel, source, selectedPackage)

    // The view model is scoped to the host screen, so a stale error from a previous presentation would still
    // be set — clear it so each presentation starts clean.
    LaunchedEffect(Unit) {
        viewModel.clearError()
    }

    LaunchedEffect(isClubMember) {
        if (isOnboarding && isClubMember) onBack()
    }
    LaunchedEffect(packages) {
        if (packages.isNotEmpty() && (!userSelectedPlan || selectedPackage == null)) {
            if (selectedPackage == null) selectedPlan = if (monthlyPackage != null) "monthly" else "yearly"
            if (isOnboarding && trialDurationText(context, if (selectedPlan == "yearly") yearlyPackage else monthlyPackage) == null) {
                if (trialDurationText(context, monthlyPackage) != null) selectedPlan = "monthly"
                else if (trialDurationText(context, yearlyPackage) != null) selectedPlan = "yearly"
            }
        }
    }
    androidx.activity.compose.BackHandler(enabled = isOnboarding) {
        if (!isPurchasing) {
            logDismissal("system_back")
            onBack()
        }
    }

    // Handle purchase result
    LaunchedEffect(purchaseResult) {
        when (purchaseResult) {
            CymbalClubViewModel.PurchaseResult.Success -> {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.club_toast_welcome))
                viewModel.clearResult()
                onBack()
            }
            CymbalClubViewModel.PurchaseResult.Restored -> {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.club_toast_restored))
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.Cancelled -> {
                // Silent dismiss — no toast, no error (matches iOS)
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.NothingToRestore -> {
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.Failed -> {
                viewModel.clearResult()
            }
            null -> {}
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold { padding ->
        // Two-zone layout (mirrors iOS): the header + features scroll in a
        // flexible region, while the plan cards, CTA, and footer links are
        // PINNED to the bottom so "Restore Purchases" / "Terms" / "Privacy" are
        // always visible and can never be pushed under the CTA. The Scaffold's
        // content padding already reserves the system navigation-bar inset.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── Scrollable header + features ──
            CenteredScrollRegion(
                verticalPadding = { availableHeight ->
                    if (isOnboarding) {
                        ClubOnboardingPaywallContract.headerVerticalPadding(availableHeight)
                    } else {
                        CorusSpacing.sm
                    }
                },
            ) { availableHeight ->
                if (isOnboarding) {
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                }
                fm.corus.android.ui.components.CymbalClubVinyl(
                    size = if (isOnboarding) ClubOnboardingPaywallContract.vinylSize else 140.dp,
                )

                Spacer(modifier = Modifier.height(CorusSpacing.xl))

                if (source == PaywallSource.POST_LIMIT) {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.club_post_limit_eyebrow),
                        style = CorusFont.caption.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
                        ),
                        color = CorusColors.Accent,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                }

                // Feature eyebrow when arriving from Taste Matches (menu tap or the
                // in-feed free-trial banner) — names the perk in the brand color,
                // mirroring the cold-start eyebrow.
                if (source == PaywallSource.MAP || source == PaywallSource.TASTE_MATCHES ||
                    source == PaywallSource.TASTE_MATCHES_BANNER
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        VennDiagramIcon(
                            size = 15.dp,
                            color = CorusColors.Accent,
                            shadedIntersection = true,
                        )
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches),
                            style = CorusFont.sectionHeader,
                            color = CorusColors.Accent,
                        )
                    }
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                }

                val trial = trialDurationText(context, selectedPackage)
                val heading = when {
                    !isOnboarding -> fm.corus.android.localization.CorusStrings.settings_row_join_club
                    trial != null && hasStoreSubscription == false -> fm.corus.android.localization.CorusStrings.for_you_preview_ended_trial_cta
                    else -> fm.corus.android.localization.CorusStrings.club_onboarding_heading
                }
                Text(
                    text = stringResource(heading),
                    textAlign = if (isOnboarding) TextAlign.Center else TextAlign.Unspecified,
                    modifier = if (isOnboarding) Modifier.padding(horizontal = CorusSpacing.lg) else Modifier,
                    style = CorusFont.appTitle,
                    color = CorusColors.Text,
                )

                // Post-limit: surface the trial with its duration when available,
                // otherwise the source's default subtitle ("Remove posting limits").

                Spacer(modifier = Modifier.height(CorusSpacing.sm))

                val subtitleText = when {
                    source == PaywallSource.LIVE_CHAT_PHOTO -> stringResource(fm.corus.android.localization.CorusStrings.live_chat_photo_paywall_subtitle)
                    source == PaywallSource.LIVE_HISTORY -> stringResource(fm.corus.android.localization.CorusStrings.club_live_history_subtitle)
                    source == PaywallSource.LIVE_EXPORT -> stringResource(fm.corus.android.localization.CorusStrings.club_live_export_subtitle)
                    source == PaywallSource.LIVE_HOST -> stringResource(if (freePrivateHosting) fm.corus.android.localization.CorusStrings.club_live_host_public_subtitle else fm.corus.android.localization.CorusStrings.club_live_host_subtitle)
                    source == PaywallSource.POST_LIMIT && trial != null ->
                        context.getString(R.string.club_subtitle_post_limit_trial_format, trial)
                    isOnboarding -> stringResource(fm.corus.android.localization.CorusStrings.club_onboarding_subtitle)
                    source == PaywallSource.STAY_CLOSE || source == PaywallSource.STAY_CLOSE_BANNER ->
                        stringResource(R.string.for_you_stay_close_club_subtitle)
                    else -> source.subtitle
                }

                Text(
                    text = subtitleText,
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = CorusSpacing.xl)
                        .then(
                            if (isOnboarding) Modifier.widthIn(max = ClubOnboardingPaywallContract.subtitleMaxWidth)
                            else Modifier,
                        ),
                )

                Spacer(modifier = Modifier.height(if (isOnboarding) CorusSpacing.xl else CorusSpacing.xxxl))

                // Features. Lead with the Taste Matches feed (when live) and profile
                // customization; "Unlimited posts" sits mid-list now that the free tier
                // is generous. Badge yields its slot to Taste Matches (mirrors iOS).
                val tasteMatchesEnabled = viewModel.remoteConfig.tasteMatchesEnabled
                Column(
                    modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    verticalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                ) {
                    if (isOnboarding) {
                        ClubOnboardingPaywallContract.benefitStringResources(freePrivateHosting).forEach { OnboardingBenefitRow(it) }
                    } else if (source.isGeneralOffer) {
                        GeneralClubBenefits(source, freePrivateHosting)
                    } else {
                        if (source == PaywallSource.LIVE_HOST) {
                            FeatureRow(icon = Icons.Filled.GraphicEq, text = stringResource(if (freePrivateHosting) fm.corus.android.localization.CorusStrings.club_host_public_listening_rooms else fm.corus.android.localization.CorusStrings.club_host_live_listening_rooms))
                        }
                        if (tasteMatchesEnabled) {
                            FeatureRow(text = stringResource(fm.corus.android.localization.CorusStrings.parity_f035d9bdea71)) {
                                VennDiagramIcon(size = 20.dp, color = CorusColors.Accent, shadedIntersection = true)
                            }
                        }
                        FeatureRow(icon = Icons.Filled.Brush, text = stringResource(fm.corus.android.localization.CorusStrings.parity_8624339e6a12))
                        FeatureRow(icon = Icons.Filled.AllInclusive, text = stringResource(fm.corus.android.localization.CorusStrings.parity_29a7a1e058da))
                        FeatureRow(icon = Icons.Filled.QueueMusic, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_past_live_rooms))
                        FeatureRow(icon = Icons.Filled.Favorite, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_support))
                        if (!tasteMatchesEnabled) {
                            FeatureRow(icon = Icons.Filled.Verified, text = stringResource(fm.corus.android.localization.CorusStrings.parity_5c419b5daae2))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(CorusSpacing.md))

                if (isOnboarding && ClubOnboardingPaywallContract.showsReviews(availableHeight)) {
                    OnboardingPlayStoreReviews()
                } else if (!isOnboarding) {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.club_disclaimer),
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xxl),
                    )
                }
            }

            // ── Pinned bottom: plan cards, CTA, footer (always visible) ──
            // Extra top padding sets the plan cards apart from the features
            // above, while the gap below them (before the CTA) stays tight —
            // grouping the cards with the button (matches iOS).
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CorusSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Plan selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CorusSpacing.xl),
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                ) {
                    val monthlyPrice = monthlyPackage?.product?.price?.formatted ?: if (isOnboarding) "—" else "$3.99"
                    val yearlyPrice = yearlyPackage?.product?.price?.formatted ?: if (isOnboarding) "—" else "$29.99"
                    val yearlyMonthly = "${"$"}${String.format("%.2f", (yearlyPackage?.product?.price?.amountMicros?.let { it / 1_000_000.0 } ?: 29.99) / 12)}"

                    PlanCard(
                        label = stringResource(fm.corus.android.localization.CorusStrings.club_plan_monthly),
                        price = stringResource(R.string.club_plan_monthly_price_format, monthlyPrice),
                        detail = if (isOnboarding) {
                            onboardingPlanDetailText(
                                context,
                                monthlyPackage,
                                context.getString(R.string.club_monthly_detail_billed_format, monthlyPrice),
                            )
                        } else {
                            monthlyDetailText(context, monthlyPackage, monthlyPrice)
                        },
                        isSelected = selectedPlan == "monthly",
                        onClick = { userSelectedPlan = true; selectedPlan = "monthly" },
                        modifier = Modifier.weight(1f),
                    )
                    PlanCard(
                        label = stringResource(fm.corus.android.localization.CorusStrings.club_plan_yearly),
                        price = stringResource(R.string.club_plan_yearly_price_format, yearlyPrice),
                        detail = if (isOnboarding) {
                            onboardingPlanDetailText(
                                context,
                                yearlyPackage,
                                context.getString(R.string.club_onboarding_yearly_billed, yearlyPrice),
                            )
                        } else {
                            yearlyDetailText(context, yearlyPackage, yearlyPrice, yearlyMonthly)
                        },
                        isSelected = selectedPlan == "yearly",
                        onClick = { userSelectedPlan = true; selectedPlan = "yearly" },
                        modifier = Modifier.weight(1f),
                        badge = savingsBadge(monthlyPackage, yearlyPackage),
                    )
                }

                // Inline purchase error (rare) renders only when present, so it
                // doesn't reserve a permanent gap between the plan cards and the CTA.
                errorMessage?.let {
                    Spacer(modifier = Modifier.height(CorusSpacing.sm))
                    Text(
                        text = it,
                        style = CorusFont.caption,
                        color = Color.Red,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    )
                }

                Spacer(modifier = Modifier.height(CorusSpacing.md))

                if (isClubMember && hasStoreSubscription == false) {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.club_gift_subscription_notice),
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl, vertical = CorusSpacing.sm),
                    )
                }

                // CTA button
                Button(
                    onClick = {
                        if (activity != null && selectedPackage != null) {
                            viewModel.purchase(activity, selectedPackage!!, selectedPlan, source)
                        }
                    },
                    enabled = !isPurchasing && selectedPackage != null && hasStoreSubscription == false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CorusSpacing.xl)
                        .height(56.dp),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CorusColors.Accent,
                        contentColor = Color.White,
                    ),
                ) {
                    if (isPurchasing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Text(
                            text = ctaText(context, selectedPackage, hasStoreSubscription == true),
                            style = CorusFont.button.copy(fontSize = 17.sp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(CorusSpacing.md))

                if (isOnboarding && selectedPackage != null) {
                    Text(
                        text = stringResource(
                            ClubOnboardingPaywallContract.renewalStringResource(
                                hasTrial = trialDurationText(context, selectedPackage) != null,
                            ),
                        ),
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (isOnboarding) {
                    TextButton(
                        onClick = {
                            logDismissal("maybe_later")
                            onBack()
                        },
                        enabled = !isPurchasing,
                    ) {
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.parity_27ad1d833422),
                            style = CorusFont.bodyMedium,
                            fontSize = 14.sp,
                            color = CorusColors.Secondary,
                        )
                    }
                }

                // Restore purchases + links
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { viewModel.restorePurchases() }) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.club_restore_purchases), style = CorusFont.caption, color = CorusColors.Secondary)
                    }
                    TextButton(onClick = {
                        try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://corus.fm/terms"))) } catch (_: Exception) { }
                    }) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.rail_terms), style = CorusFont.caption, color = CorusColors.Secondary)
                    }
                    TextButton(onClick = {
                        try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://corus.fm/privacy"))) } catch (_: Exception) { }
                    }) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.rail_privacy), style = CorusFont.caption, color = CorusColors.Secondary)
                    }
                }
            }
        }
        }

        // Overlay the close action instead of reserving a full app-bar row. The
        // status-bar inset keeps it below Samsung status icons, while the normal
        // page margin keeps the 48dp target away from the physical screen edge.
        ClubCloseButton(
            onClick = {
                logDismissal(if (isOnboarding) "close" else null)
                onBack()
            },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 4.dp, end = CorusSpacing.lg),
        )
    }
}

/**
 * Bottom-sheet content for the Corus Club offer / paywall.
 * Shown as a ModalBottomSheet from ProfileScreen (matches iOS sheet presentation).
 */
@Composable
fun CymbalClubOfferSheet(
    viewModel: CymbalClubViewModel = hiltViewModel(),
    source: PaywallSource = PaywallSource.DEFAULT,
    pinOffer: Boolean = false,
    playlistTrialContext: PlaylistTrialField? = null,
    onDismiss: () -> Unit = {},
    /** Called on [CymbalClubViewModel.PurchaseResult.Success] (never on a plain
     *  dismiss), before [onDismiss] — so the host can complete the action this
     *  paywall interrupted (e.g. the feed switching to Taste Matches).
     *  Membership is already synced to Firestore by then (the repository's
     *  purchase path awaits the sync before reporting success), so gated
     *  server calls made from the callback see the member status. */
    onPurchaseSuccess: () -> Unit = {},
) {
    val isLiveHost = source == PaywallSource.LIVE_HOST
    val giftConfigRevision by viewModel.remoteConfig.revision.collectAsState()
    val giftRefillPeriod = remember(giftConfigRevision) { viewModel.remoteConfig.giftRefillPeriod }
    val hostingConfigRevision by viewModel.remoteConfig.revision.collectAsState()
    val freePrivateHosting = remember(hostingConfigRevision) { viewModel.remoteConfig.liveFreePrivateHostingEnabled }
    val packages by viewModel.packages.collectAsState()
    val isPurchasing by viewModel.isPurchasing.collectAsState()
    val purchaseResult by viewModel.purchaseResult.collectAsState()
    val isClubMember by viewModel.isClubMember.collectAsState()
    val hasStoreSubscription by viewModel.hasStoreSubscription.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val context = LocalContext.current
    val activity = context.findActivity()

    var selectedPlan by remember { mutableStateOf(viewModel.defaultPlan) }

    val monthlyPackage = packages.firstOrNull { it.identifier == "\$rc_monthly" }
    val yearlyPackage = packages.firstOrNull { it.identifier == "\$rc_annual" }
    val selectedPackage = if (selectedPlan == "yearly") yearlyPackage else monthlyPackage
    TrackClubPaywallExposure(viewModel, source, selectedPackage)

    LaunchedEffect(packages) {
        if (selectedPackage == null) {
            if (monthlyPackage != null) selectedPlan = "monthly"
            else if (yearlyPackage != null) selectedPlan = "yearly"
        }
    }


    // The view model is scoped to the host screen, so a stale error from a previous presentation would still
    // be set — clear it so each presentation starts clean.
    LaunchedEffect(Unit) {
        viewModel.clearError()
    }

    LaunchedEffect(purchaseResult) {
        when (purchaseResult) {
            CymbalClubViewModel.PurchaseResult.Success -> {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.club_toast_welcome))
                viewModel.clearResult()
                onPurchaseSuccess()
                onDismiss()
            }
            CymbalClubViewModel.PurchaseResult.Restored -> {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.club_toast_restored))
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.Cancelled -> {
                // Silent dismiss — no toast, no error (matches iOS)
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.NothingToRestore -> {
                viewModel.clearResult()
            }
            CymbalClubViewModel.PurchaseResult.Failed -> {
                viewModel.clearResult()
            }
            null -> {}
        }
    }

    // Sheet height WRAPS the content (vinyl, ~5 feature rows, two plan cards,
    // CTA, footer ≈ 690dp), capped just shy of the screen. A fixed 94%-height
    // sheet looked right on a normal phone but on a tall device (Pixel 9 Pro,
    // ~950dp) it stretched far past the content, leaving a dead band of empty
    // space — so the sheet now shrinks to a right-sized card there while short
    // phones still get a near-full, scrollable sheet (see the fill=false weight
    // on the scroll region below). The cap keeps it below the status bar /
    // camera cutout and away from an awkward in-between height.
    //
    // Two-zone layout (mirrors iOS): the header + features scroll in a flexible
    // region, while the plan cards, CTA, and footer links are PINNED to the
    // bottom. This guarantees "Restore Purchases" / "Terms" / "Privacy" are
    // always visible — they can never be pushed under the CTA or the system
    // navigation bar (navigationBarsPadding reserves the gesture/button-bar
    // inset, since a ModalBottomSheet only insets its top edge).
    val maxSheetHeight = bottomSheetMaxHeight()
    // Mirrors iOS: this explanatory sentence is supplementary. It appears only
    // when the primary sheet content and purchase controls leave it enough room.
    val density = LocalDensity.current
    var closeHeightPx by remember(source) { mutableIntStateOf(0) }
    var primaryContentHeightPx by remember(source) { mutableIntStateOf(0) }
    var purchaseControlsHeightPx by remember(source) { mutableIntStateOf(0) }
    val disclaimerFits = with(density) {
        maxSheetHeight.roundToPx() - closeHeightPx - primaryContentHeightPx - purchaseControlsHeightPx - CorusSpacing.md.roundToPx() >= 80.dp.roundToPx()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Close button (fixed at the top)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = CorusSpacing.md)
                .onSizeChanged { closeHeightPx = it.height },
            contentAlignment = Alignment.TopEnd,
        ) {
            IconButton(onClick = {
                viewModel.logPaywallDismissed()
                onDismiss()
            }) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.concert_close),
                    tint = CorusColors.Secondary,
                )
            }
        }

        // ── Header + features ──
        // `weight(1f, fill = false)` lets this region SHRINK to its content so the
        // whole sheet can wrap (see maxSheetHeight above) — yet still get a bounded
        // height and scroll when content would overflow a short screen's cap.
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // Move the decorative top padding below the feature list so the
                // disclaimer has breathing room without growing the sheet.
                .padding(bottom = CorusSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { primaryContentHeightPx = it.height },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            // Spinning vinyl record
            fm.corus.android.ui.components.CymbalClubVinyl(size = 120.dp)

            Spacer(modifier = Modifier.height(CorusSpacing.lg))

            if (source == PaywallSource.POST_LIMIT) {
                Text(
                    text = stringResource(fm.corus.android.localization.CorusStrings.club_post_limit_eyebrow),
                    style = CorusFont.caption.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
                    ),
                    color = CorusColors.Accent,
                )
                Spacer(modifier = Modifier.height(CorusSpacing.xs))
            }

            // Feature eyebrow when arriving from Taste Matches (menu tap or the
            // in-feed free-trial banner) — names the perk in the brand color
            // (mirrors the full-screen paywall + iOS).
            if (source == PaywallSource.MAP || source == PaywallSource.TASTE_MATCHES || source == PaywallSource.TASTE_MATCHES_BANNER) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    VennDiagramIcon(
                        size = 15.dp,
                        color = CorusColors.Accent,
                        shadedIntersection = true,
                    )
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches),
                        style = CorusFont.sectionHeader,
                        color = CorusColors.Accent,
                    )
                }
                Spacer(modifier = Modifier.height(CorusSpacing.xs))
            }

            if (source == PaywallSource.PLAYLIST_LIMIT && playlistTrialContext != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.QueueMusic,
                        contentDescription = null,
                        tint = CorusColors.Accent,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.club_playlist_trial_used_eyebrow),
                        style = CorusFont.caption.copy(
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            letterSpacing = androidx.compose.ui.unit.TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
                        ),
                        color = CorusColors.Accent,
                    )
                }
                Spacer(modifier = Modifier.height(CorusSpacing.xs))
            }

            Text(
                text = stringResource(
                    if (isLiveHost) R.string.club_live_host_title
                    else fm.corus.android.localization.CorusStrings.settings_row_join_club
                ),
                textAlign = if (isLiveHost) TextAlign.Center else TextAlign.Unspecified,
                style = CorusFont.appTitle,
                color = CorusColors.Text,
            )

            Spacer(modifier = Modifier.height(CorusSpacing.xs))

            // Post-limit: surface the trial with its duration when available,
            // otherwise the source's default subtitle ("Remove posting limits").
            val trial = trialDurationText(context, selectedPackage)
            val subtitleText = when {
                    pinOffer -> "Pin your favorite song to your profile. Keep it featured even as you share new music."
                    source == PaywallSource.LIVE_CHAT_PHOTO -> stringResource(fm.corus.android.localization.CorusStrings.live_chat_photo_paywall_subtitle)
                    source == PaywallSource.LIVE_HISTORY -> stringResource(fm.corus.android.localization.CorusStrings.club_live_history_subtitle)
                    source == PaywallSource.LIVE_EXPORT -> stringResource(fm.corus.android.localization.CorusStrings.club_live_export_subtitle)
                isLiveHost -> stringResource(if (freePrivateHosting) fm.corus.android.localization.CorusStrings.club_live_host_public_subtitle else fm.corus.android.localization.CorusStrings.club_live_host_subtitle)
                source == PaywallSource.TASTE_DISCOVERY -> stringResource(fm.corus.android.localization.CorusStrings.taste_discovery_subtitle)
                source == PaywallSource.GIFT -> stringResource(fm.corus.android.localization.CorusStrings.club_subtitle_gift)
                source == PaywallSource.POST_LIMIT && trial != null ->
                    context.getString(R.string.club_subtitle_post_limit_trial_format, trial)
                source == PaywallSource.PLAYLIST_LIMIT && playlistTrialContext != null ->
                    playlistLimitSubtitle(playlistTrialContext)
                source == PaywallSource.STAY_CLOSE || source == PaywallSource.STAY_CLOSE_BANNER -> stringResource(R.string.for_you_stay_close_club_subtitle)
                else -> source.subtitle
            }

            Text(
                text = subtitleText,
                style = CorusFont.body,
                color = CorusColors.Secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = CorusSpacing.xl),
            )

            Spacer(modifier = Modifier.height(CorusSpacing.xl))

            // Features. Lead with the source-specific perk (when present) and the
            // Taste Matches feed, then profile customization; "Unlimited posts" sits
            // mid-list now that the free tier is generous (mirrors iOS + full paywall).
            val tasteMatchesEnabled = viewModel.remoteConfig.tasteMatchesEnabled
            Column(
                modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
            ) {
                if (source.isGeneralOffer) {
                    GeneralClubBenefits(source, freePrivateHosting)
                } else {
                    // Source-specific perk leads when present, since it's the reason the
                    // user opened the paywall (e.g. the favorites cap).
                    if (isLiveHost) {
                        FeatureRow(icon = Icons.Filled.GraphicEq, text = stringResource(if (freePrivateHosting) fm.corus.android.localization.CorusStrings.club_host_public_listening_rooms else fm.corus.android.localization.CorusStrings.club_host_live_listening_rooms))
                    }
                    if (source == PaywallSource.TASTE_DISCOVERY) {
                        FeatureRow(text = stringResource(fm.corus.android.localization.CorusStrings.taste_discovery_perk)) {
                            VennDiagramIcon(size = 20.dp, color = CorusColors.Accent, shadedIntersection = true)
                        }
                    }
                    if (source == PaywallSource.FAVORITE_LIMIT) {
                        FeatureRow(icon = Icons.Filled.Star, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_favorites))
                    }
                    if (source == PaywallSource.GIFT) {
                        FeatureRow(icon = Icons.Filled.CardGiftcard, text = stringResource(if (giftRefillPeriod == "daily") fm.corus.android.localization.CorusStrings.club_feature_gifts_daily else fm.corus.android.localization.CorusStrings.club_feature_gifts))
                    }
                    if (source != PaywallSource.TASTE_DISCOVERY && tasteMatchesEnabled) {
                        FeatureRow(text = stringResource(fm.corus.android.localization.CorusStrings.parity_f035d9bdea71)) {
                            VennDiagramIcon(size = 20.dp, color = CorusColors.Accent, shadedIntersection = true)
                        }
                    }
                    FeatureRow(icon = Icons.Filled.Brush, text = stringResource(fm.corus.android.localization.CorusStrings.parity_8624339e6a12))
                    // Free-tier posting is generous now, so this sits mid-list rather than
                    // leading; it's no longer the main draw.
                    if (source != PaywallSource.FIRST_POST) {
                        FeatureRow(icon = Icons.Filled.AllInclusive, text = stringResource(fm.corus.android.localization.CorusStrings.parity_29a7a1e058da))
                    }
                    FeatureRow(icon = Icons.Filled.QueueMusic, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_past_live_rooms))
                    if (!isLiveHost) {
                        FeatureRow(icon = Icons.Filled.Favorite, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_support))
                    }
                    // Drop the badge line on the favorites or Taste Matches paywalls
                    // to keep the list compact on phones (room is tight).
                    if (source != PaywallSource.FAVORITE_LIMIT && !tasteMatchesEnabled) {
                        FeatureRow(icon = Icons.Filled.Verified, text = stringResource(fm.corus.android.localization.CorusStrings.parity_5c419b5daae2))
                    }
                }
            }

            Spacer(modifier = Modifier.height(CorusSpacing.xl))
            }

            if (source != PaywallSource.ONBOARDING && disclaimerFits) {
                Text(
                    text = stringResource(
                        if (isLiveHost) R.string.club_live_host_disclaimer
                        else fm.corus.android.localization.CorusStrings.club_disclaimer
                    ),
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = CorusSpacing.xxl),
                )
            }
        }

        // ── Pinned bottom: plan cards, CTA, footer (always visible) ──
        // Extra top padding sets the plan cards apart from the features above,
        // while the gap below them (before the CTA) stays tight — grouping the
        // cards with the button (matches iOS).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = CorusSpacing.xl)
                .onSizeChanged { purchaseControlsHeightPx = it.height },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isLiveHost && packages.isEmpty()) {
                Text(
                    text = stringResource(R.string.club_live_host_loading_plans),
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CorusSpacing.xl),
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                ) {
                    val monthlyPrice = monthlyPackage?.product?.price?.formatted
                        ?: if (isLiveHost) "—" else stringResource(fm.corus.android.localization.CorusStrings.club_plan_monthly_default_price)
                    val yearlyPrice = yearlyPackage?.product?.price?.formatted
                        ?: if (isLiveHost) "—" else stringResource(fm.corus.android.localization.CorusStrings.club_plan_yearly_default_price)
                    val yearlyMonthly = "${"$"}${String.format("%.2f", (yearlyPackage?.product?.price?.amountMicros?.let { it / 1_000_000.0 } ?: 29.99) / 12)}"

                    PlanCard(
                        label = stringResource(fm.corus.android.localization.CorusStrings.club_plan_monthly),
                        price = stringResource(R.string.club_plan_monthly_price_format, monthlyPrice),
                        detail = if (isLiveHost && monthlyPackage == null) {
                            stringResource(R.string.club_live_host_plan_unavailable)
                        } else monthlyDetailText(context, monthlyPackage, monthlyPrice),
                        isSelected = selectedPlan == "monthly",
                        onClick = { selectedPlan = "monthly" },
                        modifier = Modifier.weight(1f),
                        detailMaxLines = if (isLiveHost) 2 else 1,
                    )
                    PlanCard(
                        label = stringResource(fm.corus.android.localization.CorusStrings.club_plan_yearly),
                        price = if (isLiveHost) yearlyPrice else stringResource(R.string.club_plan_yearly_price_format, yearlyPrice),
                        detail = if (isLiveHost) liveHostYearlyDetailText(context, yearlyPackage)
                            else yearlyDetailText(context, yearlyPackage, yearlyPrice, yearlyMonthly),
                        isSelected = selectedPlan == "yearly",
                        onClick = { selectedPlan = "yearly" },
                        modifier = Modifier.weight(1f),
                        detailMaxLines = if (isLiveHost) 2 else 1,
                        badge = savingsBadge(monthlyPackage, yearlyPackage),
                    )
                }
            }

            // Inline purchase error (rare) renders only when present, so it
            // doesn't reserve a permanent gap between the plan cards and the CTA.
            errorMessage?.let {
                Spacer(modifier = Modifier.height(CorusSpacing.sm))
                Text(
                    text = it,
                    style = CorusFont.caption,
                    color = Color.Red,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                )
            }

            Spacer(modifier = Modifier.height(CorusSpacing.md))

            if (isClubMember && hasStoreSubscription == false) {
                Text(
                    text = stringResource(fm.corus.android.localization.CorusStrings.club_gift_subscription_notice),
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = CorusSpacing.xl, vertical = CorusSpacing.sm),
                )
            }

            Button(
                onClick = {
                    if (activity != null && selectedPackage != null) {
                        viewModel.purchase(activity, selectedPackage!!, selectedPlan, source)
                    }
                },
                enabled = !isPurchasing && selectedPackage != null && hasStoreSubscription == false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.xl)
                    .height(48.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CorusColors.Accent,
                    contentColor = Color.White,
                ),
            ) {
                if (isPurchasing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Text(
                        text = ctaText(context, selectedPackage, hasStoreSubscription == true),
                        style = CorusFont.button,
                    )
                }
            }

            Spacer(modifier = Modifier.height(CorusSpacing.xs))

            Row(
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { viewModel.restorePurchases() }) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.club_restore_purchases), style = CorusFont.caption, color = CorusColors.Secondary)
                }
                TextButton(onClick = {
                    try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://corus.fm/terms"))) } catch (_: Exception) { }
                }) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.rail_terms), style = CorusFont.caption, color = CorusColors.Secondary)
                }
                TextButton(onClick = {
                    try { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://corus.fm/privacy"))) } catch (_: Exception) { }
                }) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.rail_privacy), style = CorusFont.caption, color = CorusColors.Secondary)
                }
            }

            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    }
}

@Composable
private fun OnboardingPlayStoreReviews() {
    val reviews = ClubOnboardingPaywallContract.playStoreReviews
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(reviews.size) {
        while (true) {
            delay(5_500)
            index = (index + 1) % reviews.size
        }
    }
    val review = reviews[index]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = review,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "onboardingReview",
        ) { shown ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 92.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "“${stringResource(shown.quote)}”",
                    style = CorusFont.bodyMedium,
                    color = CorusColors.Text,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(CorusSpacing.sm))
                Text(
                    text = stringResource(shown.name),
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(modifier = Modifier.height(CorusSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            reviews.forEachIndexed { i, _ ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (i == index) CorusColors.Accent
                            else CorusColors.Secondary.copy(alpha = 0.22f),
                        ),
                )
            }
        }
    }
}

private val PaywallSource.isLiveSetlistOffer: Boolean
    get() = this == PaywallSource.LIVE_HISTORY || this == PaywallSource.LIVE_EXPORT

private val PaywallSource.isGeneralOffer: Boolean
    get() = isLiveSetlistOffer || this in setOf(PaywallSource.LIVE_CHAT_PHOTO, PaywallSource.DEFAULT, PaywallSource.SETTINGS,
        PaywallSource.FIRST_POST, PaywallSource.THIRD_POST, PaywallSource.TENTH_POST)

@Composable
private fun GeneralClubBenefits(source: PaywallSource, freePrivateHosting: Boolean) {
    if (source.isLiveSetlistOffer) {
        FeatureRow(icon = Icons.Filled.QueueMusic, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_past_live_rooms))
    }
    ClubOnboardingPaywallContract.benefitStringResources(freePrivateHosting).forEach { stringRes ->
        if (source == PaywallSource.LIVE_CHAT_PHOTO && stringRes == fm.corus.android.localization.CorusStrings.club_feature_unlock_all_taste_matches) {
            FeatureRow(icon = Icons.Filled.Photo, text = stringResource(fm.corus.android.localization.CorusStrings.live_chat_photo_paywall_benefit))
        } else {
            OnboardingBenefitRow(stringRes)
        }
    }
    if (!source.isLiveSetlistOffer) {
        FeatureRow(icon = Icons.Filled.QueueMusic, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_past_live_rooms))
    }
    FeatureRow(icon = Icons.Filled.Favorite, text = stringResource(fm.corus.android.localization.CorusStrings.club_feature_support))
}

@Composable
internal fun OnboardingBenefitRow(stringRes: Int) {
    val text = stringResource(stringRes)
    when (stringRes) {
        fm.corus.android.localization.CorusStrings.club_feature_unlock_all_taste_matches -> FeatureRow(text = text) {
            VennDiagramIcon(size = 20.dp, color = CorusColors.Accent, shadedIntersection = true)
        }
        fm.corus.android.localization.CorusStrings.club_host_public_listening_rooms,
        fm.corus.android.localization.CorusStrings.club_host_live_listening_rooms -> FeatureRow(icon = Icons.Filled.GraphicEq, text = text)
        R.string.club_onboarding_customize_profile -> FeatureRow(icon = Icons.Filled.Brush, text = text)
    }
}

@Composable
private fun FeatureRow(icon: ImageVector, text: String) {
    FeatureRow(text = text) {
        Icon(
            icon,
            contentDescription = null,
            tint = CorusColors.Accent,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Feature row with a custom leading icon (e.g. the Taste Matches Venn). */
@Composable
private fun FeatureRow(text: String, icon: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
    ) {
        icon()
        Text(text = text, style = CorusFont.bodyMedium, color = CorusColors.Text)
    }
}

@Composable
private fun PlanCard(
    label: String,
    price: String,
    detail: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    detailMaxLines: Int = 1,
) {
    val borderWidth = if (isSelected) 2.dp else 1.dp
    val borderColor = if (isSelected) CorusColors.Accent else CorusColors.Secondary.copy(alpha = 0.2f)

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CorusSpacing.cornerRadiusMedium))
                .border(borderWidth, borderColor, RoundedCornerShape(CorusSpacing.cornerRadiusMedium))
                .clickable(onClick = onClick)
                .padding(CorusSpacing.lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = label, style = CorusFont.bodyMedium, color = CorusColors.Text)
                Icon(
                    imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = if (isSelected) CorusColors.Accent else CorusColors.Secondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.height(CorusSpacing.xs))
            Text(text = price, style = CorusFont.songTitleLarge, color = CorusColors.Text)
            Spacer(modifier = Modifier.height(CorusSpacing.xs))
            Text(
                text = detail,
                style = CorusFont.caption.copy(fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp)),
                color = CorusColors.Secondary,
                minLines = detailMaxLines,
                maxLines = detailMaxLines,
                softWrap = detailMaxLines > 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Badge overlay on top of card
        if (badge != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-10).dp),
                shape = RoundedCornerShape(50),
                color = CorusColors.Accent,
            ) {
                Text(
                    text = badge,
                    style = CorusFont.caption.copy(
                        fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = CorusSpacing.sm, vertical = 4.dp),
                )
            }
        }
    }
}

/** Wait for actual packages, and deduplicate recompositions/refreshes per view. */
@Composable
private fun TrackClubPaywallExposure(viewModel: CymbalClubViewModel, source: PaywallSource, pkg: Package?) {
    val offering by viewModel.currentOffering.collectAsState()
    val exposure = remember(source) { fm.corus.android.service.ClubPaywallExposure() }
    androidx.compose.runtime.DisposableEffect(source) {
        onDispose { exposure.reset() }
    }
    LaunchedEffect(offering, pkg) {
        val id = offering?.identifier
        if (pkg != null && id != null && exposure.claim(id)) {
            if (!viewModel.logPaywallShown(source, pkg)) exposure.reset()
        }
    }
}
