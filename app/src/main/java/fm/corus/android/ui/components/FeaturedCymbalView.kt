package fm.corus.android.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import fm.corus.android.R
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.DiscoIntensity
import fm.corus.android.data.model.RainIntensity
import fm.corus.android.data.model.SnowIntensity
import fm.corus.android.data.model.VinylStyle
import fm.corus.android.domain.HapticManager
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.LocalCorusDarkTheme

@Composable
internal fun featuredMusicBackdrop(blendsWithProfileHeader: Boolean): Brush {
    val top = CorusColors.FeaturedBackgroundTop
    val bottom = CorusColors.FeaturedBackgroundBottom
    val surface = CorusColors.Background
    return if (blendsWithProfileHeader && LocalCorusDarkTheme.current) {
        val softenedTop = lerp(surface, top, 0.75f)
        Brush.verticalGradient(
            0f to surface,
            0.28f to softenedTop,
            0.36f to softenedTop,
            1f to lerp(surface, bottom, 0.75f),
        )
    } else if (blendsWithProfileHeader) {
        Brush.verticalGradient(
            0f to surface,
            0.36f to lerp(surface, top, 0.55f),
            1f to lerp(surface, bottom, 0.55f),
        )
    } else {
        Brush.verticalGradient(0.36f to top, 1f to bottom)
    }
}

internal fun featuredVinylDrawable(style: VinylStyle): Int = when (style) {
    VinylStyle.BLACK -> R.drawable.vinyl_black
    VinylStyle.CLEAR -> R.drawable.vinyl_clear
    VinylStyle.RED_MATTE -> R.drawable.vinyl_red_matte
    VinylStyle.PURPLE -> R.drawable.vinyl_purple
    VinylStyle.WHITE -> R.drawable.vinyl_white
    VinylStyle.GOLD -> R.drawable.vinyl_gold
    VinylStyle.BLUE -> R.drawable.vinyl_blue
    VinylStyle.GREEN -> R.drawable.vinyl_green
    VinylStyle.PINK -> R.drawable.vinyl_pink
    VinylStyle.ORANGE -> R.drawable.vinyl_orange
    VinylStyle.YELLOW -> R.drawable.vinyl_yellow
    VinylStyle.PINK_MATTE -> R.drawable.vinyl_pink_matte
    VinylStyle.LIME -> R.drawable.vinyl_lime
    VinylStyle.PURPLE_TIE_DYE -> R.drawable.vinyl_purple_tie_dye
    VinylStyle.BLUE_TIE_DYE -> R.drawable.vinyl_blue_tie_dye
    VinylStyle.ORANGE_TIE_DYE -> R.drawable.vinyl_orange_tie_dye
    VinylStyle.ICY_BLUE -> R.drawable.vinyl_icy_blue
    VinylStyle.GALAXY -> R.drawable.vinyl_galaxy
    VinylStyle.PEACH -> R.drawable.vinyl_peach
    VinylStyle.LAVENDER -> R.drawable.vinyl_lavender
    VinylStyle.BLOOD_RED -> R.drawable.vinyl_blood_red
}

/**
 * Featured music post with vinyl overlay, matching iOS FeaturedCymbalView.
 */
