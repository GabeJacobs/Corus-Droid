package fm.corus.android.ui.screens.live

internal object LiveSetlistAccess {
    fun canView(fullAccess: Boolean, freeAccess: Boolean, userId: String?, hostId: String,
                creatorId: String?, fromEndedRoom: Boolean = false, roomEnded: Boolean = true): Boolean =
        !userId.isNullOrBlank() && (!roomEnded || fullAccess || freeAccess || userId == hostId ||
            userId == creatorId || fromEndedRoom)

    fun canExport(fullAccess: Boolean): Boolean = fullAccess
}
