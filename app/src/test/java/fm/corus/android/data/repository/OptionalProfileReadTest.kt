package fm.corus.android.data.repository

import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import fm.corus.android.data.model.CymbalUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class OptionalProfileReadTest {
    @Test fun deniedProfileDoesNotAbortRemainingLookups() = runTest {
        val visible = CymbalUser(id = "visible", username = "visible", displayName = "Visible")
        val profiles = listOf("hidden", "visible").mapNotNull { id ->
            optionalProfileRead {
                if (id == "hidden") throw FirebaseFirestoreException("Denied", Code.PERMISSION_DENIED)
                visible
            }
        }
        assertEquals(listOf(visible), profiles)
    }

    @Test fun cancellationAndOtherErrorsStillPropagate() = runTest {
        for (error in listOf(CancellationException(), FirebaseFirestoreException("Offline", Code.UNAVAILABLE))) {
            assertSame(error, runCatching { optionalProfileRead { throw error } }.exceptionOrNull())
        }
    }
}
