package fm.corus.android.ui.screens.messaging

import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import fm.corus.android.data.model.MessageLinkPreview
import fm.corus.android.data.model.liveRoomInviteToken
import fm.corus.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import fm.corus.android.localization.CorusStrings
import java.text.DateFormat
import java.util.Date
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing

@Composable
fun MessageLinkPreviewCard(
    threadId: String,
    messageId: String,
    preview: MessageLinkPreview?,
    isFromCurrentUser: Boolean,
    hero: Boolean,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    onOpenSetlist: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    if (hero && preview == null) {
        HeroLinkPreviewSkeleton(isFromCurrentUser = isFromCurrentUser, modifier = modifier)
        return
    }
    val resolved = preview ?: return
    val open = onOpen ?: {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(resolved.openUrl)))
        }
        Unit
    }
    if (resolved.kind == "liveRoom" && onOpen != null) {
        LiveRoomMessageCard(threadId, messageId, resolved, isFromCurrentUser, modifier, onOpen, onOpenSetlist)
    } else if (hero) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CorusSpacing.cornerRadiusMedium))
                .clickable(onClick = open)
                .background(
                    if (isFromCurrentUser) CorusColors.Accent
                    else CorusColors.CardBackground
                ),
        ) {
            HeroMedia(preview)
            CaptionBar(preview, isFromCurrentUser)
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = open)
                .background(
                    if (isFromCurrentUser) Color.White.copy(alpha = 0.14f)
                    else CorusColors.Text.copy(alpha = 0.05f)
                )
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                preview.title?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = CorusFont.bodyMedium,
                        color = if (isFromCurrentUser) Color.White else CorusColors.Text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                preview.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = CorusFont.caption,
                        color = if (isFromCurrentUser) Color.White.copy(alpha = 0.8f) else CorusColors.Secondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = compactFooter(preview),
                    style = CorusFont.caption,
                    color = if (isFromCurrentUser) Color.White.copy(alpha = 0.7f) else CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val thumb = preview.imageURL
            if (!thumb.isNullOrBlank()) {
                ShimmerAsyncImage(
                    model = thumb,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            } else if (preview.kind == "file" || preview.kind == "audio") {
                Box(
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isFromCurrentUser) Color.White.copy(alpha = 0.18f)
                            else CorusColors.Text.copy(alpha = 0.08f)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (preview.kind == "audio") Icons.Filled.MusicNote else Icons.Filled.InsertDriveFile,
                        contentDescription = null,
                        tint = if (isFromCurrentUser) Color.White else CorusColors.Secondary,
                    )
                }
            }
        }
    }
}

private data class RoomCard(
    val id: String,
    val title: String,
    val status: String,
    val avatars: List<String>,
    val track: Track?,
    val setlistAvailable: Boolean,
    val isPrivate: Boolean,
) {
    data class Track(val title: String, val artist: String, val artwork: String?)
}

private fun decodeRoomCard(data: JSONObject): RoomCard? {
    if (!data.optBoolean("roomCard")) return null
    val avatars = data.getJSONArray("avatars")
    return RoomCard(
        id = data.getString("roomId"),
        title = data.getString("title"),
        status = data.getString("status"),
        avatars = List(avatars.length()) { avatars.getString(it) },
        track = data.optJSONObject("track")?.let {
            RoomCard.Track(it.getString("title"), it.getString("artist"),
                it.optString("artwork").takeIf(String::isNotBlank))
        },
        isPrivate = data.optBoolean("isPrivate"),
        setlistAvailable = data.optBoolean("setlistAvailable"),
    )
}

