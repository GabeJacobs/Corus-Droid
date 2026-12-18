package fm.corus.android.ui.screens.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import fm.corus.android.R
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.ShareRecipient
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.MediaType
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.data.remote.TMDBApiService
import fm.corus.android.data.remote.TMDBMovieDetails
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.ui.screens.messaging.queuePostShare
import fm.corus.android.data.repository.MessageRepository
import fm.corus.android.data.repository.PostRepository
import fm.corus.android.data.repository.UserRepository
import fm.corus.android.domain.CommentDeletedEvent
import fm.corus.android.domain.CommentEditedEvent
import fm.corus.android.domain.NowPlayingManager
import fm.corus.android.domain.QueuedTrack
import fm.corus.android.ui.screens.live.LiveSaveItem
import fm.corus.android.ui.screens.live.withLiveDisplayArtwork
import fm.corus.android.domain.PlaybackOrigin
import fm.corus.android.domain.PostDeletionEvent
import fm.corus.android.domain.PostEngagementManager
import fm.corus.android.domain.FullSongPlayCoordinator
import fm.corus.android.domain.toQueuedTrack
import fm.corus.android.ui.screens.feed.applyCommentDeleteToPosts
import fm.corus.android.ui.screens.feed.applyCommentEditToPosts
import fm.corus.android.ui.screens.feed.loadRecentShareRecipients
import fm.corus.android.ui.screens.messaging.queueSongShare
import fm.corus.android.service.AnalyticsService
import fm.corus.android.service.RemoteConfigService
import fm.corus.android.ui.components.PostMenuActions
import fm.corus.android.ui.components.ToastManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ProfileFeedSource(val mediaType: MediaType? = null) {
    SONGS(MediaType.TRACK),
    FILMS(MediaType.MOVIE),
    LIKES,
    SAVES,
    HASHTAG,
    COLLECTION,
}

/**
 * In-memory cache for passing initial posts from profile grids to the
 * ProfileFeedScreen. Set just before navigating; consumed on init.
 */
object ProfileFeedCache {
    var posts: List<CymbalPost> = emptyList()
    var hasMore: Boolean = false
    var profileUser: CymbalUser? = null
    internal var collection: CollectionFeedSession? = null
}

