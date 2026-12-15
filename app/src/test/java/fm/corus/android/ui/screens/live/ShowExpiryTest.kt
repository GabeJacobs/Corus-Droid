package fm.corus.android.ui.screens.live
import org.junit.Test
import org.junit.Assert.*

class ShowExpiryTest {
    val show:LiveFields=mapOf("startsAt" to 2000000L,"status" to "scheduled","invitation" to "pending","inviteAt" to 11L)
    @Test fun dates() {
        for(s in listOf(-1801,-1800,-1,0,1800,1801)){
            val now=2000000L+s*1000
            assertEquals(s in -1800..1800, show.waiting(now))
            assertEquals(s < -1800, show.canRSVP(now))
            assertEquals(if(s<=1800)"pending" else "expired",show.inviteState(11,now))
        }
    }
    @Test fun rejectsMalformedOrMismatchedDetails() {
        val id="ExampleFixture001"
        val valid=show+mapOf("id" to id,"title" to "Show","hostId" to "host","shareCode" to "ABCD1234")
        assertTrue(valid.validDetail(id))
        assertTrue((valid+("status" to "ended")).validDetail("ABCD1234"))
        assertFalse(valid.validDetail("ABCD1235"))
        assertFalse((valid-"startsAt").validDetail(id))
        assertFalse((valid+("status" to "other")).validDetail(id))
    }
    @Test fun expired() {
        assertEquals("expired",show.inviteState(10,1000))
        assertEquals("expired",(show-"invitation").inviteState(11,1000))
        for(status in listOf("starting","live","ended","missed","cancelled"))
            assertEquals("expired",(show+("status" to status)).inviteState(11,1000))
        for(answer in listOf("accepted","declined"))
            assertEquals(answer,(show+("invitation" to answer)).inviteState(11,4000000))
    }
}
