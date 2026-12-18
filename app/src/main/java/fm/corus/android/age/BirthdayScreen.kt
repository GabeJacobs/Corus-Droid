package fm.corus.android.age

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fm.corus.android.R
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import java.time.DateTimeException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal enum class BirthdayResult { Invalid, Underage, Eligible }

internal fun checkBirthday(year: Int, month: Int, day: Int, today: LocalDate): BirthdayResult {
    val date = try { LocalDate.of(year, month, day) } catch (_: DateTimeException) {
        return BirthdayResult.Invalid
    }
    return when {
        year < 1900 || date > today -> BirthdayResult.Invalid
        date > today.minusYears(13) -> BirthdayResult.Underage
        else -> BirthdayResult.Eligible
    }
}

/** The same layout drives the hint, visual separators and interpretation of the digits. */
internal class BirthdayFormat(private val order: List<Char>) : VisualTransformation {
    val hint = order.joinToString("/") { when (it) {
        'y' -> "YYYY"
        'M' -> "MM"
        else -> "DD"
    } }
    private val starts = order.runningFold(0) { offset, part -> offset + if (part == 'y') 4 else 2 }
    private val separators = starts.slice(1..2)

    // Digit boundaries map to the far side of an automatic slash. Both sides
    // of a slash map back to the same digit boundary for taps and deletion.
    override fun filter(text: AnnotatedString): TransformedText {
        val shown = buildString {
            text.text.forEachIndexed { index, digit ->
                append(digit)
                if (index + 1 in separators) append('/')
            }
        }
        return TransformedText(AnnotatedString(shown), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) =
                offset + separators.count { it <= offset }

            override fun transformedToOriginal(offset: Int) =
                offset - shown.take(offset).count { it == '/' }
        })
    }

    fun normalize(edit: TextFieldValue): TextFieldValue? {
        val input = edit.text
        if (input.length <= 8 && input.all(Char::isDigit)) return edit
        if (input.length != hint.length || input[separators[0]] != '/' ||
            input[separators[1] + 1] != '/') return null
        val digits = input.replace("/", "")
        if (digits.length != 8 || !digits.all(Char::isDigit)) return null
        return TextFieldValue(digits, TextRange(digits.length))
    }

    fun check(digits: String, today: LocalDate): BirthdayResult {
        val date = parse(digits) ?: return BirthdayResult.Invalid
        return checkBirthday(date.year, date.monthValue, date.dayOfMonth, today)
    }

    fun parse(digits: String): LocalDate? {
        if (digits.length != 8 || !digits.all(Char::isDigit)) return null
        fun part(key: Char, size: Int): Int {
            val start = starts[order.indexOf(key)]
            return digits.substring(start, start + size).toInt()
        }
        return try {
            LocalDate.of(part('y', 4), part('M', 2), part('d', 2))
        } catch (_: DateTimeException) {
            null
        }
    }
}

