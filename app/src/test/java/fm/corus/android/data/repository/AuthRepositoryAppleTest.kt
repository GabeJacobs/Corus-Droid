package fm.corus.android.data.repository

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AdditionalUserInfo
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.messaging.FirebaseMessaging
import fm.corus.android.TestEnvironment
import fm.corus.android.data.local.OnboardingLocalStore
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.data.remote.FirebaseStorageDataSource
import fm.corus.android.data.remote.FirestoreDataSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AuthRepositoryAppleTest {

    private val context = mock<Context>()
    private val auth = mock<FirebaseAuth>()
    private val firestoreDataSource = mock<FirestoreDataSource>()
    private val storageDataSource = mock<FirebaseStorageDataSource>()
    private val messaging = mock<FirebaseMessaging>()
    private val cloudFunctions = mock<CloudFunctionsDataSource>()
    private val onboardingLocalStore = mock<OnboardingLocalStore>()
    private val subscriptionRepository = mock<SubscriptionRepository>()
    private val activity = mock<Activity>()

    @Test
    fun `signInWithApple checks the auth URL before starting Firebase OAuth`() = runTest {
        val packageManager = mock<PackageManager>()
        whenever(activity.packageManager).thenReturn(packageManager)
        whenever(auth.customAuthDomain).thenReturn("auth.corus.fm")

        val result = runCatching { newRepo().signInWithApple(activity) }

        assertTrue(result.exceptionOrNull() is AppleSignInBrowserUnavailableException)
        val intent = argumentCaptor<Intent>()
        verify(packageManager).resolveActivity(intent.capture(), eq(PackageManager.MATCH_DEFAULT_ONLY))
        assertEquals(Intent.ACTION_VIEW, intent.firstValue.action)
        val expectedUrl = if (TestEnvironment.isActive) {
            "http://${TestEnvironment.host}:${TestEnvironment.AUTH_PORT}/emulator/auth/handler"
        } else {
            "https://auth.corus.fm/__/auth/handler"
        }
        assertEquals(expectedUrl, intent.firstValue.dataString)
        verify(auth, never()).startActivityForSignInWithProvider(eq(activity), any())
    }

    private fun newRepo() = AuthRepository(
        context,
        auth,
        firestoreDataSource,
        storageDataSource,
        messaging,
        cloudFunctions,
        onboardingLocalStore,
        subscriptionRepository,
    )

    @Test
    fun `signInWithApple resumes pending auth result for new user`() = runTest {
        val user = mock<FirebaseUser>()
        val additionalUserInfo = mock<AdditionalUserInfo> { on { isNewUser } doReturn true }
        val authResult = mock<AuthResult> {
            on { it.user } doReturn user
            on { it.additionalUserInfo } doReturn additionalUserInfo
        }
        whenever(auth.pendingAuthResult).thenReturn(Tasks.forResult(authResult))

        val isNewUser = newRepo().signInWithApple(activity)

        assertEquals(true, isNewUser)
        verify(activity, never()).packageManager
        verify(auth, never()).startActivityForSignInWithProvider(eq(activity), any())
    }

    @Test
    fun `signInWithApple resumes pending auth result for returning user`() = runTest {
        val user = mock<FirebaseUser>()
        val additionalUserInfo = mock<AdditionalUserInfo> { on { isNewUser } doReturn false }
        val authResult = mock<AuthResult> {
            on { it.user } doReturn user
            on { it.additionalUserInfo } doReturn additionalUserInfo
        }
        whenever(auth.pendingAuthResult).thenReturn(Tasks.forResult(authResult))

        val repo = newRepo()
        val isNewUser = repo.signInWithApple(activity)

        assertEquals(false, isNewUser)
        assertSame(user, repo.currentUser.value)
    }

    @Test
    fun `signInWithApple defaults to not-new-user when additionalUserInfo is missing`() = runTest {
        val user = mock<FirebaseUser>()
        val authResult = mock<AuthResult> {
            on { it.user } doReturn user
            on { it.additionalUserInfo } doReturn null
        }
        whenever(auth.pendingAuthResult).thenReturn(Tasks.forResult(authResult))

        val isNewUser = newRepo().signInWithApple(activity)

        assertEquals(false, isNewUser)
    }
}
