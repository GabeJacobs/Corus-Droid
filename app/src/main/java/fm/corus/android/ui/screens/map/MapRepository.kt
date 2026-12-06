package fm.corus.android.ui.screens.map

import android.content.Context
import android.location.Location
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import dagger.hilt.android.qualifiers.ApplicationContext
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalUser
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MapRepository @Inject constructor(@ApplicationContext context: Context, private val auth: FirebaseAuth, private val db: FirebaseFirestore, private val functions: FirebaseFunctions, private val analytics: fm.corus.android.service.AnalyticsService) {
    data class TasteMatchIdsCache(val ids: List<String>, val fetchedAt: Long) {
        val isFresh: Boolean get() = System.currentTimeMillis() - fetchedAt <= 15L * 60 * 1000
    }
    private val appContext = context.applicationContext
    private data class ResolvedCityLocation(val userId: String, val location: Location, val city: MapCity)
    private var resolvedCityLocation: ResolvedCityLocation? = null
    init {
        auth.addAuthStateListener { resolvedCityLocation = null }
    }

    // Keep the actual fix in memory, with a transit margin before the server's
    // two-minute expiry. A city label alone is never location evidence.
    private fun freshCityLocation(nowMs: Long = System.currentTimeMillis()): ResolvedCityLocation? {
        val cached = resolvedCityLocation ?: return null
        val fix = cached.location
        if (cached.userId != currentUserId || !cityChatLocationIsFresh(fix.time, fix.accuracy, fix.latitude, fix.longitude, nowMs)) {
            resolvedCityLocation = null
            return null
        }
        return cached
    }

    fun cachedJoinLocation(nowMs: Long = System.currentTimeMillis()): Location? {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED ||
            androidx.core.content.ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) { resolvedCityLocation = null; return null }
        return freshCityLocation(nowMs)?.location?.let(::Location)
    }
    fun text(@androidx.annotation.StringRes id: Int): String = appContext.getString(id)
    fun event(action: String, mode: String = "map", value: String? = null, count: Int? = null, durationMs: Long? = null) {
        analytics.logEvent("map_event", buildMap {
            put("action", action); put("mode", mode)
            value?.let { put("value", it) }; count?.let { put("count", it) }
            durationMs?.let { put("duration_ms", it.coerceAtLeast(0)) }
        })
    }
    private val preferences = context.getSharedPreferences("map_preview", Context.MODE_PRIVATE)
    private val ownCityPreferences = context.getSharedPreferences("own_map_city", Context.MODE_PRIVATE)
    fun cachedOwnMapCity(uid: String): fm.corus.android.data.model.ProfileMapCity? {
        val cityId = ownCityPreferences.getString("$uid.cityId", null) ?: return null
        val label = ownCityPreferences.getString("$uid.label", null) ?: return null
        if (cityId.isEmpty() || label.isEmpty()) return null
        return fm.corus.android.data.model.ProfileMapCity(cityId, label)
    }
    fun saveOwnMapCity(uid: String, city: fm.corus.android.data.model.ProfileMapCity?) {
        val editor = ownCityPreferences.edit()
        if (city == null) editor.remove("$uid.cityId").remove("$uid.label")
        else editor.putString("$uid.cityId", city.cityId).putString("$uid.label", city.label)
        editor.apply()
    }
    private val cityHintPreferences = context.getSharedPreferences("profile_city_hint", Context.MODE_PRIVATE)
    private val tasteMatchPreferences = context.getSharedPreferences("map_taste_matches", Context.MODE_PRIVATE)
    fun otherProfileHasCity(uid: String): Boolean? {
        if (!cityHintPreferences.contains(uid)) return null
        return cityHintPreferences.getBoolean(uid, false)
    }
    fun saveOtherProfileHasCity(uid: String, hasCity: Boolean) {
        cityHintPreferences.edit().putBoolean(uid, hasCity).apply()
    }
    private val tasteMutex = Mutex()
    private val latestMutex = Mutex()
    private var latestOwner: String? = null
    private var latestRevision = -1L
    private val latestCache = mutableMapOf<String, Pair<Long, CymbalPost?>>()
    private var fullCitiesCache: Triple<Long, String, List<MapCitySummary>>? = null
    fun savedAudience(): String = currentUserId?.let { preferences.getString("$it.audience", "everyone") } ?: "everyone"
    fun rememberAudience(value: String) { currentUserId?.let { preferences.edit().putString("$it.audience", value).apply() } }
    fun sheetAudience(liveAudience: String?, isSharing: Boolean): String {
        val saved = currentUserId?.let { preferences.getString("$it.audience", null) }
        if (saved == "off") return "off"
        if (isSharing && liveAudience == "following") return "following"
        if (isSharing && liveAudience == "everyone") return "everyone"
        return saved ?: "everyone"
    }
    val currentUserId get() = auth.currentUser?.uid
    fun cachedTasteMatchIds(uid: String): TasteMatchIdsCache? {
        val fetchedAt = tasteMatchPreferences.getLong("$uid.fetchedAt", 0L)
        if (fetchedAt <= 0L || System.currentTimeMillis() - fetchedAt > 24L * 60 * 60 * 1000) return null
        return TasteMatchIdsCache(tasteMatchPreferences.getStringSet("$uid.ids", emptySet()).orEmpty().toList(), fetchedAt)
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun fetchTasteMatchIds(uid: String): List<String> = tasteMutex.withLock {
        check(auth.currentUser?.uid == uid)
        // Presence and Remote Config can both refresh the map on entry. A
        // queued caller reuses the result instead of repeating a costly scan.
        cachedTasteMatchIds(uid)?.takeIf { it.isFresh }?.let { return@withLock it.ids }
        val ids = (call("getMapTasteMatchIds")["ids"] as? List<*>)
            .orEmpty().filterIsInstance<String>().distinct()
        if (auth.currentUser?.uid == uid) tasteMatchPreferences.edit()
            .putStringSet("$uid.ids", ids.toSet())
            .putLong("$uid.fetchedAt", System.currentTimeMillis())
            .apply()
        ids
    }
    /**
     * One-shot server read of the viewer's `map_presence` doc. Matches iOS
     * `MapPresenceService.fetchLiveProfileCity` (`getDocument(source: .server)`).
     * Missing doc → null (not sharing). Network / permission errors throw so
     * the caller can leave the disk cache untouched.
     */
    suspend fun fetchLiveProfileCity(uid: String): fm.corus.android.data.model.ProfileMapCity? {
        val snap = db.collection("map_presence").document(uid).get(Source.SERVER).await()
        if (!snap.exists()) return null
        return fm.corus.android.data.model.ProfileMapCity.fromPresence(snap.data)
    }

    fun ownPresence(uid: String, serverOnly: Boolean = false) = callbackFlow {
        val listener = db.collection("map_presence").document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) { trySend(null); return@addSnapshotListener }
            if (auth.currentUser?.uid != uid) return@addSnapshotListener
            if (serverOnly && snapshot?.metadata?.isFromCache == true) return@addSnapshotListener
            trySend(snapshot?.data)
        }
        awaitClose { listener.remove() }
    }
    fun canonicalUpdates(ids: List<String>) = callbackFlow {
        val uid = currentUserId
        val listeners=ids.distinct().map { id -> db.collection("canonical_cities").document(id).addSnapshotListener { snapshot,error ->
            val data=snapshot?.data
            if(error == null && data != null && snapshot.metadata.isFromCache == false && currentUserId == uid && data["cityId"] == id) trySend(MapCity.decode(data))
        } }
        awaitClose { listeners.forEach { it.remove() } }
    }
    fun previewUpdates(uid: String) = callbackFlow {
        val listener = db.collection("users_v2").document(uid).addSnapshotListener { snapshot, error ->
            if (error != null || auth.currentUser?.uid != uid) return@addSnapshotListener
            val data = snapshot?.get("settings.mapPlaybackPreview") as? Map<*, *>
            fun ids(key: String) = (data?.get(key) as? List<*>)?.filterIsInstance<String>()?.toSet().orEmpty()
            trySend(MapPreviewUsage(ids("listen"), ids("watch")))
        }
        awaitClose { listener.remove() }
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun call(name: String, payload: Map<String, Any?> = emptyMap()): Map<String, Any?> {
        val uid = auth.currentUser?.uid ?: error("Please sign in.")
        val started = android.os.SystemClock.elapsedRealtime()
        try {
            val result = functions.getHttpsCallable(name).call(payload).await().getData() as? Map<String, Any?> ?: error("Invalid response")
            check(auth.currentUser?.uid == uid) { "Account changed." }
            if (name.startsWith("getMap") || name == "searchMapPeople") event("request_finished", if (name == "getMapTasteMatchIds") "taste" else if (name == "getMapCityPeople" || name == "searchMapPeople") "people" else "directory", "success", count = (result["people"] as? List<*>)?.size ?: (result["cities"] as? List<*>)?.size, durationMs = android.os.SystemClock.elapsedRealtime()-started)
            if (name in listOf("resolveMapCity", "searchMapCities", "getMapCitySummaries", "getMapCityPeople", "searchMapPeople")) requireMapCommunityVersion(result)
            return result
        } catch (error: Exception) {
            if (name.startsWith("getMap") || name == "searchMapPeople") event("request_finished", if (name == "getMapTasteMatchIds") "taste" else if (name == "getMapCityPeople" || name == "searchMapPeople") "people" else "directory", "error", durationMs = android.os.SystemClock.elapsedRealtime()-started)
            throw error
        }
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun cities(following: List<String>, taste: List<String>, selectedCommunityId: String? = null, previewOnly: Boolean = false): List<MapCitySummary> {
        val out = linkedMapOf<String, MapCitySummary>(); var cursor: String? = null; val seen = mutableSetOf<String>()
        do {
            val payload = mutableMapOf<String, Any?>("followingIds" to following, "tasteIds" to taste, "cursor" to cursor, "selectedCommunityId" to selectedCommunityId)
            if (previewOnly) payload["previewOnly"] = true
            val response = call("getMapCitySummaries", payload)
            (response["cities"] as? List<Map<String, Any?>>).orEmpty().forEach { d ->
                val city = MapCity.decode(d)
                val facets = (d["facets"] as? Map<String, Map<String, Any?>>).orEmpty().mapValues { (_, f) ->
                    MapFacet((f["count"] as? Number)?.toInt() ?: 0, (f["previews"] as? List<Map<String, Any?>>).orEmpty().map { person(it + city.payload()) }, f["includesViewer"] == true)
                }
                out[city.cityId] = MapCitySummary(city, facets, (d["parentCommunity"] as? Map<String, Any?>)?.let(MapCity::decode), (d["subdivisions"] as? List<Map<String, Any?>>).orEmpty().map(MapCity::decode))
            }
            cursor = response["nextCursor"] as? String
            check(cursor == null || seen.add(cursor!!)) { "Couldn’t load more cities. Please try again." }
        } while (cursor != null)
        return out.values.toList().also { cities ->
            if (!previewOnly && selectedCommunityId == null) fullCitiesCache = Triple(System.currentTimeMillis(), currentUserId.orEmpty(), cities)
        }
    }
    suspend fun previewCities(): List<MapCitySummary> {
        val cached = fullCitiesCache
        if (cached != null && cached.second == currentUserId && System.currentTimeMillis() - cached.first < 60_000) return cached.third
        return cities(emptyList(), emptyList(), previewOnly = true)
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun people(city: MapCity, filter: String, following: List<String>, taste: List<String>, cursor: String? = null, selectedCommunityId: String? = null): MapPeoplePage {
        val response = call("getMapCityPeople", mapOf("cityId" to city.cityId, "filter" to filter, "followingIds" to following, "tasteIds" to taste, "cursor" to cursor, "selectedCommunityId" to selectedCommunityId))
        return MapPeoplePage((response["people"] as? List<Map<String, Any?>>).orEmpty().map { person(it + city.payload()) }, response["nextCursor"] as? String)
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun searchPeople(query: String, filter: String, following: List<String>, taste: List<String>, selectedCommunityId: String? = null): List<MapPerson> {
        val response = call("searchMapPeople", mapOf("query" to query, "filter" to filter, "followingIds" to following, "tasteIds" to taste, "selectedCommunityId" to selectedCommunityId))
        return (response["people"] as? List<Map<String, Any?>>).orEmpty().map(::person)
    }
    @Suppress("UNCHECKED_CAST")
    private fun person(d: Map<String, Any?>): MapPerson {
        val uid = d["uid"] as? String ?: ""
        val canonical = d["user"] as? Map<String, Any?>
        return MapPerson(
            city = MapCity.decode(d),
            user = CymbalUser.fromMap(uid, canonical ?: d),
            updatedAt = (d["updatedAt"] as? Number)?.toLong() ?: 0,
            hasPlayableMusic = d["hasPlayableMusic"] as? Boolean,
            latestPlayableTrackPostId = (d["latestPlayableTrackPostId"] as? String)?.takeIf(String::isNotBlank),
        )
    }

    private data class CitySearchEntry(val at: Long, val cities: List<MapCity>)
    private var citySearchOwner: String? = null
    private val citySearchCache = linkedMapOf<String, CitySearchEntry>()
    private fun cityQueryKey(query: String) = java.text.Normalizer.normalize(query, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(java.util.Locale.ROOT).trim().replace(Regex("\\s+"), " ")

    @Synchronized fun cachedCitySearch(query: String, concerts: Boolean = false): List<MapCity>? {
        val uid = auth.currentUser?.uid ?: return null
        if (citySearchOwner != uid) { citySearchCache.clear(); citySearchOwner = uid }
        val cached = citySearchCache["$concerts:${cityQueryKey(query)}"] ?: return null
        return cached.cities.takeIf { android.os.SystemClock.elapsedRealtime() - cached.at < 60_000 }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun search(query: String, concerts: Boolean = false): List<MapCity> {
        cachedCitySearch(query, concerts)?.let { return it }
        val uid = auth.currentUser?.uid ?: error("Please sign in.")
        val response = call("searchMapCities", mapOf("query" to query.trim(), "limit" to 30, "purpose" to if (concerts) "concerts" else "map"))
        val cities = (response["cities"] as? List<Map<String, Any?>>).orEmpty().map(MapCity::decode)
        synchronized(this) {
            if (auth.currentUser?.uid == uid && response["providerUnavailable"] != true && response["concertRankingUnavailable"] != true) {
                if (citySearchOwner != uid) { citySearchCache.clear(); citySearchOwner = uid }
                if (citySearchCache.size >= 64) citySearchCache.remove(citySearchCache.keys.first())
                citySearchCache["$concerts:${cityQueryKey(query)}"] = CitySearchEntry(android.os.SystemClock.elapsedRealtime(), cities)
            }
        }
        return cities
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun resolve(location: Location): MapCity {
        val cached = freshCityLocation()
        if (cached != null && cached.location.time == location.time &&
            cached.location.latitude == location.latitude && cached.location.longitude == location.longitude &&
            cached.location.accuracy == location.accuracy) return cached.city
        val uid = currentUserId ?: error("Please sign in.")
        val result = call("resolveMapCity", mapOf("latitude" to location.latitude, "longitude" to location.longitude))
        val city = MapCity.decode(result["city"] as? Map<String, Any?> ?: error("Couldn’t find your city. Choose another city."))
        resolvedCityLocation = ResolvedCityLocation(uid, Location(location), city)
        return city
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun resolveCityId(cityId: String): MapCity? {
        val result = call("resolveMapCity", mapOf("cityId" to cityId))
        val city = result["city"] as? Map<String, Any?> ?: return null
        return MapCity.decode(city).takeIf { it.cityId.isNotEmpty() }
    }
    suspend fun share(user: CymbalUser, city: MapCity, audience: String, source: String) {
        check(auth.currentUser?.uid == user.id)
        db.collection("map_presence").document(user.id).set(city.payload() + mapOf("uid" to user.id, "username" to user.username, "displayName" to user.displayName, "bio" to user.bio, "avatarURL" to (user.avatarURL ?: ""), "avatarThumbURL" to (user.avatarThumbURL ?: ""), "audience" to audience, "source" to source, "updatedAt" to FieldValue.serverTimestamp()), com.google.firebase.firestore.SetOptions.merge()).await()
    }
    suspend fun stopSharing() { val uid = auth.currentUser?.uid ?: return; db.collection("map_presence").document(uid).delete().await() }
    suspend fun chat(cityId: String): MapChatStatus {
        // Omit currentCityId to discover joinable chats before requesting a fix.
        // The join endpoint still verifies eligibility when needed.
        val data = call("getCityChat", mapOf("cityId" to cityId))
        return MapChatStatus(
            threadId = data["threadId"] as? String ?: "",
            member = data["isMember"] == true,
            canJoin = data["canJoin"] == true,
            clusterMember = data["isClusterMember"] == true,
        )
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun join(city: MapCity, location: Location?): MapChatJoinResult {
        val uid = currentUserId ?: error("Please sign in.")
        val payload = if (location == null) mapOf("cityId" to city.cityId) else {
            val resolved = resolve(location)
            mapOf("cityId" to city.cityId, "location" to mapOf("cityId" to resolved.cityId, "latitude" to location.latitude, "longitude" to location.longitude, "accuracy" to location.accuracy, "timestamp" to location.time))
        }
        val response = call("joinCityChat", payload + ("includeThread" to true))
        val id = response["threadId"] as? String ?: error("Couldn’t join city chat.")
        val thread = (response["thread"] as? Map<String, Any?>)?.takeIf {
            it["id"] == id && it["type"] == "group" && it["cityChatId"] == city.cityId &&
                (it["memberIds"] as? List<*>)?.contains(uid) == true
        }?.let { fm.corus.android.data.model.CymbalThread.fromMap(id, it) }
        return MapChatJoinResult(id, thread)
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun posts(userId: String, mode: String, beforeMs: Long? = null): List<CymbalPost> = (call("getProfilePosts", mapOf("userId" to userId, "pageSize" to 15, "beforeMs" to beforeMs, "mediaType" to if (mode == "listen") "track" else "movie"))["posts"] as? List<Map<String, Any?>>).orEmpty().map(CymbalPost::fromCloudData)
    @Suppress("UNCHECKED_CAST")
    suspend fun post(postId: String): CymbalPost? {
        if (postId.isBlank()) return null
        val data = call("getPostDetail", mapOf("postId" to postId))["post"] as? Map<String, Any?> ?: return null
        return CymbalPost.fromCloudData(data)
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun latest(ids: List<String>): Map<String, CymbalPost?> = latestMutex.withLock {
        val revision = fm.corus.android.domain.MapPostChanges.revisions.value
        if (latestRevision != revision) { latestCache.clear(); latestRevision = revision }
        val viewer = currentUserId ?: error("Please sign in.")
        if (latestOwner != viewer) { latestOwner = viewer; latestCache.clear() }
        val unique = ids.filter(String::isNotBlank).distinct()
        val now = System.currentTimeMillis()
        unique.filter { latestCache[it]?.let { cached -> now - cached.first < 60_000 } != true }.chunked(30).forEach { batch ->
            val results = (call("getMapLatestPosts", mapOf("userIds" to batch))["results"] as? List<Map<String, Any?>>).orEmpty()
            check(currentUserId == viewer && revision == fm.corus.android.domain.MapPostChanges.revisions.value)
            results.forEach { result ->
                val id = result["userId"] as? String ?: return@forEach
                if (result["status"] == "found" || result["status"] == "empty") {
                    val post = result["post"] as? Map<String, Any?>
                    val canonicalUser = result["user"] as? Map<String, Any?>
                    val value = post?.let { data -> CymbalPost.fromCloudData(if (canonicalUser != null) data + ("user" to (canonicalUser + ("id" to id))) else data) }
                    latestCache[id] = System.currentTimeMillis() to value
                }
            }
        }
        unique.mapNotNull { id -> latestCache[id]?.let { id to it.second } }.toMap()
    }
    @Suppress("UNCHECKED_CAST")
    suspend fun preparePreview(): MapPreviewUsage {
        val uid = auth.currentUser?.uid ?: error("Please sign in.")
        val data = db.collection("users_v2").document(uid).get(Source.SERVER).await().get("settings.mapPlaybackPreview") as? Map<*, *>
        fun ids(key: String) = (data?.get(key) as? List<*>)?.filterIsInstance<String>()?.filter(String::isNotBlank).orEmpty().toSet()
        check(auth.currentUser?.uid == uid)
        val usage = MapPreviewUsage(ids("listen") + preferences.getStringSet("$uid.listen", emptySet()).orEmpty(), ids("watch") + preferences.getStringSet("$uid.watch", emptySet()).orEmpty())
        db.collection("users_v2").document(uid).update(mapOf("settings.mapPlaybackPreview.listen" to FieldValue.arrayUnion(*usage.listen.toTypedArray()), "settings.mapPlaybackPreview.watch" to FieldValue.arrayUnion(*usage.watch.toTypedArray()))).await()
        return usage
    }
    fun record(mode: String, postId: String, usage: MapPreviewUsage): MapPreviewUsage {
        val uid = auth.currentUser?.uid ?: return usage
        if (usage.remaining(mode) == 0 || postId in usage.ids(mode)) return usage
        val next = usage.record(mode, postId)
        preferences.edit().putStringSet("$uid.$mode", next.ids(mode)).apply()
        db.collection("users_v2").document(uid).update("settings.mapPlaybackPreview.$mode", FieldValue.arrayUnion(postId))
        return next
    }
}