@HiltViewModel
class ProfileFeedViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val cloudFunctions: CloudFunctionsDataSource,
    private val postRepository: PostRepository,
    private val userRepository: UserRepository,
    private val messageRepository: MessageRepository,
    private val engagementManager: PostEngagementManager,
    private val postDeletionEvent: PostDeletionEvent,
    private val commentEditedEvent: CommentEditedEvent,
    private val commentDeletedEvent: CommentDeletedEvent,
    private val tmdbApiService: TMDBApiService,
    val nowPlayingManager: NowPlayingManager,
    val feedScrollRouter: fm.corus.android.domain.FeedScrollRouter,
    override val remoteConfig: RemoteConfigService,
    override val analyticsService: AnalyticsService,
    private val preferencesDataStore: fm.corus.android.data.local.PreferencesDataStore,
    private val playbackModePromptManager: fm.corus.android.domain.PlaybackModePromptManager,
    val musicServicePreference: fm.corus.android.domain.MusicServicePreference,
) : ViewModel(), PostMenuActions {

    /**
     * Resolve the link-out URL for a Spotify-source track given the viewer's
     * preferred service (Apple Music / TIDAL / Deezer). See FeedViewModel.
     */
    override suspend fun resolveServiceLinkUrl(track: fm.corus.android.data.model.CymbalTrack): String? =
        fm.corus.android.domain.MusicServiceLinkOut.resolveLinkOutUrl(
            track, musicServicePreference.current.value, cloudFunctions,
        )

    override suspend fun resolveSpotifyFromAppleTrack(track: fm.corus.android.data.model.CymbalTrack): String? =
        fm.corus.android.domain.MusicServiceLinkOut.resolveSpotifyUrlForAppleTrack(track, cloudFunctions)

    override suspend fun resolveAlbumIdForTrack(track: fm.corus.android.data.model.CymbalTrack): String? =
        resolveTrackDestinationsForTrack(track).albumId?.takeIf { it.isNotBlank() }

    override suspend fun resolveTrackDestinationsForTrack(track: fm.corus.android.data.model.CymbalTrack): fm.corus.android.data.remote.CloudFunctionsDataSource.TrackDestinations =
        cloudFunctions.resolveTrackDestinations(
            track.id, track.isrc, track.name, track.artistName, track.appleMusicId,
            track.bandcampUrl, track.bandcampArtistUrl,
        )

    override suspend fun resolveArtistIdForTrack(track: fm.corus.android.data.model.CymbalTrack): String? =
        resolveTrackDestinationsForTrack(track).artistIds.firstOrNull { it.isNotBlank() }

    /**
     * Mirrors iOS @AppStorage("feedFollowsNowPlaying"). Same key as
     * FeedViewModel; ProfileFeedScreen reuses this to gate auto-scroll.
     */
    val feedFollowsNowPlaying: StateFlow<Boolean> = preferencesDataStore.feedFollowsNowPlaying
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val playFullSongs: StateFlow<Boolean> = preferencesDataStore.playFullSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    override suspend fun fetchBackCover(postId: String): String? {
        return postRepository.fetchBackCover(postId)
    }

    private val _posts = MutableStateFlow<List<CymbalPost>>(emptyList())
    val posts: StateFlow<List<CymbalPost>> = _posts.asStateFlow()

    private val _hasMore = MutableStateFlow(false)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    override val engagementStates = engagementManager.states
    val currentUserProfile = authRepository.userProfile

    val currentUserId: String? get() = authRepository.currentUserId

    private var source: ProfileFeedSource = ProfileFeedSource.SONGS
    private var userId: String = ""
    private var hashtag: String = ""
    private var initialized = false
    private var profileUser: CymbalUser? = null
    internal var collection: CollectionFeedSession? = null
        private set
    private var collectionPlayGeneration = 0
    private var usesMixedSaves = false

    /** Public read of the current hashtag, used by the screen to show `#tag` in the title bar. */
    val currentHashtag: String get() = hashtag

    private val PAGE_SIZE = 15

    // ── Share search state ──
    private val _shareSearchResults = MutableStateFlow<List<ShareRecipient>>(emptyList())
    override val shareSearchResults: StateFlow<List<ShareRecipient>> = _shareSearchResults.asStateFlow()

    private val _recentShareContacts = MutableStateFlow<List<ShareRecipient>>(emptyList())
    override val recentShareContacts: StateFlow<List<ShareRecipient>> = _recentShareContacts.asStateFlow()

    private val _isShareSearching = MutableStateFlow(false)
    override val isShareSearching: StateFlow<Boolean> = _isShareSearching.asStateFlow()

    private val _isLoadingShareContacts = MutableStateFlow(true)
    override val isLoadingShareContacts: StateFlow<Boolean> = _isLoadingShareContacts.asStateFlow()

    private var shareSearchJob: Job? = null


    init {
        // Keep NowPlayingManager's queue in sync with the paginated profile feed
        // so the mini-player next button stays enabled past the first page.
        viewModelScope.launch {
            combine(_posts, _hasMore) { posts, hasMore -> posts to hasMore }.collect { (posts, hasMore) ->
                if (usesMixedSaves) return@collect
                val tracks = posts
                    .filter { it.mediaType == MediaType.TRACK }
                    .map { it.toQueuedTrack() }
                if (tracks.isEmpty()) return@collect
                val ctx = nowPlayingManager.activeContext
                if (ctx !is PlaybackOrigin.Profile || ctx.userId != userId) return@collect
                nowPlayingManager.updateFeedQueue(
                    newQueue = tracks,
                    hasMore = hasMore,
                    loadMore = { loadMoreSuspending() },
                )
            }
        }
        viewModelScope.launch {
            postDeletionEvent.events.collect { deletedId ->
                collection?.remove(deletedId)
                _posts.value = _posts.value.filter { it.id != deletedId }
            }
        }
        viewModelScope.launch {
            commentEditedEvent.events.collect { payload ->
                collection?.updatePosts { applyCommentEditToPosts(it, payload) }
                _posts.value = applyCommentEditToPosts(_posts.value, payload)
            }
        }
        viewModelScope.launch {
            commentDeletedEvent.events.collect { payload ->
                collection?.updatePosts { applyCommentDeleteToPosts(it, payload) }
                _posts.value = applyCommentDeleteToPosts(_posts.value, payload)
            }
        }
    }

    /**
     * Seeds the feed from [ProfileFeedCache]. Returns true if posts were
     * available, false if the cache was empty (e.g. after process death
     * restored this screen without a populated cache).
     */
    fun initFeed(userId: String, segment: Int, hashtag: String = ""): Boolean {
        if (!initialized && segment in 5..6) {
            val session = ProfileFeedCache.collection?.takeIf {
                it.profileId == userId && it.segment == segment && it.isAllowed()
            } ?: return false
            ProfileFeedCache.collection = null
            initialized = true
            this.userId = userId
            source = ProfileFeedSource.COLLECTION
            collection = session
            profileUser = ProfileFeedCache.profileUser?.takeIf { it.id == userId }
            ProfileFeedCache.profileUser = null
            viewModelScope.launch {
                val seeded = mutableSetOf<String>()
                session.items.collect { items ->
                    _posts.value = items.mapNotNull { it.post }.map(::enrichPost)
                    val newPosts = _posts.value.filter { seeded.add(it.id) }
                    newPosts.forEach { post -> engagementManager.initState(
                        post.id, post.likeCount, post.commentCount, post.repostCount,
                        isLiked = post.isLiked, isSaved = false, saveCount = post.saveCount,
                    ) }
                    if (newPosts.isNotEmpty()) viewModelScope.launch {
                        authRepository.currentUserId?.let { viewer ->
                            engagementManager.checkLikeStatuses(newPosts.map { it.id }, viewer)
                            engagementManager.checkSaveStatuses(newPosts.map { it.id }, viewer)
                        }
                    }
                }
            }
            viewModelScope.launch { session.hasMore.collect { _hasMore.value = it } }
            viewModelScope.launch { session.loadingMore.collect { _isLoadingMore.value = it } }
            return true
        }
        if (initialized) return collection != null || _posts.value.isNotEmpty()
        initialized = true
        this.userId = userId
        this.hashtag = hashtag.lowercase()
        this.source = when (segment) {
            0 -> ProfileFeedSource.SONGS
            1 -> ProfileFeedSource.FILMS
            2 -> ProfileFeedSource.LIKES
            3 -> ProfileFeedSource.SAVES
            4 -> ProfileFeedSource.HASHTAG
            else -> ProfileFeedSource.SONGS
        }
        val cachedPosts = ProfileFeedCache.posts.distinctBy { it.id }
        val profileUser = ProfileFeedCache.profileUser
        this.profileUser = profileUser
        _hasMore.value = ProfileFeedCache.hasMore
        // Clear cache after consuming
        ProfileFeedCache.posts = emptyList()
        ProfileFeedCache.hasMore = false
        ProfileFeedCache.profileUser = null

        // Profile API may return posts with empty user data since
        // the caller is already on the profile page. Enrich posts
        // with the profile user so PostCard can render avatar/username.
        _posts.value = if (profileUser != null) {
            cachedPosts.map { post ->
                if (post.user.username.isBlank() || post.user.avatarURL.isNullOrBlank()) {
                    post.copy(user = profileUser)
                } else {
                    post
                }
            }
        } else {
            cachedPosts
        }

        // Init engagement states for all posts
        val viewerId = authRepository.currentUserId ?: return _posts.value.isNotEmpty()
        _posts.value.forEach { post ->
            engagementManager.initState(
                postId = post.id,
                likeCount = post.likeCount,
                commentCount = post.commentCount,
                repostCount = post.repostCount, saveCount = post.saveCount,
                isLiked = post.isLiked,
                isSaved = false,
            )
        }
        viewModelScope.launch {
            engagementManager.checkLikeStatuses(_posts.value.map { it.id }, viewerId)
            engagementManager.checkSaveStatuses(_posts.value.map { it.id }, viewerId)
        }
        return _posts.value.isNotEmpty()
    }

    private fun enrichPost(post: CymbalPost): CymbalPost {
        val pu = profileUser ?: return post
        return if (post.user.username.isBlank() || post.user.avatarURL.isNullOrBlank()) {
            post.copy(user = pu)
        } else {
            post
        }
    }

    fun loadMore() {
        viewModelScope.launch { loadMoreSuspending() }
    }

    /**
     * Re-fetches the first page so engagement counts (likes, comments, reposts)
     * reflect the latest server state. Replaces the post list rather than
     * appending, and re-seeds engagement listeners.
     */
    fun refresh() {
        if (!initialized) return
        collection?.let { session ->
            session.failedIds.value.forEach { resolveCollectionPost(it, retry = true) }
            if (session.pageFailed.value) viewModelScope.launch { session.loadMore(retry = true) }
            return
        }
        viewModelScope.launch {
            val viewerId = authRepository.currentUserId ?: return@launch
            _isRefreshing.value = true
            try {
                val (newPosts, newHasMore) = when (source) {
                    ProfileFeedSource.COLLECTION -> return@launch
                    ProfileFeedSource.SONGS, ProfileFeedSource.FILMS -> {
                        val page = cloudFunctions.getProfilePosts(
                            userId = userId,
                            viewerId = viewerId,
                            limit = PAGE_SIZE,
                            lastTimestamp = null,
                            mediaType = source.mediaType?.value,
                        )
                        page.map { enrichPost(it) } to (page.size >= PAGE_SIZE)
                    }
                    ProfileFeedSource.LIKES -> {
                        val page = cloudFunctions.getLikedPosts(
                            userId = userId,
                            viewerId = viewerId,
                            limit = PAGE_SIZE,
                            offset = 0,
                        )
                        page.posts to page.hasMore
                    }
                    ProfileFeedSource.SAVES -> {
                        val fetched = cloudFunctions.getSavedPosts(
                            userId = userId,
                            limit = PAGE_SIZE,
                            offset = 0,
                        )
                        fetched to (fetched.size >= PAGE_SIZE)
                    }
                    ProfileFeedSource.HASHTAG -> {
                        val page = cloudFunctions.getHashtagPosts(
                            hashtag = hashtag,
                            pageSize = PAGE_SIZE,
                            beforeMs = null,
                        )
                        page.posts to page.hasMore
                    }
                }
                _posts.value = newPosts
                _hasMore.value = newHasMore
                newPosts.forEach { post ->
                    engagementManager.initState(
                        postId = post.id,
                        likeCount = post.likeCount,
                        commentCount = post.commentCount,
                        repostCount = post.repostCount, saveCount = post.saveCount,
                        isLiked = post.isLiked,
                        isSaved = false,
                    )
                }
                if (newPosts.isNotEmpty()) {
                    engagementManager.checkLikeStatuses(newPosts.map { it.id }, viewerId)
                    engagementManager.checkSaveStatuses(newPosts.map { it.id }, viewerId)
                }
            } catch (_: Exception) { }
            _isRefreshing.value = false
        }
    }

    private suspend fun loadMoreSuspending() {
        collection?.let { it.loadMore(); return }
        if (!_hasMore.value || _isLoadingMore.value) return
        val viewerId = authRepository.currentUserId ?: return
        _isLoadingMore.value = true
        try {
            when (source) {
                    ProfileFeedSource.COLLECTION -> Unit
                    ProfileFeedSource.SONGS, ProfileFeedSource.FILMS -> {
                        val lastTimestamp = _posts.value.lastOrNull()?.timestamp?.time ?: run {
                            _hasMore.value = false
                            _isLoadingMore.value = false
                            return
                        }
                        val page = cloudFunctions.getProfilePosts(
                            userId = userId,
                            viewerId = viewerId,
                            limit = PAGE_SIZE,
                            lastTimestamp = lastTimestamp,
                            mediaType = source.mediaType?.value,
                        )
                        val existingIds = _posts.value.map { it.id }.toSet()
                        val unique = page.filter { it.id !in existingIds }.map { enrichPost(it) }
                        _posts.value = _posts.value + unique
                        if (page.size < PAGE_SIZE) _hasMore.value = false
                        // Init engagement for new posts
                        unique.forEach { post ->
                            engagementManager.initState(
                                postId = post.id,
                                likeCount = post.likeCount,
                                commentCount = post.commentCount,
                                repostCount = post.repostCount, saveCount = post.saveCount,
                                isLiked = post.isLiked,
                                isSaved = false,
                            )
                        }
                        if (unique.isNotEmpty()) {
                            engagementManager.checkLikeStatuses(unique.map { it.id }, viewerId)
                            engagementManager.checkSaveStatuses(unique.map { it.id }, viewerId)
                        }
                    }
                    ProfileFeedSource.LIKES -> {
                        val offset = _posts.value.size
                        val fetched = cloudFunctions.getLikedPosts(
                            userId = userId,
                            viewerId = viewerId,
                            limit = PAGE_SIZE,
                            offset = offset,
                        ).posts
                        val existingIds = _posts.value.map { it.id }.toSet()
                        val unique = fetched.filter { it.id !in existingIds }
                        _posts.value = _posts.value + unique
                        if (fetched.size < PAGE_SIZE) _hasMore.value = false
                        unique.forEach { post ->
                            engagementManager.initState(
                                postId = post.id,
                                likeCount = post.likeCount,
                                commentCount = post.commentCount,
                                repostCount = post.repostCount, saveCount = post.saveCount,
                                isLiked = post.isLiked,
                                isSaved = false,
                            )
                        }
                        if (unique.isNotEmpty()) {
                            engagementManager.checkLikeStatuses(unique.map { it.id }, viewerId)
                            engagementManager.checkSaveStatuses(unique.map { it.id }, viewerId)
                        }
                    }
                    ProfileFeedSource.SAVES -> {
                        val offset = _posts.value.size
                        val fetched = cloudFunctions.getSavedPosts(
                            userId = userId,
                            limit = PAGE_SIZE,
                            offset = offset,
                        )
                        val existingIds = _posts.value.map { it.id }.toSet()
                        val unique = fetched.filter { it.id !in existingIds }
                        _posts.value = _posts.value + unique
                        if (fetched.size < PAGE_SIZE) _hasMore.value = false
                        unique.forEach { post ->
                            engagementManager.initState(
                                postId = post.id,
                                likeCount = post.likeCount,
                                commentCount = post.commentCount,
                                repostCount = post.repostCount, saveCount = post.saveCount,
                                isLiked = post.isLiked,
                                isSaved = false,
                            )
                        }
                        if (unique.isNotEmpty()) {
                            engagementManager.checkLikeStatuses(unique.map { it.id }, viewerId)
                            engagementManager.checkSaveStatuses(unique.map { it.id }, viewerId)
                        }
                    }
                    ProfileFeedSource.HASHTAG -> {
                        val lastTimestamp = _posts.value.lastOrNull()?.timestamp?.time ?: run {
                            _hasMore.value = false
                            _isLoadingMore.value = false
                            return
                        }
                        val page = cloudFunctions.getHashtagPosts(
                            hashtag = hashtag,
                            pageSize = PAGE_SIZE,
                            beforeMs = lastTimestamp,
                        )
                        val fetched = page.posts
                        val existingIds = _posts.value.map { it.id }.toSet()
                        val unique = fetched.filter { it.id !in existingIds }
                        _posts.value = _posts.value + unique
                        if (!page.hasMore) _hasMore.value = false
                        unique.forEach { post ->
                            engagementManager.initState(
                                postId = post.id,
                                likeCount = post.likeCount,
                                commentCount = post.commentCount,
                                repostCount = post.repostCount, saveCount = post.saveCount,
                                isLiked = post.isLiked,
                                isSaved = false,
                            )
                        }
                        if (unique.isNotEmpty()) {
                            engagementManager.checkLikeStatuses(unique.map { it.id }, viewerId)
                            engagementManager.checkSaveStatuses(unique.map { it.id }, viewerId)
                        }
                    }
                }
        } catch (_: Exception) { }
        _isLoadingMore.value = false
    }

    internal fun initMixedSaves(userId: String) {
        usesMixedSaves = true
        this.userId = userId
    }

    internal fun syncMixedSavesPosts(posts: List<CymbalPost>) {
        val previousIds = _posts.value.mapTo(hashSetOf()) { it.id }
        _posts.value = posts
        val viewer = authRepository.currentUserId ?: return
        val newPosts = posts.filter { it.id !in previousIds }
        if (newPosts.isEmpty()) return
        newPosts.forEach { post ->
            engagementManager.initState(
                post.id, post.likeCount, post.commentCount, post.repostCount,
                isLiked = post.isLiked, isSaved = true, saveCount = post.saveCount,
            )
        }
        viewModelScope.launch { engagementManager.checkLikeStatuses(newPosts.map { it.id }, viewer) }
    }

    internal fun playSavedTrack(
        saved: LiveSaveItem.Track,
        queue: List<QueuedTrack>,
        hasMore: Boolean,
        loadMore: (suspend () -> Unit)?,
    ) {
        val song = saved.track.song.withLiveDisplayArtwork()
        val track = saved.queuedTrack() ?: return
        viewModelScope.launch { playFeedTrack(song, track, queue, false, false, hasMore, loadMore) }
    }

    fun playPreview(
        post: CymbalPost,
        mixedQueue: List<QueuedTrack>? = null,
        mixedHasMore: Boolean = false,
        mixedPageLoader: (suspend () -> Unit)? = null,
    ) {
        viewModelScope.launch {
            if (mixedQueue != null) {
                playFeedTrack(post.track, post.toQueuedTrack(), mixedQueue, false, false, mixedHasMore, mixedPageLoader)
            } else routePostPlayTap(post, preferFullSong = false)
        }
    }

    internal fun updateMixedSavesQueue(queue: List<QueuedTrack>, hasMore: Boolean, loadMore: (suspend () -> Unit)?) {
        val origin = nowPlayingManager.activeContext
        if (origin is PlaybackOrigin.Profile && origin.userId == userId) {
            nowPlayingManager.updateFeedQueue(queue, hasMore && loadMore != null, loadMore ?: {})
        }
    }

    internal fun resolveCollectionPost(id: String, retry: Boolean = false) {
        viewModelScope.launch { collection?.resolve(id, retry) }
    }

    internal fun retryCollectionPage() {
        viewModelScope.launch { collection?.loadMore(retry = true) }
    }

    fun playFullSong(post: CymbalPost) {
        viewModelScope.launch {
            routePostPlayTap(post, preferFullSong = true, skipPlaybackModePrompt = true)
        }
    }

    private suspend fun routePostPlayTap(
        post: CymbalPost,
        preferFullSong: Boolean,
        skipPlaybackModePrompt: Boolean = false,
    ) {
        nowPlayingManager.lastUserInitiatedSourcePostId = post.id
        val collectionQueue = collection?.playbackQueue
        val generation = ++collectionPlayGeneration
        if (collectionQueue != null) {
            try { collectionQueue.prepare(post) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.profile_collection_post_error))
                return
            }
            if (generation != collectionPlayGeneration) return
            collectionQueue.activate(nowPlayingManager, post)
        } else nowPlayingManager.setPlaybackOrigin(PlaybackOrigin.Profile(userId))
        val queue = collectionQueue?.tracks ?: _posts.value.filter { it.mediaType == MediaType.TRACK }.map { it.toQueuedTrack() }
        playFeedTrack(post.track, post.toQueuedTrack(), queue, preferFullSong, skipPlaybackModePrompt,
            _hasMore.value, { loadMoreSuspending() }, afterPlay = collectionQueue?.let { { it.activate(nowPlayingManager, post) } })
    }

    private suspend fun playFeedTrack(
        song: fm.corus.android.data.model.CymbalTrack,
        track: QueuedTrack,
        queue: List<QueuedTrack>,
        preferFullSong: Boolean,
        skipPlaybackModePrompt: Boolean,
        hasMore: Boolean,
        loadMore: (suspend () -> Unit)?,
        afterPlay: (() -> Unit)? = null,
    ) {
        val sourceId = track.sourcePostId ?: return
        if (afterPlay == null) nowPlayingManager.setPlaybackOrigin(PlaybackOrigin.Profile(userId))
        nowPlayingManager.lastUserInitiatedSourcePostId = sourceId
        val musicService = musicServicePreference.current.value
        if (!preferFullSong && nowPlayingManager.isFullSongSessionActive(musicService, song.id, sourceId)) {
            nowPlayingManager.togglePlayPause()
            return
        }
        val playFullSongs = preferencesDataStore.effectivePlayFullSongsSync()
        val outcome = FullSongPlayCoordinator.playTapOutcome(
            track = song,
            sourcePostId = sourceId,
            queue = queue,
            nowPlaying = nowPlayingManager,
            remoteConfig = remoteConfig,
            musicService = musicService,
            playFullSongs = playFullSongs,
            playbackModePromptManager = playbackModePromptManager,
            skipPlaybackModePrompt = skipPlaybackModePrompt,
            preferFullSong = preferFullSong,
        )
        FullSongPlayCoordinator.applyPlayTapOutcome(
            outcome = outcome,
            track = song,
            sourcePostId = sourceId,
            queue = queue,
            nowPlaying = nowPlayingManager,
            remoteConfig = remoteConfig,
            musicService = musicService,
            playFullSongs = playFullSongs,
            playbackModePromptManager = playbackModePromptManager,
            onPreview = {
                if (queue.any { it.trackId == track.trackId }) {
                    nowPlayingManager.play(track = track, queue = queue, preferFullSong = preferFullSong)
                    if (afterPlay != null) afterPlay()
                    else nowPlayingManager.updateFeedQueue(queue, hasMore && loadMore != null, loadMore ?: {})
                } else {
                    nowPlayingManager.play(track = track, queue = listOf(track), preferFullSong = preferFullSong)
                }
            },
            scope = viewModelScope,
        )
    }

    fun toggleLike(postId: String) {
        val userId = authRepository.currentUserId ?: return
        engagementManager.toggleLike(postId, userId)
    }

    override fun toggleSave(postId: String) {
        val userId = authRepository.currentUserId ?: return
        engagementManager.toggleSave(postId, userId)
    }

    override fun deletePost(postId: String) {
        val userId = authRepository.currentUserId ?: return
        viewModelScope.launch {
            try {
                postRepository.deletePost(postId, userId)
                _posts.value = _posts.value.filter { it.id != postId }
                authRepository.bumpCymbalCount(-1)
                postDeletionEvent.notifyPostDeleted(postId)
                ToastManager.success(context.getString(fm.corus.android.localization.CorusStrings.post_toast_deleted))
            } catch (_: Exception) {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.feed_toast_failed_delete))
            }
        }
    }

    override fun isOwnPost(post: CymbalPost): Boolean {
        return post.user.id == authRepository.currentUserId
    }

    suspend fun resolveUsernameToId(username: String): String? {
        return try {
            userRepository.fetchUserByUsername(username)?.id
        } catch (_: Exception) { null }
    }

    // ── Share contacts & search ──

    override fun loadRecentShareContacts(includeCachedFallbacks: Boolean) {
        val userId = authRepository.currentUserId ?: return
        loadRecentShareRecipients(
            userId = userId,
            messageRepository = messageRepository,
            userRepository = userRepository,
            includeCachedFallbacks = includeCachedFallbacks,
            setContacts = { _recentShareContacts.value = it },
            setLoading = { _isLoadingShareContacts.value = it },
            scope = viewModelScope,
        )
    }

    override fun searchShareUsers(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            shareSearchJob?.cancel()
            _shareSearchResults.value = emptyList()
            _isShareSearching.value = false
            return
        }

        shareSearchJob?.cancel()
        _shareSearchResults.value = emptyList()
        _isShareSearching.value = true
        shareSearchJob = viewModelScope.launch {
            delay(250)
            try {
                _shareSearchResults.value = messageRepository.searchShareRecipients(authRepository.currentUserId ?: return@launch, trimmed, userRepository) { partial ->
                    _shareSearchResults.value = partial
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                _shareSearchResults.value = emptyList()
            }
            _isShareSearching.value = false
        }
    }

    internal fun sendSavedSongToUser(recipient: ShareRecipient, track: fm.corus.android.data.model.CymbalTrack, message: String) {
        val sender = authRepository.currentUserId ?: return
        messageRepository.queueSongShare(context, sender, recipient, track, message.trim())
    }

    internal suspend fun savedSongBackCover(track: fm.corus.android.data.model.CymbalTrack): String? {
        val matching = cloudFunctions.fetchSongPostsFromCloud(
            track.id, track.spotifyURI, track.isrc, track.name, track.artistName,
        ).posts.filter {
            if (track.albumName.isBlank()) it.track.id == track.id
            else it.track.albumName.equals(track.albumName, ignoreCase = true)
        }
        return matching.firstNotNullOfOrNull { it.track.albumArtBackURL?.takeIf(String::isNotBlank) }
            ?: matching.firstOrNull()?.let { fetchBackCover(it.id) }
    }

    override fun sendPostToUser(recipient: ShareRecipient, post: CymbalPost, message: String) {
        val sender = authRepository.currentUserId ?: return
        messageRepository.queuePostShare(context, sender, recipient, post, message.trim())
    }

    override fun reportPost(postId: String, postUserId: String) {
        val currentUserId = authRepository.currentUserId ?: return
        analyticsService.logReportPost(postId, "reported_from_feed")
        viewModelScope.launch {
            try {
                userRepository.submitReport(
                    reporterId = currentUserId,
                    targetUserId = postUserId,
                    postId = postId,
                    reason = "reported_from_feed",
                    details = "",
                )
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.feed_toast_post_reported))
            } catch (_: Exception) {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.feed_toast_failed_report))
            }
        }
    }

    override fun blockUser(targetUserId: String) {
        val currentUserId = authRepository.currentUserId ?: return
        viewModelScope.launch {
            try {
                userRepository.blockUser(currentUserId, targetUserId)
                _posts.value = _posts.value.filter { it.user.id != targetUserId }
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.feed_toast_user_blocked))
            } catch (_: Exception) {
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.feed_toast_failed_block))
            }
        }
    }

    suspend fun fetchMovieDetails(movieId: Int): TMDBMovieDetails? {
        return try {
            tmdbApiService.getMovieDetails(movieId)
        } catch (_: Exception) {
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
    }
}
