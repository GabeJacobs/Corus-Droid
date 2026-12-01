package fm.corus.android.ui.screens.live

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight

internal fun liveNoticeText(notice: String, handle: String?, allHandles: Boolean): AnnotatedString =
    buildAnnotatedString {
        append(notice)
        if (allHandles) {
            Regex("@[\\p{L}\\p{N}_.]+").findAll(notice).forEach { match ->
                addStyle(SpanStyle(fontWeight = FontWeight.ExtraBold), match.range.first, match.range.last + 1)
            }
        } else if (handle != null) {
            val start = notice.indexOf(handle)
            if (start >= 0) addStyle(SpanStyle(fontWeight = FontWeight.ExtraBold), start, start + handle.length)
        }
    }
