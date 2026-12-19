package com.lucaquaglio.telecomando.feature.pairing

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.PrimaryButton
import com.lucaquaglio.telecomando.core.designsystem.component.SelectableTile
import com.lucaquaglio.telecomando.core.designsystem.component.TextKey
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource

/** Android 17 (API 37) makes local network access a runtime permission. */
private const val LOCAL_NETWORK_PERMISSION_SDK = 37

@Composable
fun PairingScreen(onContinue: (DiscoveredTv) -> Unit, viewModel: PairingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val needsPermission = Build.VERSION.SDK_INT >= LOCAL_NETWORK_PERMISSION_SDK
    var granted by remember {
        mutableStateOf(
            !needsPermission ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_LOCAL_NETWORK) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) viewModel.search() }

    PairingContent(
        state = state,
        hasNetworkPermission = granted,
        onRequestPermission = { launcher.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) },
        onSelect = viewModel::select,
        onSearchAgain = viewModel::search,
        onManualAddressChange = viewModel::onManualAddressChange,
        onAddManual = viewModel::addManual,
        onContinue = { state.selected?.let(onContinue) },
    )
}

@Composable
fun PairingContent(
    state: PairingUiState,
    hasNetworkPermission: Boolean,
    onRequestPermission: () -> Unit,
    onSelect: (String) -> Unit,
    onSearchAgain: () -> Unit,
    onManualAddressChange: (String) -> Unit,
    onAddManual: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Box(Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 10.dp), contentAlignment = Alignment.Center) {
            TvPreview(
                isOn = false,
                glow = AmbilightGlow.followVideo(brightness = 0.75f),
                width = 200.dp,
                height = 113.dp,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.pairing_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.pairing_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = TelecomandoColors.TextMuted,
            )
        }
        if (hasNetworkPermission) {
            TvList(state, onSelect, onSearchAgain)
            ManualEntry(state, onManualAddressChange, onAddManual)
            Spacer(Modifier.weight(1f, fill = false))
            PrimaryButton(
                text = stringResource(R.string.pairing_continue),
                onClick = onContinue,
                enabled = state.selected?.supported == true,
            )
        } else {
            PermissionCard(onRequestPermission)
        }
    }
}

@Composable
private fun TvList(state: PairingUiState, onSelect: (String) -> Unit, onSearchAgain: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.pairing_tvs_header),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (state.searching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp).testTag("searching"),
                    strokeWidth = 2.dp,
                    color = TelecomandoColors.TextMuted,
                )
            }
        }
        state.tvs.forEach { tv ->
            val selected = tv.host == state.selectedHost
            SelectableTile(
                selected = selected,
                onClick = { onSelect(tv.host) },
                enabled = tv.supported,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tv.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = tv.subtitle(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TelecomandoColors.TextMuted,
                        )
                    }
                    if (selected) {
                        Text(
                            stringResource(R.string.pairing_selected),
                            style = MaterialTheme.typography.bodySmall,
                            color = TelecomandoColors.Accent,
                        )
                    }
                }
            }
        }
        if (state.tvs.isEmpty()) {
            Text(
                text = stringResource(if (state.searching) R.string.pairing_searching else R.string.pairing_none_found),
                style = MaterialTheme.typography.bodyMedium,
                color = TelecomandoColors.TextMuted,
            )
        }
        if (!state.searching) {
            TextKey(
                label = stringResource(R.string.pairing_search_again),
                onClick = onSearchAgain,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            )
        }
    }
}

@Composable
private fun DiscoveredTv.subtitle(): String = when {
    !supported -> stringResource(R.string.pairing_unsupported)
    source == DiscoverySource.Mdns -> stringResource(R.string.pairing_found_mdns, host)
    source == DiscoverySource.Scan -> stringResource(R.string.pairing_found_mdns, host)
    source == DiscoverySource.Ssdp -> stringResource(R.string.pairing_found_ssdp, host)
    else -> stringResource(R.string.pairing_found_manual, host)
}

@Composable
private fun ManualEntry(state: PairingUiState, onChange: (String) -> Unit, onAdd: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.pairing_manual_label), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.manualAddress,
                onValueChange = onChange,
                placeholder = { Text(stringResource(R.string.pairing_manual_hint)) },
                singleLine = true,
                isError = state.manualError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = TelecomandoColors.Surface,
                    focusedContainerColor = TelecomandoColors.Surface,
                    unfocusedBorderColor = TelecomandoColors.Outline,
                    focusedBorderColor = TelecomandoColors.Text,
                ),
                modifier = Modifier.weight(1f).testTag("manualAddress"),
            )
            if (state.probing) {
                Box(Modifier.size(64.dp, 56.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
            } else {
                TextKey(
                    label = stringResource(R.string.pairing_manual_add),
                    onClick = onAdd,
                    modifier = Modifier.height(56.dp).widthIn(min = 72.dp),
                )
            }
        }
        val error = when (val e = state.manualError) {
            ManualError.Invalid -> stringResource(R.string.pairing_manual_invalid)
            is ManualError.NotFound -> stringResource(R.string.pairing_manual_not_found, e.host)
            null -> null
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun PermissionCard(onRequestPermission: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.pairing_permission_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.pairing_permission_body),
            style = MaterialTheme.typography.bodyMedium,
            color = TelecomandoColors.TextMuted,
        )
        PrimaryButton(stringResource(R.string.pairing_permission_allow), onRequestPermission)
    }
}
