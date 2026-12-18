package fm.corus.android.age

import com.google.android.play.agesignals.model.AgeSignalsStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayAgeGateTest {
    @Test fun noVoluntaryPrompt() = runTest {
        val gate = PlayAgeGate({ false }, { throw AssertionError() }, { throw AssertionError() })
        assertEquals(GateDecision.Birthday, gate.evaluate())
    }

    @Test fun inclusiveUnderThirteenOnly() = runTest {
        suspend fun decide(lower: Int?, upper: Int?) =
            PlayAgeGate({ true }, { AgeSignalsStatus.SHARED }, { lower to upper }).evaluate()
        assertEquals(GateDecision.Underage, decide(0, 12))
        assertEquals(GateDecision.Underage, decide(11, 12))
        assertEquals(GateDecision.Birthday, decide(0, 14))
        assertEquals(GateDecision.Allow, decide(13, 15))
        assertEquals(GateDecision.Allow, decide(16, 17))
        assertEquals(GateDecision.Allow, decide(18, null))
        assertEquals(GateDecision.Birthday, decide(null, null))
        assertEquals(GateDecision.Birthday, decide(14, 12))
    }

    @Test fun unresolvedStatusUsesBirthdayWithoutRequestingRange() = runTest {
        for (status in listOf(AgeSignalsStatus.VERIFICATION_REQUIRED, AgeSignalsStatus.NOT_SHARED, null)) {
            val gate = PlayAgeGate({ true }, { status }, { throw AssertionError() })
            assertEquals(GateDecision.Birthday, gate.evaluate())
        }
    }

    @Test fun confirmedEligibleCanClearPreviousRestriction() = runTest {
        val gate = PlayAgeGate({ true }, { AgeSignalsStatus.SHARED }, { 13 to 15 })
        assertEquals(GateDecision.Allow, gate.evaluate(previouslyBlocked = true))
    }

    @Test fun timeoutBeforeAndAfterMandatoryDiscovery() = runTest {
        val unknown = PlayAgeGate({ delay(10000); true }, { null }, { throw AssertionError() })
        val mandatory = PlayAgeGate({ true }, { delay(10000); null }, { throw AssertionError() })
        assertEquals(GateDecision.Birthday, unknown.evaluate())
        assertEquals(GateDecision.Birthday, mandatory.evaluate())
    }

    @Test fun unavailablePlayDoesNotLockOutUnidentifiedRegion() = runTest {
        val gate = PlayAgeGate({ error("unavailable") }, { null }, { throw AssertionError() })
        assertEquals(GateDecision.Birthday, gate.evaluate())
        assertEquals(GateDecision.Underage, gate.evaluate(previouslyBlocked = true))
    }
}
