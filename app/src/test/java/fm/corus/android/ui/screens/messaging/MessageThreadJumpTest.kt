package fm.corus.android.ui.screens.messaging

import android.app.Application
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MessageThreadJumpTest {
    @get:Rule val compose = createComposeRule()

    @Test fun acknowledgesOnlyAfterReachingLatestFromHistory() {
        val list = LazyListState(150, 22)
        compose.setContent {
            LazyColumn(Modifier.height(300.dp), state = list, reverseLayout = true) {
                items(200) { Spacer(Modifier.height(60.dp)) }
            }
        }
        compose.runOnIdle {
            assertEquals(150, list.firstVisibleItemIndex)
            var acknowledged = false
            runBlocking {
                list.jumpToLatestMessage {
                    assertEquals(0, list.firstVisibleItemIndex)
                    assertEquals(0, list.firstVisibleItemScrollOffset)
                    acknowledged = true
                }
            }
            assertEquals(true, acknowledged)
        }
    }
}
