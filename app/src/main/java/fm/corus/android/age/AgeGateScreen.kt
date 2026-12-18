package fm.corus.android.age

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fm.corus.android.R
import fm.corus.android.ui.theme.CorusFont

@Composable
internal fun AgeGateScreen(close: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(R.drawable.logo_no_background), null, Modifier.size(84.dp), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.onboarding_age_title),
                style = CorusFont.appTitle, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.onboarding_age_body),
                style = CorusFont.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 340.dp),
            )
            Spacer(Modifier.height(30.dp))
            Button(
                onClick = close,
                modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.onboarding_age_done), style = CorusFont.button)
            }
        }
    }
}