private suspend fun fetchRoomCard(token: String): RoomCard? = withContext(Dispatchers.IO) {
    val project = FirebaseApp.getInstance().options.projectId ?: return@withContext null
    val key = if (token.length == 8) "code" else "id"
    val endpoint = URI("https://us-central1-$project.cloudfunctions.net/publicCorusLiveRoom?view=message&$key=$token")
    runCatching {
        val connection = endpoint.toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            if (connection.responseCode != 200) return@runCatching null
            val data = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            decodeRoomCard(data)
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

@Composable
private fun LiveRoomMessageCard(
    threadId: String,
    messageId: String,
    preview: MessageLinkPreview,
    mine: Boolean,
    modifier: Modifier,
    onJoin: () -> Unit,
    onOpenSetlist: ((String) -> Unit)?,
) {
    val token = preview.canonicalUrl?.let(::liveRoomInviteToken) ?: liveRoomInviteToken(preview.url)
    var room by remember(threadId, messageId, token) { mutableStateOf<RoomCard?>(null) }
    LaunchedEffect(threadId, messageId, token) {
        if (token == null) return@LaunchedEffect
        while (true) {
            room = try {
                val result = FirebaseFunctions.getInstance().getHttpsCallable("liveMessageRoomCard").call(
                    mapOf("clientPlatform" to "android",
                        "threadId" to threadId, "messageId" to messageId, "url" to preview.url)
                ).await()
                decodeRoomCard(JSONObject(result.getData() as Map<*, *>)) ?: run {
                    room = null
                    return@LaunchedEffect
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fetchRoomCard(token)
            }
            if (room?.status == "ended") return@LaunchedEffect
            delay(45_000)
        }
    }

    val snapshot = room
    val ended = snapshot?.status == "ended"
    val playing = snapshot?.status == "playing"
    val title = snapshot?.title?.takeIf(String::isNotBlank)
        ?: preview.title?.takeIf(String::isNotBlank) ?: "Corus Live"
    val track = snapshot?.track
    val artwork = track?.artwork ?: preview.imageURL.takeIf { snapshot == null || ended }
    val action = when {
        !ended -> stringResource(R.string.live_join_room)
        snapshot?.setlistAvailable == true && onOpenSetlist != null -> stringResource(CorusStrings.corus_live_view_setlist)
        else -> null
    }
    val shape = RoundedCornerShape(16.dp)
    val tile = CorusColors.Background.copy(alpha = 0.74f)
    val panel = if (mine) CorusColors.Accent.copy(alpha = 0.16f) else CorusColors.CardBackground

    Column(
        modifier = modifier.fillMaxWidth().clip(shape).background(panel).then(
            if (action != null) Modifier.clickable {
                if (ended && snapshot != null) onOpenSetlist?.invoke(snapshot.id) else onJoin()
            } else Modifier
        ).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            snapshot?.avatars?.take(4)?.takeIf { it.isNotEmpty() }?.let { avatars ->
                Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                    avatars.forEach { avatar ->
                        ShimmerAsyncImage(
                            model = avatar, contentDescription = null,
                            modifier = Modifier.size(if (avatars.size == 1) 40.dp else 34.dp)
                                .clip(CircleShape).border(2.dp, CorusColors.Accent, CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                if (playing || ended || snapshot?.isPrivate == true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (playing) Box(Modifier.size(5.dp).clip(CircleShape).background(CorusColors.Error))
                        Text(
                            listOfNotNull(
                                if (playing) stringResource(CorusStrings.live_story_avatar_badge)
                                else if (ended) stringResource(CorusStrings.corus_live_live_room_ended) else null,
                                if (snapshot?.isPrivate == true) stringResource(CorusStrings.live_private_room) else null,
                            ).joinToString(" · "),
                            style = CorusFont.caption,
                            color = if (playing) CorusColors.Error else CorusColors.Secondary,
                        )
                    }
                }
                Text(title, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (track != null || artwork != null) {
            Row(
                modifier = Modifier.fillMaxWidth().background(tile, RoundedCornerShape(10.dp)).padding(7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (artwork != null) ShimmerAsyncImage(
                    model = artwork, contentDescription = null,
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop,
                )
                if (track != null) Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(if (ended) CorusStrings.corus_live_live_setlist else CorusStrings.live_story_currently_playing),
                        style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.title, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (action != null) {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp)
                    .background(tile, RoundedCornerShape(9.dp)).padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(action, style = CorusFont.bodyMedium, color = CorusColors.Text, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = CorusColors.Text)
            }
        }
    }
}

@Composable
private fun HeroMedia(preview: MessageLinkPreview) {
    if (preview.kind == "liveRoom" && preview.imageURL.isNullOrBlank()) return

    val artwork = preview.setlistArtworkURLs
    if (preview.kind == "liveSetlist" && artwork.size > 1) {
        val columns = if (artwork.size == 3) 3 else 2
        val rows = artwork.chunked(columns)
        Column(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            rows.forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                    row.forEach { url ->
                        ShimmerAsyncImage(
                            model = url,
                            contentDescription = null,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
            }
        }
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (preview.imageURL.isNullOrBlank()) 72.dp else 160.dp)
            .background(Color.Black.copy(alpha = 0.25f)),
        contentAlignment = Alignment.Center,
    ) {
        preview.imageURL?.takeIf { it.isNotBlank() }?.let { url ->
            ShimmerAsyncImage(
                model = url,
                contentDescription = preview.title,
                modifier = Modifier.fillMaxWidth().height(160.dp),
                contentScale = ContentScale.Crop,
            )
        }
        if (preview.showsPlayBadge) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
    }
}

@Composable
private fun CaptionBar(preview: MessageLinkPreview, isFromCurrentUser: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isFromCurrentUser) CorusColors.Accent else CorusColors.CardBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        (preview.title?.takeIf { it.isNotBlank() } ?: "Corus Live".takeIf { preview.kind == "liveRoom" })?.let {
            Text(
                text = it,
                style = CorusFont.bodyMedium,
                color = if (isFromCurrentUser) Color.White else CorusColors.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val footer = if (preview.kind == "liveSetlist") {
            val locale = LocalConfiguration.current.locales[0]
            val creator = preview.setlistCreator?.let {
                stringResource(CorusStrings.live_room_created_by, "@${it.trimStart('@')}")
            }
            val date = preview.setlistEndedAt?.let {
                DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(it))
            }
            listOfNotNull(creator, date).joinToString(" · ")
        } else {
            val site = preview.siteName?.takeIf { it.isNotBlank() }
            if (preview.kind == "liveRoom") stringResource(fm.corus.android.R.string.live_join_room)
            else if (site != null) "$site  ${preview.displayDomain}" else preview.displayDomain
        }
        if (footer.isNotEmpty()) {
            Text(
                text = footer,
                style = CorusFont.caption,
                color = if (isFromCurrentUser) Color.White.copy(alpha = 0.8f) else CorusColors.Secondary,
                maxLines = if (preview.kind == "liveSetlist") 2 else 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun compactFooter(preview: MessageLinkPreview): String {
    if (preview.kind == "file" || preview.kind == "audio") {
        return preview.fileName?.takeIf { it.isNotBlank() } ?: preview.displayDomain
    }
    val site = preview.siteName?.takeIf { it.isNotBlank() }
    return if (site != null) "$site · ${preview.displayDomain}" else preview.displayDomain
}

@Composable
private fun HeroLinkPreviewSkeleton(
    isFromCurrentUser: Boolean,
    modifier: Modifier = Modifier,
) {
    val fill = if (isFromCurrentUser) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CorusSpacing.cornerRadiusMedium))
            .background(if (isFromCurrentUser) CorusColors.Accent else CorusColors.CardBackground),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .background(fill),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.8f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(fill),
            )
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth(0.35f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(fill.copy(alpha = fill.alpha * 0.7f)),
            )
        }
    }
}
