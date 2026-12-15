package fm.corus.android.ui.screens.live

import android.content.ActivityNotFoundException
import android.net.Uri
import android.text.SpannableString
import android.text.style.URLSpan
import android.text.util.Linkify
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.text.util.LinkifyCompat
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.localization.CorusStrings
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.ui.screens.feed.CorusUserListRow
import fm.corus.android.ui.components.dismissKeyboardOnDownwardDrag
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LiveRoomInfoSheet(
    initialTitle: String,
    initialDescription: String,
    fallbackTitle: String,
    editable: Boolean,
    onDismiss: () -> Unit,
    hostContent: (@Composable () -> Unit)? = null,
    imageURL: String? = null,
    onSave: suspend (String, String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var description by rememberSaveable { mutableStateOf(initialDescription) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<Int?>(null) }
    var discard by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardVisible = WindowInsets.isImeVisible
    val normalizedTitle = title.trim().replace(Regex("[\\s\\p{Z}]+"), " ")
    val normalizedDescription = description.trim()
    val changed = normalizedTitle != initialTitle || normalizedDescription != initialDescription
    val close = {
        if (!saving) {
            focus.clearFocus()
            keyboard?.hide()
            if (!editable || !keyboardVisible) {
                if (editable && changed) discard = true else onDismiss()
            }
        }
    }
    LiveSheet(
        initialTitle.trim().ifEmpty { stringResource(R.string.live_room_info) }, close, large = true,
        // Open expanded so listeners can see the room details immediately.
        startsHalfExpanded = false,
        compactTitleSpacing = true,
        // Only the editor needs keyboard-first dismissal.
        dismissKeyboardFromHeader = editable, dismissEnabled = !saving,
        // A listener has no draft to protect; an underlying chat IME must not
        // block Material's outside-tap/back/swipe dismissal of room details.
        allowSwipeDismiss = !editable || (!keyboardVisible && !changed),
    ) {
        // The modal sheet has its own focus owner; use the field's owner here.
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        Column(Modifier.fillMaxSize().imePadding().dismissKeyboardOnDownwardDrag()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (editable) {
                    val nameLabel = stringResource(R.string.live_room_info_name)
                    val descriptionLabel = stringResource(R.string.live_room_info_description)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveText(nameLabel, CorusFont.usernameLarge)
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = limitLiveCharacters(it, LIVE_ROOM_TITLE_LIMIT); saveError = null },
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = nameLabel },
                            placeholder = { LiveText(stringResource(R.string.live_room_info_name_placeholder), color = CorusColors.Secondary) },
                            supportingText = { LiveText("${liveCharacterCount(title)} / $LIVE_ROOM_TITLE_LIMIT", CorusFont.caption, CorusColors.Secondary) },
                            shape = RoundedCornerShape(14.dp),
                            textStyle = CorusFont.body, singleLine = true, enabled = !saving,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                focus.clearFocus()
                                keyboard?.hide()
                            }),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveText(descriptionLabel, CorusFont.usernameLarge)
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = limitLiveCharacters(it, 500); saveError = null },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp).semantics { contentDescription = descriptionLabel },
                            placeholder = { LiveText(stringResource(R.string.live_room_info_description_placeholder), color = CorusColors.Secondary) },
                            supportingText = { LiveText("${liveCharacterCount(description)} / 500", CorusFont.caption, CorusColors.Secondary) },
                            shape = RoundedCornerShape(14.dp),
                            textStyle = CorusFont.body, minLines = 5, enabled = !saving,
                        )
                    }
                } else {
                    if (imageURL != null) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ShimmerAsyncImage(
                                model = imageURL,
                                contentDescription = null,
                                modifier = Modifier.size(96.dp),
                                shape = CircleShape,
                            )
                        }
                    }
                    hostContent?.invoke()
                    LiveText(stringResource(R.string.live_room_info_description), CorusFont.caption, CorusColors.Secondary)
                    SelectionContainer {
                        Text(
                            text = rememberLiveLinkedDescription(
                                initialDescription.ifBlank { stringResource(R.string.live_room_info_empty) },
                            ),
                            style = CorusFont.body,
                            color = CorusColors.Text,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (editable) {
                saveError?.let { LiveText(stringResource(it), CorusFont.caption, CorusColors.Secondary) }
                Spacer(Modifier.height(12.dp))
                val actionLabel = when {
                    saving -> R.string.live_room_info_saving
                    changed -> R.string.live_room_info_save
                    else -> R.string.corus_live_done
                }
                LivePrimary(stringResource(actionLabel), !saving) {
                    focus.clearFocus()
                    keyboard?.hide()
                    if (!changed) {
                        onDismiss()
                        return@LivePrimary
                    }
                    saving = true
                    saveError = null
                    scope.launch {
                        try {
                            onSave(normalizedTitle, normalizedDescription)
                            onDismiss()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            saveError = if (error.isLiveRoomNameRejected()) CorusStrings.corus_live_room_name_rejected
                            else R.string.edit_profile_save_error
                        } finally { saving = false }
                    }
                }
            }
        }
    }
    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { LiveText(stringResource(R.string.live_room_info_discard_question), CorusFont.username) },
        confirmButton = { TextButton(onClick = { discard = false; onDismiss() }) { LiveText(stringResource(R.string.live_room_info_discard)) } },
        dismissButton = { TextButton(onClick = { discard = false }) { LiveText(stringResource(R.string.live_room_info_keep_editing)) } },
    )
}

@Composable
internal fun rememberLiveLinkedDescription(description: String): AnnotatedString {
    val context = LocalContext.current
    val accent = CorusColors.Accent
    return remember(description, context, accent) {
        val links = SpannableString(description)
        LinkifyCompat.addLinks(links, Linkify.WEB_URLS)
        buildAnnotatedString {
            append(description)
            links.getSpans(0, links.length, URLSpan::class.java).forEach { span ->
                val start = links.getSpanStart(span)
                val end = links.getSpanEnd(span)
                val text = description.substring(start, end)
                val url = if (text.contains("://")) span.url else "https://$text"
                val uri = Uri.parse(url)
                if ((uri.scheme == "https" || uri.scheme == "http") && !uri.host.isNullOrBlank()) {
                    addLink(
                        LinkAnnotation.Url(
                            url,
                            TextLinkStyles(style = SpanStyle(color = accent, textDecoration = TextDecoration.Underline)),
                        ) {
                            try {
                                CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
                            } catch (_: ActivityNotFoundException) {
                                // The device has no browser to handle this link.
                            }
                        },
                        start,
                        end,
                    )
                }
            }
        }
    }
}

private fun liveCharacterCount(value: String): Int {
    val iterator = android.icu.text.BreakIterator.getCharacterInstance()
    iterator.setText(value)
    var count = 0
    while (iterator.next() != android.icu.text.BreakIterator.DONE) count++
    return count
}

@Composable
internal fun LiveRoomInfoHost(host: LivePerson, profile: CymbalUser?, label: String = stringResource(R.string.live_host), showDivider: Boolean = true, onProfile: () -> Unit) {
    Column {
        LiveText(label, CorusFont.caption, CorusColors.Secondary)
        CorusUserListRow(
            user = profile ?: CymbalUser(host.uid, host.username.removePrefix("@"), "", avatarURL = host.avatar),
            isFollowing = false,
            isFollower = false,
            onUserTap = onProfile,
            onFollowTap = null,
            contentPadding = PaddingValues(vertical = 8.dp),
        )
        if (showDivider) HorizontalDivider(color = CorusColors.Divider)
    }
}
