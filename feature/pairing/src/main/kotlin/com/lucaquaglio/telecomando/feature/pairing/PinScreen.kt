package com.lucaquaglio.telecomando.feature.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.PrimaryButton
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.feature.pairing.navigation.PinRoute

@Composable
fun PinScreen(route: PinRoute, onPaired: () -> Unit) {
    val viewModel = hiltViewModel<PinViewModel, PinViewModel.Factory>(
        key = "pin:${route.host}",
        creationCallback = { it.create(route) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.step) { if (state.step == PinStep.Paired) onPaired() }
    PinContent(
        state = state,
        onPinChange = viewModel::onPinChange,
        onPair = viewModel::pair,
        onRetry = { viewModel.requestCode() },
    )
}

@Composable
fun PinContent(
    state: PinUiState,
    onPinChange: (String) -> Unit,
    onPair: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(state.step) { if (state.step == PinStep.Entering) runCatching { focus.requestFocus() } }
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
            // The mini TV mirrors the real one: dots where the TV shows the code.
            TvPreview(
                isOn = state.step != PinStep.Failed,
                glow = AmbilightGlow.followVideo(brightness = 0.75f),
                width = 200.dp,
                height = 113.dp,
            ) {
                Text(
                    text = "• • • •",
                    style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.18.em),
                    color = TelecomandoColors.Text,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.pin_title, state.tvName), style = MaterialTheme.typography.headlineMedium)
            Text(
                text = stringResource(
                    when (state.step) {
                        PinStep.Requesting -> R.string.pin_requesting
                        PinStep.Failed -> R.string.pin_failed
                        else -> R.string.pin_subtitle
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = TelecomandoColors.TextMuted,
            )
        }
        if (state.step == PinStep.Failed) {
            FailedCard(state.error, onRetry)
        } else {
            PinField(state, onPinChange, onPair, Modifier.focusRequester(focus))
            Spacer(Modifier.weight(1f, fill = false))
            Box(contentAlignment = Alignment.Center) {
                PrimaryButton(
                    text = stringResource(R.string.pin_pair),
                    onClick = onPair,
                    enabled = state.canPair,
                )
                if (state.step == PinStep.Confirming || state.step == PinStep.Requesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).testTag("pinProgress"),
                        strokeWidth = 2.dp,
                        color = TelecomandoColors.TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun PinField(state: PinUiState, onPinChange: (String) -> Unit, onPair: () -> Unit, modifier: Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val label = stringResource(R.string.pin_label)
        // The visible label is read as the field's own name, so TalkBack says what to type when focus lands here.
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.clearAndSetSemantics {})
        OutlinedTextField(
            value = state.pin,
            onValueChange = onPinChange,
            enabled = state.step == PinStep.Entering,
            singleLine = true,
            isError = state.error != null,
            textStyle = TextStyle(
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.em,
                textAlign = TextAlign.Center,
                color = TelecomandoColors.Text,
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onPair() }),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = TelecomandoColors.Surface,
                focusedContainerColor = TelecomandoColors.Surface,
                disabledContainerColor = TelecomandoColors.Surface,
                unfocusedBorderColor = TelecomandoColors.Outline,
                focusedBorderColor = TelecomandoColors.Text,
                disabledBorderColor = TelecomandoColors.Outline,
            ),
            modifier = modifier
                .fillMaxWidth()
                .height(64.dp)
                .testTag("pin")
                .semantics { contentDescription = label },
        )
        state.error?.let { error ->
            Text(
                text = stringResource(error.message()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun FailedCard(error: PinError?, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource((error ?: PinError.Refused).message()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        PrimaryButton(stringResource(R.string.pin_retry), onRetry)
    }
}

private fun PinError.message(): Int = when (this) {
    PinError.WrongPin -> R.string.pin_error_wrong
    PinError.Unreachable -> R.string.pin_error_unreachable
    PinError.Refused -> R.string.pin_error_refused
    PinError.Storage -> R.string.pin_error_storage
}
