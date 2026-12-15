package fm.corus.android.ui.screens.feed

import fm.corus.android.ui.components.rememberGuardedSheetState

import fm.corus.android.ui.components.CorusModalBottomSheet
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.domain.freshenIfSelf
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LikesBottomSheet(
    postId: String,
    onDismiss: () -> Unit,
    onNavigateToUser: (String) -> Unit = {},
) {
    val sheetState = rememberGuardedSheetState(skipPartiallyExpanded = false)

    CorusModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        CorusSystemBars()
        BackHandler { onDismiss() }
        LikesSheetContent(
            postId = postId,
            onDismiss = onDismiss,
            onNavigateToUser = onNavigateToUser,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LikesSheetContent(
    postId: String,
    viewModel: LikesViewModel = hiltViewModel(),
    onDismiss: () -> Unit = {},
    onNavigateToUser: (String) -> Unit = {},
) {
    val likers by viewModel.likers.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val followingIds by viewModel.followingIds.collectAsState()
    val followerIds by viewModel.followerIds.collectAsState()
    val currentUserProfile by viewModel.currentUserProfile.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(postId) {
        viewModel.loadLikers(postId)
    }

    val filteredLikers = if (searchQuery.isBlank()) likers else {
        val query = searchQuery.lowercase()
        likers.filter {
            it.username.lowercase().contains(query) ||
                    it.displayName.lowercase().contains(query)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 400.dp),
    ) {
        // Title
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.likes_title),
            style = CorusFont.screenTitle,
            color = CorusColors.Text,
            modifier = Modifier.padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        )

        if (likers.size >= 10) {
            CorusUserListSearchField(searchQuery) { searchQuery = it }
        }

        HorizontalDivider(color = CorusColors.Divider, thickness = 0.5.dp)

        // Single LazyColumn for all states. The bottom spacer guarantees the content
        // always overflows, which is required for ModalBottomSheet drag-to-expand to work.
        val listState = rememberLazyListState()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isLoading && likers.isEmpty()) {
                items(10) { CorusUserListSkeletonRow() }
            } else if (filteredLikers.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                        ) {
                            Icon(
                                Icons.Filled.Favorite,
                                contentDescription = null,
                                tint = CorusColors.Tertiary,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = if (searchQuery.isEmpty()) stringResource(fm.corus.android.localization.CorusStrings.likes_empty_no_likes) else stringResource(fm.corus.android.localization.CorusStrings.follow_list_no_results),
                                style = CorusFont.bodyMedium,
                                color = CorusColors.Secondary,
                            )
                        }
                    }
                }
            } else {
                items(filteredLikers, key = { it.id }) { rawUser ->
                    val isSelf = rawUser.id == viewModel.currentUserId
                    val user = freshenIfSelf(rawUser, currentUserProfile)
                    val isFollowing = followingIds.contains(user.id)
                    val isFollower = followerIds.contains(user.id)

                    CorusUserListRow(
                        user = user,
                        isFollowing = isFollowing,
                        isFollower = isFollower,
                        onUserTap = {
                            onNavigateToUser(user.id)
                            onDismiss()
                        },
                        onFollowTap = if (isSelf) null else ({ viewModel.toggleFollow(user.id) }),
                    )

                    if (user.id == filteredLikers.lastOrNull()?.id && searchQuery.isEmpty()) {
                        LaunchedEffect(user.id) {
                            viewModel.loadNextPageIfNeeded()
                        }
                    }
                }

                if (isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = CorusSpacing.md),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = CorusColors.Accent,
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
            }

            // Invisible spacer that forces content to always overflow the visible area.
            // Without this, drag-to-expand won't work when there are few items.
            item(key = "expand_spacer") {
                Spacer(modifier = Modifier.fillParentMaxHeight())
            }
        }
    }
}

@Composable
internal fun CorusUserListSearchField(query: String, onQueryChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        placeholder = { Text(stringResource(fm.corus.android.localization.CorusStrings.nav_search), style = CorusFont.body, color = CorusColors.Tertiary) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.nav_search), tint = CorusColors.Tertiary, modifier = Modifier.size(15.dp))
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.search_clear_aria), tint = CorusColors.Tertiary, modifier = Modifier.size(14.dp))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(CorusSpacing.cornerRadius),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = CorusColors.CardBackground,
            unfocusedContainerColor = CorusColors.CardBackground,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = CorusColors.Accent,
        ),
        textStyle = CorusFont.body.copy(color = CorusColors.Text),
    )
}

@Composable
internal fun CorusUserListRow(
    user: CymbalUser,
    isFollowing: Boolean,
    isFollower: Boolean,
    onUserTap: () -> Unit,
    onFollowTap: (() -> Unit)?,
    followPending: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
    avatarBadge: (@Composable BoxScope.() -> Unit)? = null,
    accessory: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUserTap)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            UserAvatarView(
                avatarURL = user.avatarThumbURL ?: user.avatarURL,
                displayName = user.displayName.ifBlank { user.username },
                size = CorusSpacing.avatarMedium + 8.dp,
            )
            avatarBadge?.invoke(this)
        }

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UsernameWithFlair(
                    username = user.username,
                    isVerified = user.isVerified,
                    isClubMember = user.isClubMember,
                    flairStyle = user.flairStyle,
                    isBot = user.isBot,
                )
            }
            if (user.displayName.isNotBlank()) {
                Text(
                    text = user.displayName,
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        accessory()

        if (onFollowTap != null) {
            Spacer(modifier = Modifier.width(CorusSpacing.sm))

            val buttonText = when {
                isFollowing -> stringResource(fm.corus.android.localization.CorusStrings.following_status)
                isFollower -> stringResource(fm.corus.android.localization.CorusStrings.activity_follow_back)
                else -> stringResource(fm.corus.android.localization.CorusStrings.follow_action)
            }

            Button(
                onClick = onFollowTap,
                enabled = !followPending,
                shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFollowing) CorusColors.Divider else CorusColors.Accent,
                    contentColor = if (isFollowing) CorusColors.Secondary else Color.White,
                ),
                contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                modifier = Modifier.height(32.dp),
            ) {
                Text(buttonText, style = CorusFont.buttonSmall)
            }
        }
    }
}

@Composable
internal fun CorusUserListSkeletonRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CorusSpacing.avatarMedium + 8.dp)
                .background(CorusColors.CardBackground, RoundedCornerShape(50)),
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column {
            Box(
                modifier = Modifier
                    .size(width = 100.dp, height = 12.dp)
                    .background(CorusColors.CardBackground, RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(width = 70.dp, height = 10.dp)
                    .background(CorusColors.CardBackground, RoundedCornerShape(4.dp)),
            )
        }
    }
}