@Composable
fun FeaturedCymbalView(
    post: CymbalPost,
    vinylStyle: VinylStyle,
    rainIntensity: RainIntensity = RainIntensity.OFF,
    snowIntensity: SnowIntensity = SnowIntensity.OFF,
    discoIntensity: DiscoIntensity = DiscoIntensity.OFF,
    likeCount: Int = post.likeCount,
    isLiked: Boolean = post.isLiked,
    onLikeTap: () -> Unit = {},
    onSpotifyTap: () -> Unit = {},
    musicService: fm.corus.android.data.model.MusicService = fm.corus.android.data.model.MusicService.SPOTIFY,
    onPostTap: () -> Unit = {},
    onPinMenu: (() -> Unit)? = null,
    pinned: Boolean = false,
    onArtReady: () -> Unit = {},
    staggerVinyl: Boolean = false,
    modifier: Modifier = Modifier,
    blendsWithProfileHeader: Boolean = false,
) {
    val qobuzSelected = rememberQobuzEnabled(!post.track.source.keepsOriginalService && musicService == fm.corus.android.data.model.MusicService.QOBUZ)
    val qobuzContext = androidx.compose.ui.platform.LocalContext.current
    val qobuzScope = rememberCoroutineScope()
    // Match iOS: when staggering, album art appears first, then vinyl fades in
    // ~5ms later with a 250ms easeIn. See FeaturedCymbalView.swift:236-247.
    var showVinyl by remember { mutableStateOf(!staggerVinyl) }
    val vinylAlpha by animateFloatAsState(
        targetValue = if (showVinyl) 1f else 0f,
        animationSpec = tween(durationMillis = 250, easing = EaseIn),
        label = "vinylAlpha",
    )
    LaunchedEffect(Unit) {
        if (staggerVinyl && !showVinyl) {
            delay(3)
            showVinyl = true
        }
    }

    // Double-tap-to-like heart animation state (matches PostCard & iOS FeaturedCymbalView)
    val scope = rememberCoroutineScope()
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    val haptics = LocalHapticManager.current

    val artXFrac = vinylStyle.artXFrac
    val artYFrac = vinylStyle.artYFrac
    val artSizeFrac = vinylStyle.artSizeFrac

    // Gradient wraps entire featured area (vinyl + title row), matching iOS .background(LinearGradient)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(featuredMusicBackdrop(blendsWithProfileHeader))
            .pointerInput(post.id, isLiked) {
                detectTapGestures(
                    onLongPress = onPinMenu?.let { open -> { _ -> open() } },
                    onTap = { onPostTap() },
                    onDoubleTap = {
                        // Mirrors iOS FeaturedCymbalView.doubleTapLike haptic.
                        haptics.impact(HapticManager.ImpactStyle.MEDIUM)
                        if (!isLiked) onLikeTap()
                        showDoubleTapHeart = true
                        scope.launch {
                            heartScale.snapTo(0f)
                            heartAlpha.snapTo(1f)
                            heartScale.animateTo(1f, animationSpec = tween(300))
                            delay(400)
                            heartAlpha.animateTo(0f, animationSpec = tween(300))
                            showDoubleTapHeart = false
                        }
                    },
                )
            },
    ) {
        val w = maxWidth
        val h = w * vinylStyle.canvasRatio
        val artworkInset = if (blendsWithProfileHeader) CorusSpacing.md else 0.dp

        // Vinyl + album art composite
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(h - artworkInset)
                .clipToBounds(),
        ) {
            Box(
                modifier = Modifier
                    .offset(y = -artworkInset)
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .size(w, h),
            ) {
                // Shadow
                Image(
                    painter = painterResource(R.drawable.featured_shadow),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds,
                )

                // Vinyl record
                Image(
                    painter = painterResource(featuredVinylDrawable(vinylStyle)),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(vinylAlpha),
                    contentScale = ContentScale.FillBounds,
                )

                // Album art on label (circular)
                val artUrl = post.displayImageLargeURL ?: post.displayImageURL
                if (artUrl != null) {
                    // Disable crossfade so returning to the profile (back-nav)
                    // doesn't replay a fade-in when Coil serves from disk cache at
                    // a fresh size — the featured view should restore instantly.
                    val ctx = LocalContext.current
                    val artRequest = remember(artUrl) {
                        ImageRequest.Builder(ctx)
                            .data(artUrl)
                            .crossfade(false)
                            .build()
                    }
                    AsyncImage(
                        model = artRequest,
                        contentDescription = null,
                        modifier = Modifier
                            .offset(
                                x = w * vinylStyle.labelXFrac,
                                y = h * vinylStyle.labelYFrac,
                            )
                            .size(
                                width = w * vinylStyle.labelWFrac,
                                height = h * vinylStyle.labelHFrac,
                            )
                            .clip(CircleShape)
                            .alpha(vinylAlpha),
                        contentScale = ContentScale.Crop,
                    )

                    // Big album art
                    AsyncImage(
                        model = artRequest,
                        contentDescription = null,
                        modifier = Modifier
                            .offset(x = w * artXFrac, y = h * artYFrac)
                            .size(w * artSizeFrac),
                        contentScale = ContentScale.Crop,
                        onSuccess = { onArtReady() },
                    )
                    if (pinned) {
                        Icon(Icons.Filled.PushPin, "Pinned song", tint = Color.White,
                            modifier = Modifier.offset(x = w * (artXFrac + artSizeFrac) - 38.dp, y = h * artYFrac + 8.dp)
                                .size(30.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(6.dp))
                    }
                }
            }

            val effectOverlay = Modifier.matchParentSize().then(
                if (blendsWithProfileHeader) Modifier
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val mask = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.White),
                            endY = CorusSpacing.xl.toPx(),
                        )
                        onDrawWithContent {
                            drawContent()
                            drawRect(mask, blendMode = BlendMode.DstIn)
                        }
                    }
                else Modifier,
            )
            if (rainIntensity != RainIntensity.OFF) {
                if (!blendsWithProfileHeader) {
                    Box(
                        modifier = Modifier.matchParentSize()
                            .background(Color.Black.copy(alpha = if (rainIntensity == RainIntensity.HEAVY) 0.15f else 0.10f)),
                    )
                }
                RainEffectView(intensity = rainIntensity, modifier = effectOverlay)
            }
            if (snowIntensity != SnowIntensity.OFF) {
                if (!blendsWithProfileHeader) {
                    Box(modifier = Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.06f)))
                }
                SnowEffectView(intensity = snowIntensity, modifier = effectOverlay)
            }
            if (discoIntensity != DiscoIntensity.OFF) {
                if (!blendsWithProfileHeader) {
                    DiscoScrim(intensity = discoIntensity, modifier = Modifier.matchParentSize())
                }
                DiscoEffectView(intensity = discoIntensity, modifier = effectOverlay)
            }

            // Double-tap-to-like heart overlay
            if (showDoubleTapHeart) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(80.dp)
                        .scale(heartScale.value)
                        .alpha(heartAlpha.value),
                )
            }
        }

        // Track info + engagement row — overlaid at the bottom of the gradient
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.displayTitle,
                    style = CorusFont.songTitle,
                    color = CorusColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = post.displaySubtitle,
                    style = CorusFont.artistName,
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(CorusSpacing.md))

            // Like button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable(onClick = onLikeTap),
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.comment_like_action),
                    tint = if (isLiked) CorusColors.Like else CorusColors.Secondary,
                    modifier = Modifier.size(20.dp),
                )
                if (likeCount > 0) {
                    Spacer(modifier = Modifier.width(CorusSpacing.xs))
                    Text(
                        text = likeCount.toString(),
                        style = CorusFont.captionMedium,
                        color = if (isLiked) CorusColors.Like else CorusColors.Secondary,
                    )
                }
            }

            Spacer(modifier = Modifier.width(CorusSpacing.md))

            // Spotify / SoundCloud / Apple Music button — non-Spotify
            // sources lock to their own brand glyph regardless of viewer
            // preference (matches PostCard / MiniPlayerBar).
            val isSoundCloud = post.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD
            val isBandcamp = post.track.source == fm.corus.android.data.model.TrackSource.BANDCAMP
            val isAppleMusic = post.track.source == fm.corus.android.data.model.TrackSource.APPLEMUSIC
            if (qobuzSelected) {
                Image(painter = painterResource(R.drawable.qobuz_logo), colorFilter = qobuzWordmarkColorFilter(), contentDescription = "Open in Qobuz",
                    modifier = Modifier.size(28.dp).clickable {
                        fm.corus.android.domain.MusicServiceLinkOut.openQobuz(qobuzContext, qobuzScope, post.track)
                    }, contentScale = ContentScale.Fit)
            } else if (isSoundCloud) {
                SoundCloudAdaptiveLogo(
                    modifier = Modifier
                        .size(21.dp)
                        .clickable(onClick = onSpotifyTap),
                    size = 21.dp,
                )
            } else if (isBandcamp) {
                BandcampLogo(
                    size = 21.dp,
                    modifier = Modifier.clickable(onClick = onSpotifyTap),
                )
            } else {
                // Glyph reflects the service the tap opens. Apple-only tracks
                // aren't on Spotify, so a Spotify viewer is routed to Apple
                // Music — show that. TIDAL/Deezer viewers keep their own glyph.
                // Mirrors iOS.
                val displayedService = if (musicService == fm.corus.android.data.model.MusicService.QOBUZ) {
                    if (isAppleMusic) fm.corus.android.data.model.MusicService.APPLE_MUSIC else fm.corus.android.data.model.MusicService.SPOTIFY
                } else if (isAppleMusic && musicService == fm.corus.android.data.model.MusicService.SPOTIFY) {
                    fm.corus.android.domain.SongPlayRouting.displayedLinkOutService(
                        post.track.source,
                        musicService,
                        knownNotOnSpotify = post.track.notOnSpotify,
                    )
                } else {
                    musicService
                }
                Image(
                    painter = painterResource(fm.corus.android.domain.MusicServiceLinkOut.logoRes(displayedService)),
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.featured_cd_play_spotify),
                    modifier = Modifier
                        .size(21.dp)
                        .clickable(onClick = onSpotifyTap),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}
