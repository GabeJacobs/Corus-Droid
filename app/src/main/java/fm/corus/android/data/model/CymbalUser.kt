package fm.corus.android.data.model

import java.util.Date
import fm.corus.android.domain.DisplayNameValidator
import fm.corus.android.domain.PlaylistTrialUsed
import fm.corus.android.ui.navigation.OtherProfileRoute

data class CymbalUser(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarURL: String? = null,
    val avatarThumbURL: String? = null,
    val bio: String = "",
    val showTrophies: Boolean = true,
    val showCityOnProfile: Boolean = true,
    val website: String? = null,
    val isVerified: Boolean = false,
    val isClubMember: Boolean = false,
    val pinnedTrackPostId: String? = null,
    /** Staff flag (server-managed; absent = false). Gates the staff-only "Corus" flair option. */
    val isStaff: Boolean = false,
    val isBot: Boolean = false,
    val botType: String? = null,
    val followerCount: Int = 0,
    val followingCount: Int = 0,
    val hashtagCount: Int = 0,
    val cymbalCount: Int = 0,
    val trackCount: Int? = null,
    val movieCount: Int? = null,
    val savesCount: Int = 0,
    /** Mirror of users_v2/{uid}.likesCount — server-maintained count of posts this
     *  user has liked (mirrors savesCount). Drives the Likes-tab "export all" gate. */
    val likesCount: Int? = null,
    /** Mirror of users_v2/{uid}.favoritesCount — drives the favorite-people cap. */
    val favoritesCount: Int = 0,
    /**
     * True when the Firestore doc had a numeric `favoritesCount`. A missing
     * field must not wipe a known-positive count (iOS `favFieldPresent`).
     */
    val favoritesCountSpecified: Boolean = false,
    val vinylColor: String = "black",
    val frameColor: String = "black",
    val profileFlair: String = "checkmark",
    val rainEffect: String = "off",
    val snowEffect: String = "off",
    val discoEffect: String = "off",
    val discoDarkModeOnly: Boolean = false,
    val featuredTab: String = "music",
    val profileTabOrder: List<String> = emptyList(),
    val hiddenProfileTabs: List<String> = emptyList(),
    val artistsInCommonCount: Int? = null,
    val deletionStatus: String? = null,
    val lastPostedAt: Date? = null,
    val createdAt: Date? = null,
    /**
     * First-activation timestamp for the Corus Club subscription. Set on
     * initial trial/purchase and only cleared on cancel — not bumped by
     * renewals — so it represents the user's *original* sign-up.
     */
    val clubMemberSince: Date? = null,
    /**
     * Mirror of users_v2/{uid}.tasteSeedCount — how many onboarding-quiz picks
     * the server persisted (private/tasteSeed). > 0 means taste matches can be
     * ranked from the quiz seed before this user has posted, so the search
     * rail's post-count pre-gate must not suppress the fetch. Absent (null) on
     * accounts that never took the quiz.
     */
    val tasteSeedCount: Int? = null,
    /** Mirror of users_v2/{uid}.playlistTrialUsed for client-side playlist gating. */
    val playlistTrialUsed: PlaylistTrialUsed = PlaylistTrialUsed(),
    /** Catalog artist name from artistLinks. Artists and Labels cards prefer
     *  this over [displayName]; labels / unlinked accounts leave it null. */
    val officialArtistName: String? = null,
) {
    val hasClubAccess: Boolean get() = isClubMember || isVerified

    val rawVinylStyle: VinylStyle get() = VinylStyle.from(vinylColor)
    val rawFrameStyle: FrameStyle get() = FrameStyle.from(frameColor)
    val rawFlairStyle: FlairStyle get() = FlairStyle.from(profileFlair)
    val rawRainIntensity: RainIntensity get() = RainIntensity.from(rainEffect)
    val rawSnowIntensity: SnowIntensity get() = SnowIntensity.from(snowEffect)
    val rawDiscoIntensityLevel: DiscoIntensity get() = DiscoIntensity.from(discoEffect)

    val vinylStyle: VinylStyle get() = if (hasClubAccess) rawVinylStyle else VinylStyle.BLACK
    val frameStyle: FrameStyle get() = if (hasClubAccess) rawFrameStyle else FrameStyle.BLACK
    // Free users always render/select None. Club/verified keep their saved
    // pick; a missing stored value still parses as checkmark so a newly
    // granted member shows the badge without a second write.
    val flairStyle: FlairStyle get() = if (hasClubAccess) rawFlairStyle else FlairStyle.NONE
    val rainIntensity: RainIntensity get() = if (hasClubAccess) rawRainIntensity else RainIntensity.OFF
    val snowIntensity: SnowIntensity get() = if (hasClubAccess) rawSnowIntensity else SnowIntensity.OFF
    val discoIntensityLevel: DiscoIntensity get() = if (hasClubAccess) rawDiscoIntensityLevel else DiscoIntensity.OFF

    fun visibleDiscoIntensity(isDark: Boolean): DiscoIntensity =
        discoIntensityLevel.visible(discoDarkModeOnly, isDark)
    val isMusicBot: Boolean get() = isBot && botType == "music"
    val isFilmBot: Boolean get() = isBot && botType == "film"

    /**
     * Seeds [OtherProfileRoute] with identity we already have so the profile
     * header paints immediately (avatar, name, username) while stats and the
     * grid stay on skeleton until getProfileData returns. Counts are left
     * null — search docs and feed author previews both have counts that are
     * either stale or zero, and iOS always waits for the live profile.
     */
    fun toOtherProfileRoute(
        isFollowing: Boolean? = null,
        expectMapCity: Boolean = false,
    ) = OtherProfileRoute(
        userId = id,
        avatarURL = avatarURL,
        avatarThumbURL = avatarThumbURL,
        initialDisplayName = displayName.takeIf { it.isNotBlank() },
        initialUsername = username.takeIf { it.isNotBlank() },
        initialBio = bio.takeIf { it.isNotBlank() },
        initialHasWebsite = !website.isNullOrBlank(),
        // Feed author previews may omit tab preferences. A missing preference
        // is not evidence that both tabs are visible while the profile loads.
        initialMediaTabs = if (!isBot && (profileTabOrder.isNotEmpty() || hiddenProfileTabs.isNotEmpty())) {
            visibleMediaTabIndices()
        } else {
            emptyList()
        },
        initialIsVerified = isVerified,
        initialIsClubMember = isClubMember,
        initialIsFollowing = isFollowing,
        expectMapCity = expectMapCity,
    )

    /**
     * Initial profile-tab segment based purely on the per-medium counters on
     * the user document. Returns null when those counters aren't populated —
     * callers should fall back to deriving from loaded posts (see
     * [preferredProfileSegmentFromPosts]). Bots always default to 0.
     */
    fun tabPreferences(booksEnabled: Boolean = false): ProfileTabPreferences =
        ProfileTabPreferences.resolve(
            featuredTab = featuredTab,
            tabOrder = profileTabOrder,
            hiddenTabs = hiddenProfileTabs,
            booksEnabled = booksEnabled,
        )

    fun visibleMediaTabIndices(booksEnabled: Boolean = false): List<Int> =
        tabPreferences(booksEnabled).visibleLogicalIndices(booksEnabled)

    /**
     * Logical media-tab index to land on (0 music / 1 film). Hidden tabs are
     * skipped. The first visible tab with posts wins.
     */
    val preferredProfileSegment: Int?
        get() {
            if (isBot) return 0
            return tabPreferences().preferredLogicalSegment(
                trackCount = trackCount,
                movieCount = movieCount,
                bookCount = null,
                booksEnabled = false,
            )
        }

    /**
     * Initial profile-tab segment derived from already-loaded posts, used
     * when the per-medium counters on the user doc aren't populated.
     *
     * @param loadedPosts the page of posts already fetched for this profile
     * @param hasMore whether more posts remain unfetched
     * @return 1 (FILM) when the loaded set is exhausted and contains films
     *   but no songs; 0 (MUSIC) when the loaded set is exhausted; null while
     *   we still don't have a complete picture.
     */
    fun preferredProfileSegmentFromPosts(
        loadedPosts: List<CymbalPost>,
        hasMore: Boolean,
    ): Int? {
        if (isBot) return 0
        // Trust the explicit counters first if we have them.
        preferredProfileSegment?.let { return it }
        // Otherwise we can only decide once we've seen every post — either the
        // page exhausted the user's content, or the loaded set already covers
        // every cymbal on their profile per the (still-trusted) total counter.
        val sawEverything = !hasMore || loadedPosts.size >= cymbalCount
        if (!sawEverything) return null
        val hasTrack = loadedPosts.any { it.mediaType == MediaType.TRACK }
        val hasMovie = loadedPosts.any { it.mediaType == MediaType.MOVIE }
        return tabPreferences().preferredLogicalSegment(
            hasTrack = hasTrack,
            hasMovie = hasMovie,
            hasBook = false,
            booksEnabled = false,
        )
    }

    fun withArtistsInCommonCount(count: Int?): CymbalUser =
        copy(artistsInCommonCount = count)

    companion object {
        /**
         * Synthesizes a [CymbalUser] from a post's denormalized `author` block.
         * Field set mirrors `buildAuthorPreview()` in the backend
         * (`Corus-Web/backend/functions/postCreate.js`). Counts /
         * customization not carried on the preview get safe defaults — feed
         * rendering doesn't read those, and surfaces that do (profile pages,
         * customization sheets) fetch the user doc directly.
         *
         * Returns null when the block is missing or empty (no username AND
         * no displayName), so callers can fall back to a per-uid fetch for
         * legacy posts not yet covered by the one-time backfill.
         */
        fun fromAuthorPreview(uid: String, data: Map<String, Any?>?): CymbalUser? {
            if (data == null) return null
            val username = data["username"] as? String ?: ""
            val displayName = DisplayNameValidator.resolved(data["displayName"] as? String, username)
            if (username.isEmpty() && displayName.isEmpty()) return null
            return CymbalUser(
                id = uid,
                username = username,
                displayName = displayName,
                avatarURL = data["avatarURL"] as? String,
                avatarThumbURL = data["avatarThumbURL"] as? String,
                isVerified = data["isVerified"] as? Boolean ?: false,
                isClubMember = data["isClubMember"] as? Boolean ?: false,
                isBot = data["isBot"] as? Boolean ?: false,
                botType = data["botType"] as? String,
                profileFlair = data["profileFlair"] as? String ?: "checkmark",
            )
        }

        fun fromMap(id: String, data: Map<String, Any?>): CymbalUser = CymbalUser(
            id = id,
            username = data["username"] as? String ?: "",
            displayName = DisplayNameValidator.resolved(data["displayName"] as? String, data["username"] as? String ?: ""),
            avatarURL = data["avatarURL"] as? String,
            avatarThumbURL = data["avatarThumbURL"] as? String,
            bio = data["bio"] as? String ?: "",
            showTrophies = data["showTrophies"] as? Boolean ?: true,
            showCityOnProfile = data["showCityOnProfile"] as? Boolean ?: true,
            website = data["website"] as? String,
            isVerified = data["isVerified"] as? Boolean ?: false,
            isClubMember = data["isClubMember"] as? Boolean ?: false,
            pinnedTrackPostId = data["pinnedTrackPostId"] as? String,
            isStaff = data["isStaff"] as? Boolean ?: false,
            isBot = data["isBot"] as? Boolean ?: false,
            botType = data["botType"] as? String,
            followerCount = (data["followerCount"] as? Number)?.toInt() ?: 0,
            followingCount = (data["followingCount"] as? Number)?.toInt() ?: 0,
            hashtagCount = (data["hashtagCount"] as? Number)?.toInt() ?: 0,
            cymbalCount = (data["cymbalCount"] as? Number)?.toInt() ?: 0,
            trackCount = (data["trackCount"] as? Number)?.toInt(),
            movieCount = (data["movieCount"] as? Number)?.toInt(),
            savesCount = (data["savesCount"] as? Number)?.toInt() ?: 0,
            likesCount = (data["likesCount"] as? Number)?.toInt(),
            favoritesCount = (data["favoritesCount"] as? Number)?.toInt() ?: 0,
            favoritesCountSpecified = data["favoritesCount"] is Number,
            vinylColor = data["vinylColor"] as? String ?: "black",
            frameColor = data["frameColor"] as? String ?: "black",
            profileFlair = data["profileFlair"] as? String ?: "checkmark",
            rainEffect = data["rainEffect"] as? String ?: "off",
            snowEffect = data["snowEffect"] as? String ?: "off",
            discoEffect = data["discoEffect"] as? String ?: "off",
            discoDarkModeOnly = data["discoDarkModeOnly"] as? Boolean ?: false,
            featuredTab = ProfileMediaTab.featuredFromRaw(data["featuredTab"] as? String).raw,
            profileTabOrder = ProfileTabPreferences.parseStringList(data["profileTabOrder"]),
            hiddenProfileTabs = ProfileTabPreferences.parseStringList(data["hiddenProfileTabs"]),
            artistsInCommonCount = (data["artistsInCommonCount"] as? Number)?.toInt(),
            deletionStatus = data["deletionStatus"] as? String,
            lastPostedAt = (data["lastPostedAt"] as? com.google.firebase.Timestamp)?.toDate(),
            // Firestore direct reads give a Timestamp; the getNewUsers callable
            // sends millis (a Number). Accept either so "Joined Nh ago" renders.
            createdAt = (data["createdAt"] as? com.google.firebase.Timestamp)?.toDate()
                ?: (data["createdAt"] as? Number)?.let { java.util.Date(it.toLong()) },
            clubMemberSince = (data["clubMemberSince"] as? com.google.firebase.Timestamp)?.toDate(),
            tasteSeedCount = (data["tasteSeedCount"] as? Number)?.toInt(),
            playlistTrialUsed = PlaylistTrialUsed.fromFirestore(data),
            officialArtistName = (data["officialArtistName"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}
