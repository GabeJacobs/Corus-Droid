package fm.corus.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.isSystemInDarkTheme
import fm.corus.android.service.DeepLinkDestination
import fm.corus.android.ui.components.LocalPromptOverlayHost
import fm.corus.android.ui.components.PromptOverlayHost
import fm.corus.android.ui.components.rememberPromptOverlayHostState
import fm.corus.android.ui.navigation.MainTabScreen
import fm.corus.android.ui.screens.auth.AuthScreen
import fm.corus.android.ui.screens.auth.AuthViewModel
import fm.corus.android.ui.screens.auth.OnboardingScreen
import fm.corus.android.ui.screens.auth.SocialSetupFlow
import fm.corus.android.ui.screens.settings.AppearanceSettingsViewModel
import fm.corus.android.ui.theme.AppearanceMode
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusTheme
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import java.util.TimeZone

@Composable
fun CorusApp(
    needsBirthday: Boolean,
    deepLinkIntent: Intent? = null,
    pendingNotificationDestination: StateFlow<DeepLinkDestination?>? = null,
    onNotificationDestinationConsumed: () -> Unit = {},
) {
    val appearanceViewModel: AppearanceSettingsViewModel = hiltViewModel()
    val mode by appearanceViewModel.appearanceMode.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (mode) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK -> true
    }

    CorusTheme(darkTheme = darkTheme) {
        val viewModel: AuthViewModel = hiltViewModel()
        val authState by viewModel.authState.collectAsState()
        val referralWelcome by fm.corus.android.service.ReferralService.welcome.collectAsState()
        val referralIssue by fm.corus.android.service.ReferralService.completionIssue.collectAsState()
        LaunchedEffect(referralWelcome, referralIssue, authState) { if (referralWelcome != null || referralIssue != null) viewModel.showLateReferralOutcome() }
        val isConnected by viewModel.networkConnected.collectAsState()
        val signupGateRevision by viewModel.signupGateConfigRevision.collectAsState()

        LaunchedEffect(Unit) {
            viewModel.observeAuthState()
        }

        val context = LocalContext.current
        val gateEnabled = viewModel.lagosSignupGateEnabled
        val gateUid = FirebaseAuth.getInstance().currentUser?.uid
        val gatePrefs = remember(context) { context.getSharedPreferences("corus_signup_gate", 0) }
        var gateState by remember(gateUid) { mutableStateOf("clear") }
        var gateRetry by remember { mutableStateOf(0) }
        LaunchedEffect(gateUid, authState, gateEnabled, signupGateRevision, gateRetry) {
            val eligibleRoute = authState != AuthViewModel.AuthState.Loading &&
                authState != AuthViewModel.AuthState.SigningIn &&
                authState != AuthViewModel.AuthState.SignedOut && authState != AuthViewModel.AuthState.NeedsOnboarding
            if (!gateEnabled || gateUid == null || !eligibleRoute ||
                (TimeZone.getDefault().id != "Africa/Lagos" && !gatePrefs.getBoolean(gateUid, false))) {
                gateState = "clear"
            } else {
                gateState = "checking"
                try {
                    val response = FirebaseFunctions.getInstance().getHttpsCallable("getSignupGateStatus").call().await()
                    val blocked = (response.getData() as? Map<*, *>)?.get("blocked") as? Boolean
                        ?: throw IllegalStateException("Invalid signup review response")
                    gatePrefs.edit().putBoolean(gateUid, blocked).apply()
                    gateState = if (blocked) "blocked" else "clear"
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    gateState = "error"
                }
            }
        }
        LaunchedEffect(gateState) {
            if (gateState == "blocked") {
                kotlinx.coroutines.delay(30_000)
                gateRetry++
            }
        }
        val hapticManager = remember(context) { hapticManagerFromContext(context) }

        val promptOverlayHost = rememberPromptOverlayHostState()

        CompositionLocalProvider(
            LocalHapticManager provides hapticManager,
            LocalPromptOverlayHost provides promptOverlayHost,
        ) {
            CompactWidthContainer(modifier = Modifier.fillMaxSize()) {
                when (authState) {
                    AuthViewModel.AuthState.Loading -> {
                        Box(
                            Modifier.fillMaxSize().background(CorusColors.Background),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = CorusColors.Accent)
                        }
                    }
                    AuthViewModel.AuthState.SignedOut,
                    AuthViewModel.AuthState.SigningIn,
                    AuthViewModel.AuthState.NeedsOnboarding -> {
                        fm.corus.android.age.BirthdayStep(
                            required = needsBirthday,
                            uid = gateUid,
                            onBack = viewModel::signOut,
                            onShown = { viewModel.analyticsService.logEvent("onboarding_birthday_shown") },
                            signingIn = authState != AuthViewModel.AuthState.NeedsOnboarding,
                            signIn = {
                                AuthScreen(viewModel, finishingSignIn = authState != AuthViewModel.AuthState.SignedOut)
                            },
                        ) { OnboardingScreen() }
                    }
                    AuthViewModel.AuthState.ReferralOutcome -> { fm.corus.android.ui.screens.settings.ReferralOutcomeContent { viewModel.finishAfterClubOffer() } }
                    AuthViewModel.AuthState.OnboardingClubOffer -> {
                        fm.corus.android.ui.screens.subscription.CymbalClubOfferScreen(
                            sourceOverride = fm.corus.android.ui.screens.subscription.PaywallSource.ONBOARDING,
                            onBack = { viewModel.finishAfterClubOffer() },
                        )
                    }
                    AuthViewModel.AuthState.NeedsSocialSetup -> {
                        SocialSetupFlow(onFinished = { viewModel.finishSocialSetup() })
                    }
                    AuthViewModel.AuthState.SignedIn -> {
                        fm.corus.android.ui.screens.settings.ReferralWelcomeDialog()
                        MainTabScreen(
                            pendingNotificationDestination = pendingNotificationDestination,
                            onNotificationDestinationConsumed = onNotificationDestinationConsumed,
                        )
                    }
                }

                val globalReferralSheet by fm.corus.android.service.ReferralService.presentingInvite.collectAsState()
                if (globalReferralSheet) fm.corus.android.ui.screens.settings.ReferralScreen(onClose = { fm.corus.android.service.ReferralService.presentingInvite.value = false })

                AnimatedVisibility(
                    visible = !isConnected,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    OfflineBanner()
                }

                PromptOverlayHost(promptOverlayHost)
                if (gateEnabled && gateState != "clear") {
                    Column(modifier = Modifier.fillMaxSize().background(CorusColors.Background).clickable { }.padding(32.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (gateState == "checking") CircularProgressIndicator() else {
                            Text(if (gateState == "blocked") "Your account needs a review" else "Couldn’t check your account", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text(if (gateState == "blocked") "Please contact help@corus.fm with your username to request access." else "Please try again. If the problem continues, contact help@corus.fm.", modifier = Modifier.padding(vertical = 20.dp))
                            Button(onClick = { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:help@corus.fm?subject=Corus%20account%20review"))) }) { Text("Email support") }
                            Button(onClick = { gateRetry++ }) { Text("Try again") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineBanner() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.85f))
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.WifiOff,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.padding(end = 0.dp),
        )
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.connection_offline),
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
