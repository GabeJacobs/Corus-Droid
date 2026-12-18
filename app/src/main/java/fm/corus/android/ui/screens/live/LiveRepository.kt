package fm.corus.android.ui.screens.live

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.data.remote.BandcampPlaybackService
import fm.corus.android.data.remote.FirebaseStorageDataSource
import fm.corus.android.data.repository.MusicSearchRepository
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.TrackSource
import fm.corus.android.data.model.recentShareRecipients
import fm.corus.android.data.repository.UserRepository
import fm.corus.android.domain.SongSetlistContext
import fm.corus.android.service.RemoteConfigService
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import fm.corus.android.data.remote.recordingSaveChanges
import kotlinx.coroutines.tasks.await

internal enum class ChatPageDirection { LIVE, PINNED, OLDER, NEWER }

internal data class LiveChatSnapshot(
    val messages: List<LiveMessage>,
    val fromCache: Boolean,
    val olderCursor: DocumentSnapshot? = null,
    val newest: DocumentSnapshot? = null,
    val oldest: DocumentSnapshot? = olderCursor,
)
internal const val liveRosterRequestTimeoutMs = 4_000L

internal fun Throwable.isLiveRoomNameRejected(): Boolean =
    this is FirebaseFunctionsException && code == FirebaseFunctionsException.Code.INVALID_ARGUMENT &&
        details.liveFields()?.text("reason") == "live-room-name-rejected"

internal class LiveRoomSession(val id: String) {
    @Inject constructor(@ApplicationContext context: Context) : this(synchronized(LiveRoomSession::class.java) {
        val preferences = context.getSharedPreferences("corus_live_room_session", Context.MODE_PRIVATE)
        preferences.getString("id", null) ?: UUID.randomUUID().toString().also {
            preferences.edit().putString("id", it).apply()
        }
    })
}