@Composable
internal fun BirthdayScreen(back: () -> Unit, submit: (BirthdayResult) -> Unit) {
    BackHandler(onBack = back)
    val context = LocalContext.current
    val order = remember(context) { DateFormat.getDateFormatOrder(context).toList() }
    val format = remember(order) { BirthdayFormat(order) }
    val label = order.map {
        stringResource(when (it) {
            'y' -> R.string.birthday_year
            'M' -> R.string.birthday_month
            else -> R.string.birthday_day
        })
    }.joinToString(", ")
    // Never save a birthday in instance state. Slashes exist only in the display layer.
    var field by remember(format) { mutableStateOf(TextFieldValue()) }
    val ready = field.text.length == 8
    val result = if (ready) format.check(field.text, LocalDate.now()) else null
    val invalid = result == BirthdayResult.Invalid
    var active by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var pending by remember(format) { mutableStateOf<LocalDate?>(null) }
    fun continueSignup() {
        if (result == null || invalid) return
        focusManager.clearFocus(force = true)
        if (result == BirthdayResult.Underage) {
            pending = format.parse(field.text)
        } else {
            submit(result)
        }
    }
    pending?.let { date ->
        val locale = context.resources.configuration.locales[0]
        val displayDate = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
        fun edit() {
            pending = null
            focusRequester.requestFocus()
        }
        AlertDialog(
            onDismissRequest = { edit() },
            containerColor = CorusColors.CardBackground,
            title = {
                Text(stringResource(R.string.birthday_review, displayDate),
                    style = CorusFont.custom(800, 21), color = CorusColors.Text)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pending == null) return@TextButton
                    pending = null
                    submit(checkBirthday(date.year, date.monthValue, date.dayOfMonth, LocalDate.now()))
                }) {
                    Text(stringResource(R.string.common_confirm), color = CorusColors.Accent,
                        style = CorusFont.custom(800, 16))
                }
            },
            dismissButton = {
                TextButton(onClick = { edit() }) {
                    Text(stringResource(R.string.birthday_edit), color = CorusColors.Text, style = CorusFont.body)
                }
            },
        )
    }
    Column(Modifier.fillMaxSize().background(CorusColors.Background).safeDrawingPadding().imePadding()) {
        IconButton(back, Modifier.padding(start = 8.dp, top = 8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back), tint = CorusColors.Text)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(76.dp).background(CorusColors.Accent.copy(alpha = .13f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Cake, null, tint = CorusColors.Accent, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text(stringResource(R.string.birthday_title), style = CorusFont.custom(900, 28),
                color = CorusColors.Text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.birthday_info), style = CorusFont.body,
                color = CorusColors.Secondary, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 290.dp))
            Spacer(Modifier.height(32.dp))
            val shape = RoundedCornerShape(16.dp)
            val style = CorusFont.custom(800, 22).copy(textAlign = TextAlign.Center)
            val outline = when {
                invalid -> CorusColors.Error
                active -> CorusColors.Accent
                else -> Color.Transparent
            }
            BasicTextField(
                value = field,
                onValueChange = { edit -> format.normalize(edit)?.let { field = it } },
                visualTransformation = format,
                modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { active = it.isFocused }
                    .semantics { contentDescription = label }
                    .background(CorusColors.CardBackground, shape)
                    .border(1.5.dp, outline, shape),
                singleLine = true,
                textStyle = style.copy(
                    color = CorusColors.Text,
                    textAlign = if (field.text.isEmpty()) TextAlign.Start else TextAlign.Center,
                ),
                cursorBrush = SolidColor(CorusColors.Accent),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (ready && !invalid) continueSignup() else defaultKeyboardAction(ImeAction.Done)
                }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(12.dp),
                        contentAlignment = Alignment.Center) {
                        // Center the hint and editor together so the empty caret
                        // starts just before the first localized date component.
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (field.text.isEmpty()) {
                                Text(format.hint, style = style, color = CorusColors.Secondary,
                                    modifier = Modifier.padding(horizontal = 3.dp))
                            }
                            inner()
                        }
                    }
                },
            )
            Box(Modifier.heightIn(min = 44.dp), contentAlignment = Alignment.Center) {
                if (invalid) Text(stringResource(R.string.birthday_invalid), color = CorusColors.Error, style = CorusFont.body)
            }
        }
        Button(onClick = { continueSignup() }, enabled = ready && !invalid,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp).fillMaxWidth().heightIn(min = 54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent,
                disabledContainerColor = CorusColors.Accent.copy(alpha = .4f))) {
            Text(stringResource(R.string.onboarding_cta_continue), style = CorusFont.button, color = Color.White)
        }
    }
}

private enum class SignupPage { SignIn, Birthday, Profile, Blocked }

@Composable
internal fun BirthdayStep(
    required: Boolean,
    uid: String?,
    onBack: () -> Unit,
    onShown: () -> Unit,
    signingIn: Boolean = false,
    signIn: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("corus_signup_gate", 0) }
    val key = "retry_after_$uid"
    var blocked by remember(uid) { mutableStateOf(prefs.getLong(key, 0) > System.currentTimeMillis()) }
    var passed by androidx.compose.runtime.saveable.rememberSaveable(uid) { mutableStateOf(false) }
    // Keep SignedOut and SigningIn on one page so the provider form stays mounted.
    val page = when {
        signingIn -> SignupPage.SignIn
        blocked -> SignupPage.Blocked
        !required || passed -> SignupPage.Profile
        else -> SignupPage.Birthday
    }
    AnimatedContent(
        targetState = page,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            val forward = targetState != SignupPage.SignIn
            val enter = slideInHorizontally(tween(400)) { if (forward) it else -it / 3 }
            val exit = slideOutHorizontally(tween(400)) { if (forward) -it / 3 else it }
            (enter togetherWith exit).apply {
                // On pop the outgoing screen slides off above the returning page.
                targetContentZIndex = if (forward) 1f else -1f
            }
        },
        label = "signupPage",
    ) { destination ->
        when (destination) {
            SignupPage.SignIn -> signIn()
            SignupPage.Blocked -> {
                BackHandler(onBack = onBack)
                AgeGateScreen(onBack)
            }
            SignupPage.Profile -> content()
            SignupPage.Birthday -> {
                LaunchedEffect(Unit) { onShown() }
                BirthdayScreen(onBack) { result ->
                    // The outgoing page remains composed for the duration of the slide.
                    if (page != SignupPage.Birthday) return@BirthdayScreen
                    if (result == BirthdayResult.Underage) {
                        // Prevent immediate re-entry with a different date. Store only the retry deadline.
                        prefs.edit().putLong(key, System.currentTimeMillis() + 86_400_000L).apply()
                        blocked = true
                    } else if (result == BirthdayResult.Eligible) {
                        passed = true
                    }
                }
            }
        }
    }
}
