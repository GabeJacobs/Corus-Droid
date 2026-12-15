package fm.corus.android.domain

import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppleMusicAuthorizationTest {
    private val pm = mock<PackageManager>()
    private val activity = mock<Activity> { on { packageManager } doReturn pm }
    private val pkg = "com.apple.android.music"

    private fun installed(version: Int) {
        whenever(pm.getPackageInfo(pkg, 0)).thenReturn(PackageInfo().apply {
            versionCode = version
            applicationInfo = ApplicationInfo().apply { enabled = true }
        })
    }

    private fun verifyBrowserFallback() {
        assertFalse(activity.launchAppleMusicAuthorization { error("Unsafe SDK install") })
        verify(activity).startActivity(check {
            assertEquals(Intent.ACTION_VIEW, it.action)
            assertEquals("https://play.google.com/store/apps/details?id=$pkg", it.dataString)
        })
    }

    @Test fun missingAppAndMarketOpenBrowser() {
        whenever(pm.getPackageInfo(pkg, 0)).thenThrow(PackageManager.NameNotFoundException())
        verifyBrowserFallback()
    }

    @Test fun outdatedAppAndNoMarketOpenBrowser() {
        installed(764)
        verifyBrowserFallback()
    }

    @Test fun missingBrowserEndsWithoutWaitingForResult() {
        installed(764)
        doThrow(ActivityNotFoundException()).whenever(activity).startActivity(any())
        assertFalse(activity.launchAppleMusicAuthorization { error("Unsafe SDK install") })
    }

    @Test fun installedAppWorksEvenWithoutStore() {
        installed(765)
        val auth = Intent("auth")
        assertTrue(activity.launchAppleMusicAuthorization { auth })
        verify(activity).startActivityForResult(auth, AppleMusicPlayback.AUTH_REQUEST_CODE)
    }

    @Test fun storeAvailablePreservesSdkInstallFlow() {
        whenever(pm.resolveActivity(any(), any<Int>())).thenReturn(ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                applicationInfo = ApplicationInfo().apply { packageName = "store" }
                packageName = "store"
                name = "Install"
            }
        })
        val auth = Intent("auth")
        assertTrue(activity.launchAppleMusicAuthorization { auth })
        verify(activity).startActivityForResult(auth, AppleMusicPlayback.AUTH_REQUEST_CODE)
    }

    @Test fun restrictedLaunchReturnsWithoutCrashing() {
        installed(800)
        doThrow(SecurityException()).whenever(activity).startActivityForResult(any(), any())
        assertFalse(activity.launchAppleMusicAuthorization { Intent("auth") })
    }
}