internal class LiveRepository @Inject constructor(
    private val database: FirebaseFirestore,
    private val functions: FirebaseFunctions,
    private val music: MusicSearchRepository,
    private val cloud: CloudFunctionsDataSource,
    private val storage: FirebaseStorageDataSource,
    private val users: UserRepository,
    private val posts: fm.corus.android.data.repository.PostRepository,
    private val explore: fm.corus.android.data.repository.ExploreRepository,
    private val bandcamp: BandcampPlaybackService,
    private val remoteConfig: RemoteConfigService,
    private val appleMusicPlaylists: LiveAppleMusicPlaylists,
    private val auth: FirebaseAuth,
    private val songSaveChanges: SongSaveChanges,
    session: LiveRoomSession,
) {
    val pastRoomsFreeAccessEnabled get() = remoteConfig.livePastRoomsFreeAccessEnabled
    val configRevision get() = remoteConfig.revision
    val listenerStatusEnabled get() = remoteConfig.liveListenerStatusEnabled
    val instagramShareEnabled get() = remoteConfig.instagramShareEnabled
    val trackProgressEnabled get() = remoteConfig.liveTrackProgressEnabled
    fun hostIsBlocked(uid: String) = users.isUserHidden(uid)
    val blockedAuthors get() = users.blockedIds
    val blockedAuthorsReady get() = users.blockedIdsLoaded

    val roomSessionId = session.id
    private val hostControlVersions = ConcurrentHashMap<String, Long>()

    private val rooms get() = database.collection("corusLiveRooms")

    private val talkStartup = LiveTalkStartup()

    suspend fun call(action: String, roomId: String? = null, fields: LiveFields = emptyMap()): LiveFields {
        val uid = auth.currentUser?.uid
        if (action == "voiceMode" && fields["mode"] == "talk" && roomId != null && uid != null) {
            return talkStartup.start(roomId, uid) { sendCall(action, roomId, fields + ("voiceAccessProtocol" to 1)) }
        }
        return sendCall(action, roomId, fields)
    }

    suspend fun discoveryRoster(roomId: String, cursor: String?): LiveFields =
        sendCall("discoveryRoster", roomId, cursor?.let { mapOf("cursor" to it) }.orEmpty(), liveRosterRequestTimeoutMs)

    private suspend fun sendCall(action: String, roomId: String?, fields: LiveFields, timeoutMs: Long? = null): LiveFields {
        val payload = fields + mapOf("action" to action, "clientPlatform" to "android") +
            if (roomId == null) emptyMap() else mapOf("roomId" to roomId, "roomSessionId" to roomSessionId,
                "hostControlVersion" to (hostControlVersions[roomId] ?: 0L))
        val callable = functions.getHttpsCallable("corusLive")
        if (timeoutMs != null) callable.setTimeout(timeoutMs, TimeUnit.MILLISECONDS)
        return callable.call(payload).await().getData().liveFields().orEmpty()
    }

    suspend fun access(): LiveAccess? {
        val fields = call("availability", fields = mapOf(
            "clientProtocol" to 1,
            "freePrivateHostingProtocol" to 1, "savesProtocol" to 1, "djTalkRequestProtocol" to 1, "hostMonetizationProtocol" to 1,
            "appleMusicHostProtocol" to 1, "appleMusicHostEarlyAdvanceProtocol" to 1, "chatPhotoProtocol" to 1,
        ))
        val available = fields["available"] as? Boolean ?: error("Missing Live availability.")
        if (!available) return null
        return LiveAccess(
            fields.flag("collaborationAvailable"),
            fields.flag("confirmedSkipAvailable"),
            fields.flag("hostMonetizationAvailable"),
            fields.flag("djTalkRequestsAvailable"),
            fields.flag("discoveryListenerCountsAvailable"),
            fields.flag("savesAvailable"),
            fields.flag("sourceTracksAvailable"),
            fields.flag("appleMusicHostAutoplayAvailable"),
            fields.flag("appleMusicHostEarlyAdvanceAvailable"),
            fields.flag("privateRoomsAvailable"),
            fields["privateRoomsAvailable"] is Boolean,
            fields.flag("freePrivateHostingAvailable"),
            chatPhotos = fields.flag("chatPhotosAvailable"),
        )
    }

    suspend fun invite(uid: String, roomId: String): LiveFields? =
        database.collection("corusLiveDJInboxes").document(uid).collection("invites")
            .document(roomId).get(Source.SERVER).await().data?.plus("roomId" to roomId)

    suspend fun room(id: String): LiveRoom? = rooms.document(id).get(Source.SERVER).await().toRoom().also {
        if (fm.corus.android.BuildConfig.DEBUG) android.util.Log.d("LiveQueueTrace", "server read v=${it?.queueVersion} n=${it?.queue?.size}")
    }

    fun discovery(privacyMetadataSupported: Boolean): Flow<List<LiveRoom>> {
        val playing = rooms.whereIn("status", listOf("playing", "waiting"))
        val query = if (privacyMetadataSupported) playing.whereEqualTo("isPrivate", false) else playing
        return query.limit(25).snapshots { documents ->
            documents.mapNotNull(DocumentSnapshot::toLiveRoom).filterNot { it.isPrivate }
        }
    }

    fun observeRoom(id: String): Flow<LiveRoom?> = callbackFlow {
        val registration = rooms.document(id).addSnapshotListener { snapshot, error ->
            if (error != null) close(error) else trySend(snapshot?.toRoom())
        }
        awaitClose { registration.remove() }
    }

    suspend fun hostedRoom(uid: String): LiveRoom? {
        val id = call("activeHostedRoom").text("roomId").takeIf(String::isNotBlank) ?: return null
        val room = room(id)?.takeIf { it.host.uid == uid && it.status in setOf("playing", "waiting") }
            ?: return null
        try {
            call("inspect", id)
        } catch (error: FirebaseFunctionsException) {
            if (error.code == FirebaseFunctionsException.Code.FAILED_PRECONDITION ||
                error.code == FirebaseFunctionsException.Code.NOT_FOUND
            ) return null
            throw error
        }
        return room
    }

    suspend fun recoverableGuestDJRoom(id: String, uid: String): LiveRoom? {
        val room = room(id)?.takeIf {
            it.host.uid != uid && it.status in setOf("playing", "waiting") && it.djs.any { dj -> dj.text("uid") == uid }
        } ?: return null
        val membership = rooms.document(id).collection("members").document(uid).get(Source.SERVER).await().data.orEmpty()
        if (membership.flag("left") || membership.flag("removed")) return null
        val inspection = try {
            call("inspect", id)
        } catch (error: FirebaseFunctionsException) {
            when (error.code) {
                FirebaseFunctionsException.Code.FAILED_PRECONDITION,
                FirebaseFunctionsException.Code.NOT_FOUND,
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> return null
                else -> throw error
            }
        }
        val serverNow = inspection.number("serverNow")
        check(serverNow > 0) { "Missing Live server time." }
        return room.takeIf { it.active(serverNow) && membership.number("expiresAt") > serverNow }
    }

    fun messages(id: String): Flow<LiveChatSnapshot> = flow {
        // Stay on the inexpensive initial query until an arrival would
        // displace the oldest row. Keep that row as the growth boundary.
        var previous: LiveChatSnapshot? = null
        chatPage(id, null, ChatPageDirection.LIVE).takeWhile { page ->
            val last = previous
            val displaced = !page.fromCache && last?.olderCursor != null &&
                page.newest?.id != last.newest?.id && page.oldest?.id != last.oldest?.id
            if (!displaced && !page.fromCache) previous = page
            !displaced
        }.collect { emit(it) }
        previous?.olderCursor?.let { emitAll(chatPage(id, it, ChatPageDirection.LIVE, 100)) }
    }

    fun chatPage(
        id: String, boundary: DocumentSnapshot?, direction: ChatPageDirection, size: Int = 50,
    ): Flow<LiveChatSnapshot> = callbackFlow {
        val base = rooms.document(id).collection("messages").orderBy("createdAt", Query.Direction.DESCENDING)
        val query = when (direction) {
            ChatPageDirection.LIVE -> (boundary?.let { base.endAt(it) } ?: base).limit(size.toLong())
            ChatPageDirection.PINNED -> base.startAt(requireNotNull(boundary)).limit(size.toLong())
            ChatPageDirection.OLDER -> base.startAfter(requireNotNull(boundary)).limit(size.toLong())
            ChatPageDirection.NEWER -> base.endBefore(requireNotNull(boundary)).limitToLast(size.toLong())
        }
        val registration = query
            // Empty cache results cannot confirm an empty room. Include metadata
            // so an identical, server-confirmed result still reaches the UI.
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot != null) trySend(LiveChatSnapshot(
                    snapshot.documents.asReversed().mapNotNull { doc -> doc.data?.let { LiveMessage(doc.id, it) } },
                    snapshot.metadata.isFromCache,
                    snapshot.documents.lastOrNull()?.takeIf {
                        snapshot.size() == size || (direction == ChatPageDirection.LIVE && boundary != null)
                    },
                    snapshot.documents.firstOrNull(), snapshot.documents.lastOrNull(),
                ))
            }
        awaitClose { registration.remove() }
    }

    fun pinnedMessages(roomId: String, ids: List<String>): Flow<List<LiveMessage>> =
        rooms.document(roomId).collection("messages")
            .whereIn(com.google.firebase.firestore.FieldPath.documentId(), ids)
            .snapshots { documents ->
                val byId = documents.associateBy { it.id }
                ids.mapNotNull { id -> byId[id]?.data?.takeIf { it["kind"] == null }?.let { LiveMessage(id, it) } }
            }

    fun staffMessages(id: String): Flow<List<LiveMessage>> = rooms.document(id).collection("staffMessages")
        .orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
        .snapshots { documents -> documents.asReversed().mapNotNull { doc -> doc.data?.let { LiveMessage(doc.id, it) } } }

    suspend fun sentMessage(roomId: String, messageId: String): LiveMessage? {
        val snapshot = rooms.document(roomId).collection("messages").document(messageId).get(Source.SERVER).await()
        return snapshot.data?.let { LiveMessage(snapshot.id, it) }
    }

    suspend fun chatAuthors(ids: List<String>): Map<String, LivePerson> =
        users.fetchUsersByIdsBatched(ids).associate { it.id to it.toLivePerson() }

    suspend fun chatMentionUserId(username: String): String? =
        users.fetchUserByUsername(username)?.id

    val followingIds get() = users.followingIds

    suspend fun listenerFollowerIds(uid: String, ids: List<String>): Set<String> = coroutineScope {
        val reconciliation = async { users.reconcileFollowingStatus(uid, ids) }
        val followers = users.checkFollowerStatusBatch(uid, ids)
        reconciliation.await()
        followers
    }

    suspend fun toggleListenerFollow(uid: String, targetId: String) {
        if (users.isFollowing(targetId)) users.unfollowUser(uid, targetId)
        else users.followUser(uid, targetId)
    }

    suspend fun chatReactionPeople(ids: List<String>): Map<String, LivePerson> =
        chatAuthors(ids.filterNot { users.isUserHidden(it) || users.isUserBannedLocally(it) })

    fun cachedChatReactionPeople(ids: List<String>): Map<String, LivePerson> =
        ids.distinct().filterNot { users.isUserHidden(it) || users.isUserBannedLocally(it) }
            .mapNotNull { users.cachedUserProfile(it)?.toLivePerson() }
            .associateBy { it.uid }

    fun invites(uid: String): Flow<List<LiveFields>> =
        database.collection("corusLiveDJInboxes").document(uid).collection("invites")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(20)
            .snapshots { documents -> documents.mapNotNull { doc -> doc.data?.plus("roomId" to doc.id) } }

    fun roomRecords(roomId: String, collection: String): Flow<List<LiveFields>> =
        rooms.document(roomId).collection(collection)
            .snapshots { documents -> documents.mapNotNull { doc -> doc.data?.plus("uid" to doc.id) } }

    fun membership(roomId: String, uid: String): Flow<LiveFields> = ownRequest(roomId, "members", uid)

    fun ownRequest(roomId: String, collection: String, uid: String): Flow<LiveFields> = callbackFlow {
        val registration = rooms.document(roomId).collection(collection).document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) close(error) else trySend(snapshot?.data.orEmpty())
            }
        awaitClose { registration.remove() }
    }

    val songSavesChanged get() = songSaveChanges.events

    fun observeRecordingSaveChanges(uid: String): Flow<Unit> = database.recordingSaveChanges(uid)

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeSongSave(uid: String, track: LiveTrack): Flow<Boolean> {
        val saveId = LiveViewModel.saveId(track)
        return observeRecordingSaveChanges(uid).transformLatest {
            flow { emit(saveId in lookupSavedTracks(uid, listOf(track))) }
                .retryWhen { error, attempt ->
                    val retryable = when ((error as? FirebaseFunctionsException)?.code) {
                        FirebaseFunctionsException.Code.UNAUTHENTICATED,
                        FirebaseFunctionsException.Code.UNAVAILABLE,
                        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> true
                        else -> false
                    }
                    if (!retryable || attempt >= 3 || auth.currentUser?.uid != uid) return@retryWhen false
                    delay(250L * (attempt + 1))
                    true
                }
                .catch { error ->
                    if (error !is Exception || error is CancellationException ||
                        (error is FirebaseFunctionsException && error.code == FirebaseFunctionsException.Code.NOT_FOUND)
                    ) throw error
                    // Keep observing and leave the bookmark unchanged until the next successful lookup.
                }
                .collect { emit(it) }
        }.catch { error ->
            if ((error is FirebaseFunctionsException && error.code == FirebaseFunctionsException.Code.NOT_FOUND) ||
                (error is com.google.firebase.firestore.FirebaseFirestoreException &&
                    error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED)
            ) {
                emitAll(observeLegacySongSave(uid, track))
            } else throw error
        }
    }

    private fun observeLegacySongSave(uid: String, track: LiveTrack): Flow<Boolean> {
        val saves = database.collection("users_v2/$uid/liveTrackSaves")
        val exact = callbackFlow<Boolean> {
            val listener = saves.document(LiveViewModel.saveId(track))
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) close(error)
                    else if (snapshot != null && (snapshot.exists() || !snapshot.metadata.isFromCache)) trySend(snapshot.exists())
                }
            awaitClose { listener.remove() }
        }
        val isrcs = songBookmarkIsrcs(track.song.isrc)
        if (isrcs.isEmpty()) return exact
        val recording = callbackFlow<Boolean> {
            val listener = saves.whereIn("track.isrc", isrcs).limit(1)
                .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                    if (error != null) close(error)
                    else if (snapshot != null && (!snapshot.isEmpty || !snapshot.metadata.isFromCache)) trySend(!snapshot.isEmpty)
                }
            awaitClose { listener.remove() }
        }
        return exact.combine(recording) { exactSaved, recordingSaved -> exactSaved || recordingSaved }
    }

    suspend fun savedTracks(uid: String, tracks: List<LiveTrack>): Set<String> = try {
        lookupSavedTracks(uid, tracks)
    } catch (error: FirebaseFunctionsException) {
        if (error.code != FirebaseFunctionsException.Code.NOT_FOUND) throw error
        coroutineScope {
            tracks.map { track ->
                async { LiveViewModel.saveId(track).takeIf { observeLegacySongSave(uid, track).first() } }
            }.mapNotNull { it.await() }.toSet()
        }
    }

    private suspend fun lookupSavedTracks(uid: String, tracks: List<LiveTrack>): Set<String> {
        if (auth.currentUser?.uid != uid) throw CancellationException()
        val saved = mutableSetOf<String>()
        tracks.chunked(50).forEach { chunk ->
            val response = functions.getHttpsCallable("getRecordingSaveState")
                .call(mapOf("tracks" to chunk.map { it.recordingIdentity() }))
                .await().getData().liveFields().orEmpty()
            val states = response["savedTracks"] as? List<*> ?: error("Invalid Saves response")
            check(states.size == chunk.size) { "Invalid Saves response" }
            chunk.zip(states).forEach { (track, isSaved) ->
                if (isSaved == true) saved.add(LiveViewModel.saveId(track))
            }
        }
        if (auth.currentUser?.uid != uid) throw CancellationException()
        return saved
    }

    suspend fun removeSongSave(uid: String, track: LiveTrack, saveId: String = LiveViewModel.saveId(track)) {
        if (auth.currentUser?.uid != uid) throw CancellationException()
        val response = call("unsaveSong", fields = mapOf(
            "saveId" to saveId, "recordingTrack" to track.recordingIdentity(), "recordingSavesProtocol" to 1,
            "songBookmarkProtocol" to 1, "recordingIsrc" to (track.song.isrc ?: ""),
        ))
        val removedIds = (response["removedSaveIds"] as? List<*>).orEmpty().filterIsInstance<String>()
        songSaveChanges.publish(uid, setOf(saveId, LiveViewModel.saveId(track)) + removedIds)
    }

    suspend fun updateSongSave(
        uid: String, track: LiveTrack, setlist: SongSetlistContext?, saved: Boolean, saveOrigin: SongSaveOrigin? = null, discoveryPostId: String? = null,
    ) {
        val revision = if (saved && setlist != null) {
            setlist.playRevision ?: call("setlist", setlist.roomId).rows("tracks")
                .mapNotNull(LiveTrack::parse).lastOrNull {
                    it.id == track.id && it.song.source == track.song.source &&
                        it.playedBy?.uid == setlist.djId && it.playRevision > 0
                }?.playRevision ?: error("Setlist play is unavailable")
        } else null
        if (auth.currentUser?.uid != uid) throw CancellationException()
        when {
            !saved -> {
                removeSongSave(uid, track)
                return
            }
            setlist != null -> call("saveSetlistTrack", setlist.roomId, mapOf(
                "trackId" to track.id, "trackSource" to track.song.source.raw, "playRevision" to revision,
                "recordingSavesProtocol" to 1, "songBookmarkProtocol" to 1,
            ))
            else -> call("saveSong", fields = buildMap {
                put("track", track.fields())
                put("songBookmarkProtocol", 1)
                put("recordingSavesProtocol", 1)
                saveOrigin?.let { put("saveOrigin", it.wireValue) }
                discoveryPostId?.let { put("discoveryPostId", it) }
            })
        }
        songSaveChanges.publish(uid)
    }

    suspend fun exportSetlist(id: String): String {
        val result = functions.getHttpsCallable("exportLiveSetlist").call(mapOf("roomId" to id, "clientPlatform" to "android"))
            .await().getData().liveFields().orEmpty()
        return result.text("playlistWebURL").ifBlank { error("Couldn’t export playlist.") }
    }

    suspend fun search(query: String, offset: Int, sourceTracks: Boolean): LiveSearchPage {
        val page = music.search(
            query, offset = offset, limit = 20,
            includeSoundCloud = sourceTracks && remoteConfig.soundcloudEnabled,
        )
        return LiveSearchPage(
            page.tracks.toLiveTracks(sourceTracks),
            (offset + page.tracks.size).takeIf { page.hasMore && page.tracks.isNotEmpty() },
        )
    }

    private fun List<CymbalTrack>.toLiveTracks(sourceTracks: Boolean): List<LiveTrack> = filter { song ->
        when (song.source) {
            TrackSource.SPOTIFY, TrackSource.APPLEMUSIC -> song.durationMs >= 1_000
            TrackSource.SOUNDCLOUD -> sourceTracks && song.soundcloudId != null && song.durationMs >= 1_000
            TrackSource.BANDCAMP -> sourceTracks && song.bandcampId != null
            else -> false
        }
    }.distinctBy { it.id }.map { LiveTrack(it) }

    suspend fun sourceAudioUrl(track: LiveTrack): String? {
        val song = track.song
        return when (song.source) {
            TrackSource.SOUNDCLOUD -> {
                val id = song.soundcloudId ?: return null
                val stream = cloud.soundcloudResolveStream(id)
                (stream["streamUrl"] as? String)?.takeIf { it.isNotBlank() && stream["isPreview"] != true }
            }
            TrackSource.BANDCAMP -> bandcamp.resolve(song.bandcampUrl, song.bandcampId, song.name, song.artistName) { page ->
                cloud.resolveBandcampPreview(page, song.bandcampId, song.name, song.artistName)
            }?.first
            else -> null
        }
    }

    suspend fun lastSong(uid: String): LiveTrack? =
        posts.getProfilePosts(uid, uid, limit = 1, mediaType = "track")
            .firstOrNull()?.track?.takeIf { it.durationMs > 0 && it.spotifyURI.isNotBlank() }
            ?.let { LiveTrack(it) }

    suspend fun mixedSaves(cursor: LiveFields? = null, limit: Int = 24): LiveSavesPage {
        val fields = buildMap<String, Any> {
            put("limit", limit)
            put("songSavesProtocol", 1)
            put("recordingSavesProtocol", 1)
            cursor?.let { put("cursor", it) }
        }
        val result = functions.getHttpsCallable("getMixedSaves").call(fields)
            .await().getData().liveFields().orEmpty()
        val items = result.rows("items").mapNotNull { row ->
            when (row.text("kind")) {
                "liveTrack", "song" -> row["track"].liveFields()?.let(LiveTrack::parse)?.let { track ->
                    LiveSaveItem.Track(row.text("id"), track, row["playedBy"].liveFields()?.let(LivePerson::parse),
                        row.text("roomId"), row.text("setTitle"), row.number("playRevision").takeIf { it > 0 },
                        saveOrigin = SongSaveOrigin.fromWire(row.text("saveOrigin"))
                            ?: SongSaveOrigin.SEARCH.takeIf { row.flag("savedFromSearch") },
                        discoveryPostId = row.text("discoveryPostId").takeIf(String::isNotBlank),
                        discoveryPostUsername = row.text("discoveryPostUsername").takeIf(String::isNotBlank),
                    )
                }
                "post" -> row["post"].liveFields()?.let(CymbalPost::fromCloudData)?.let { LiveSaveItem.Post(it) }
                else -> null
            }
        }
        return LiveSavesPage(items, result["cursor"].liveFields())
    }

    suspend fun suggestions(uid: String, sourceTracks: Boolean): LiveSuggestions = coroutineScope {
        val recent = async {
            posts.getProfilePosts(uid, uid, limit = 24, mediaType = "track").map { it.track }.toLiveTracks(sourceTracks)
        }
        val saved = async {
            try {
                mixedSaves().items.mapNotNull { item ->
                    when (item) {
                        is LiveSaveItem.Track -> item.track.song
                        is LiveSaveItem.Post -> item.post.takeIf { it.isTrack }?.track
                    }
                }.toLiveTracks(sourceTracks)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                cloud.getSavedPosts(uid, limit = 24).filter { it.isTrack }.map { it.track }.toLiveTracks(sourceTracks)
            }
        }
        val latest = recent.await()
        val savedSongs = saved.await()
        val trending = if (latest.isEmpty() && savedSongs.isEmpty()) {
            explore.fetchTrendingSongs(limit = 12).map { it.track }.toLiveTracks(sourceTracks)
        } else emptyList()
        LiveSuggestions(latest, savedSongs, trending)
    }

    suspend fun playlist(link: LivePlaylistLink): Pair<String, List<LiveTrack>> = when (link) {
        is LivePlaylistLink.Spotify -> spotifyPlaylist(link.id, link.isAlbum)
        is LivePlaylistLink.AppleMusic -> appleMusicPlaylists.load(link)
    }

    private suspend fun spotifyPlaylist(id: String, isAlbum: Boolean): Pair<String, List<LiveTrack>> {
        val data = functions.getHttpsCallable("corusLiveSpotifyPlaylist").call(mapOf(
            (if (isAlbum) "albumId" else "playlistId") to id, "market" to Locale.getDefault().country.ifBlank { "US" },
        )).await().getData().liveFields().orEmpty()
        val tracks = data.rows("tracks").mapNotNull { row ->
            val duration = row.number("duration_ms").toInt()
            if (duration < 1_000 || row.text("id").isBlank() || row.text("name").isBlank()) return@mapNotNull null
            val album = row["album"].liveFields().orEmpty()
            val artists = row.rows("artists")
            LiveTrack(CymbalTrack(
                id = row.text("id"), name = row.text("name"),
                artistName = artists.joinToString(", ") { it.text("name") },
                artistIds = artists.mapNotNull { it.text("id").takeIf(String::isNotBlank) },
                albumName = album.text("name"), albumArtURL = album.rows("images").firstOrNull()?.text("url"),
                durationMs = duration, spotifyURI = row.text("uri"),
                isrc = row["external_ids"].liveFields()?.text("isrc"),
                previewUrl = row["preview_url"] as? String,
            ))
        }
        return data.text("name").ifBlank { "Spotify playlist" } to tracks
    }

    suspend fun queueTrackUnavailableOnSpotify(track: LiveTrack): Boolean {
        if (track.song.source != TrackSource.APPLEMUSIC || track.spotifyUri != null) return false
        return try {
            kotlinx.coroutines.withTimeoutOrNull(12_000) { spotifyUri(track) == null } ?: false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Failed/uncertain lookups must not be described as catalog misses.
            false
        }
    }

    suspend fun spotifyUri(track: LiveTrack): String? = track.spotifyUri ?: track.song.let { song ->
        val result = cloud.spotifyTrackLookup(
            song.name, song.artistName, song.isrc, song.appleMusicId,
            albumName = song.albumName, durationMs = track.duration,
            confirmAvailability = true,
        )
        if (!result.found) return@let null
        result.spotifyUri?.takeIf { it.matches(Regex("spotify:track:[A-Za-z0-9]{22}")) }
            ?: result.webUrl?.substringAfter("/track/", "")?.substringBefore('?')
                ?.takeIf { it.matches(Regex("[A-Za-z0-9]{22}")) }?.let { "spotify:track:$it" }
            ?: error("Invalid Spotify track link")
    }

    suspend fun recentPeople(uid: String, roomId: String?): List<LivePerson> = coroutineScope {
        val contacts = async {
            recentShareRecipients(cloud.listThreadsPage(uid, limit = 20).threads)
                .mapNotNull { it.user?.toLivePerson() }
        }
        val listeners = async {
            if (roomId == null) return@async emptyList()
            try {
                val roster = call("listeners", roomId).rows("listeners").map(LivePerson::parse)
                val profiles = users.fetchUsersByIdsBatched(roster.map { it.uid }).associateBy { it.id }
                roster.map { profiles[it.uid]?.toLivePerson() ?: it }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emptyList()
            }
        }
        (listeners.await() + contacts.await()).filter { it.uid.isNotBlank() && it.uid != uid }.distinctBy { it.uid }
    }

    suspend fun searchPeople(query: String, uid: String): List<LivePerson> =
        users.searchUsers(query, includeFollowed = true)
            .filter { it.id != uid }.distinctBy { it.id }.map { it.toLivePerson() }

    private fun CymbalUser.toLivePerson() = LivePerson(id, username, avatarThumbURL ?: avatarURL, this)

    suspend fun uploadWelcome(uid: String, id: String, recording: LiveRecording): Map<String, Any> = mapOf(
        "url" to storage.uploadVoiceNote(uid, id, recording.bytes),
        "duration" to recording.seconds,
    )

    suspend fun voiceToken(id: String, session: String): LiveFields {
        val uid = auth.currentUser?.uid
        val cached = uid?.let { talkStartup.takeAccess(id, session, it) }
        if (auth.currentUser?.uid != uid) throw CancellationException("Live account changed")
        if (cached != null) return cached
        val payload = mapOf("roomId" to id, "voiceSession" to session,
            "readinessProtocol" to 1, "roomSessionId" to roomSessionId)
        val result = try {
            functions.getHttpsCallable("corusLive").call(payload + ("action" to "voiceAccess")).await()
        } catch (error: FirebaseFunctionsException) {
            // The old command router checks host privileges before rejecting unknown actions.
            val oldRouter = when (error.code) {
                FirebaseFunctionsException.Code.INVALID_ARGUMENT -> error.message == "Unknown action."
                FirebaseFunctionsException.Code.PERMISSION_DENIED -> error.message == "Host access required." ||
                    error.message == "This room is controlled by another device."
                else -> false
            }
            if (!oldRouter) throw error
            if (auth.currentUser?.uid != uid) throw CancellationException("Live account changed")
            functions.getHttpsCallable("corusLiveVoice").call(payload).await()
        }
        if (auth.currentUser?.uid != uid) throw CancellationException("Live account changed")
        return result.getData().liveFields().orEmpty()
    }

    suspend fun gifs(query: String) =
        cloud.searchKlipyGifs(query).results.filter { it.fullURL.isNotBlank() }

    private fun DocumentSnapshot.toRoom(): LiveRoom? = toLiveRoom()?.also { room ->
        if (room.hostControlVersion > 0) {
            hostControlVersions.merge(room.id, room.hostControlVersion, ::maxOf)
        }
    }

    private fun <T> Query.snapshots(transform: (List<DocumentSnapshot>) -> T): Flow<T> = callbackFlow {
        val registration = addSnapshotListener { snapshot, error ->
            if (error != null) close(error) else trySend(transform(snapshot?.documents.orEmpty()))
        }
        awaitClose { registration.remove() }
    }

    companion object {
        fun locale(): String = Locale.getDefault().toLanguageTag()
    }
}

private fun DocumentSnapshot.toLiveRoom(): LiveRoom? = data?.let { LiveRoom(id, it) }

private fun LiveTrack.recordingIdentity(): LiveFields =
    mapOf("id" to id, "source" to song.source.raw, "isrc" to song.isrc)
