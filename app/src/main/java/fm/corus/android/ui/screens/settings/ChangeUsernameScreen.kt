package fm.corus.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.R
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing

@Composable
fun ChangeUsernameScreen(
    viewModel: ChangeUsernameViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
) {
    val username by viewModel.username.collectAsState()
    val validationState by viewModel.validationState.collectAsState()
    val invalidReason by viewModel.invalidReason.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val usernameUpdatedMsg = stringResource(fm.corus.android.localization.CorusStrings.change_username_username_updated_toast)

    Column(modifier = Modifier.fillMaxSize().background(CorusColors.Background)) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.sm, vertical = CorusSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CorusHeaderIconButton(
                onClick = onBack,
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.common_back),
            )
            Text(stringResource(fm.corus.android.localization.CorusStrings.change_username_screen_title), style = CorusFont.screenTitle, color = CorusColors.Text)

            Spacer(modifier = Modifier.weight(1f))

            TextButton(
                onClick = {
                    viewModel.save {
                        ToastManager.success(usernameUpdatedMsg)
                        onBack()
                    }
                },
                enabled = validationState == ChangeUsernameViewModel.ValidationState.Available && !isSaving,
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CorusColors.Accent,
                    )
                } else {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.common_save), style = CorusFont.button, color = CorusColors.Accent)
                }
            }
        }

        HorizontalDivider(color = CorusColors.Divider)

        Column(
            modifier = Modifier.padding(CorusSpacing.lg),
        ) {
            OutlinedTextField(
                value = username,
                onValueChange = { viewModel.onUsernameChanged(it) },
                label = { Text(stringResource(fm.corus.android.localization.CorusStrings.onboarding_field_username)) },
                prefix = { Text("@", style = CorusFont.body, color = CorusColors.Secondary) },
                trailingIcon = {
                    when (validationState) {
                        ChangeUsernameViewModel.ValidationState.Checking -> {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = CorusColors.Secondary,
                            )
                        }
                        ChangeUsernameViewModel.ValidationState.Available -> {
                            Icon(Icons.Filled.CheckCircle, null, tint = CorusColors.Verified)
                        }
                        ChangeUsernameViewModel.ValidationState.Taken,
                        ChangeUsernameViewModel.ValidationState.Invalid -> {
                            Icon(Icons.Filled.Cancel, null, tint = CorusColors.Error)
                        }
                        else -> {}
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(CorusSpacing.cornerRadiusMedium),
            )

            Spacer(modifier = Modifier.height(CorusSpacing.sm))

            Text(
                text = when (validationState) {
                    ChangeUsernameViewModel.ValidationState.Available -> stringResource(fm.corus.android.localization.CorusStrings.change_username_status_available)
                    ChangeUsernameViewModel.ValidationState.Taken -> stringResource(fm.corus.android.localization.CorusStrings.onboarding_username_taken)
                    ChangeUsernameViewModel.ValidationState.Invalid ->
                        invalidReason ?: stringResource(fm.corus.android.localization.CorusStrings.change_username_status_invalid_default)
                    ChangeUsernameViewModel.ValidationState.Checking -> stringResource(fm.corus.android.localization.CorusStrings.change_username_status_checking)
                    else -> stringResource(fm.corus.android.localization.CorusStrings.change_username_status_invalid_default)
                },
                style = CorusFont.caption,
                color = when (validationState) {
                    ChangeUsernameViewModel.ValidationState.Available -> CorusColors.Verified
                    ChangeUsernameViewModel.ValidationState.Taken,
                    ChangeUsernameViewModel.ValidationState.Invalid -> CorusColors.Error
                    else -> CorusColors.Secondary
                },
            )
        }
    }
}
