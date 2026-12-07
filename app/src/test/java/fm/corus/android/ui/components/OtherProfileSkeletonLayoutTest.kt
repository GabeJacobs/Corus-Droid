package fm.corus.android.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusSpacing
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class OtherProfileSkeletonLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun coldHeadersReserveOneBioLineAndTheActionRow() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f)) {
                Column {
                    Box(Modifier.testTag("without-avatar")) {
                        SkeletonProfileView(showIconHeaderRow = false)
                    }
                    Box(Modifier.testTag("with-avatar")) {
                        SkeletonProfileWithAvatar(avatarURL = null)
                    }
                }
            }
        }

        val expectedHeight = 88.dp + CorusSpacing.sm + // Identity and its top inset.
            CorusSpacing.sm + 18.dp + // One bio line.
            CorusSpacing.sm + CorusSpacing.profileActionHeight + CorusSpacing.lg
        for (header in listOf("without-avatar", "with-avatar")) {
            val bounds = compose.onNodeWithTag(header).getUnclippedBoundsInRoot()
            assertEquals(expectedHeight, bounds.bottom - bounds.top)
        }
    }
}
