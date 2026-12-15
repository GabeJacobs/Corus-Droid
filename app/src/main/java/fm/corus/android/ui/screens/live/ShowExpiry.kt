package fm.corus.android.ui.screens.live

import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code

internal fun unavailable(error: Throwable) = (error as? FirebaseFunctionsException)?.code in setOf(
    Code.INVALID_ARGUMENT, Code.PERMISSION_DENIED, Code.NOT_FOUND, Code.FAILED_PRECONDITION
)

internal fun LiveFields.inviteOpen(now: Long) = text("status") == "scheduled" && now <= number("startsAt") + 1800000

internal fun LiveFields.inviteState(inviteAt: Long, now: Long): String {
    if (inviteAt <= 0 || (containsKey("inviteAt") && number("inviteAt") != inviteAt)) return "expired"
    return when(val answer=text("invitation")) {
        "accepted", "declined" -> answer
        "pending" -> if (inviteOpen(now)) answer else "expired"
        else -> "expired"
    }
}
