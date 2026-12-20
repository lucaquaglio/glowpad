package com.lucaquaglio.glowpad.feature.install

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.glowpad.core.data.install.ApkFile
import com.lucaquaglio.glowpad.core.designsystem.component.PrimaryButton
import com.lucaquaglio.glowpad.core.designsystem.component.TextKey
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.network.adb.InstallError
import com.lucaquaglio.glowpad.core.network.adb.InstallStep

/** Some file apps don't know the type of an APK and call it plain data. */
private val APK_TYPES = arrayOf("application/vnd.android.package-archive", "application/octet-stream")

internal class InstallActions(val onPick: () -> Unit, val onInstall: () -> Unit, val onCancel: () -> Unit)

/** Installs an APK from the phone on the current TV, and explains how to let the TV accept it. */
@Composable
fun InstallScreen(viewModel: InstallViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(viewModel::pick)
    }
    InstallContent(state, InstallActions({ picker.launch(APK_TYPES) }, viewModel::install, viewModel::cancel))
}

@Composable
internal fun InstallContent(state: InstallState, actions: InstallActions, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(
            text = stringResource(R.string.install_title, state.tvName),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        val running = state.progress as? InstallProgress.Running
        if (running == null) Guide()
        state.apk?.let { PickedApk(it) }
        Status(state.progress)
        if (running != null) {
            // Once the TV has the whole APK, it can't be stopped from here.
            if (running.step != InstallStep.Installing) {
                TextKey(
                    label = stringResource(R.string.install_cancel),
                    onClick = actions.onCancel,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
            }
        } else if (state.apk == null) {
            PrimaryButton(stringResource(R.string.install_pick), actions.onPick)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(stringResource(R.string.install_start), actions.onInstall)
                TextKey(
                    label = stringResource(R.string.install_pick_another),
                    onClick = actions.onPick,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun Guide() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.install_guide_title),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        stringArrayResource(R.array.install_guide).forEachIndexed { index, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${index + 1}", style = MaterialTheme.typography.bodyMedium, color = GlowpadColors.Accent)
                Text(step, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            text = stringResource(R.string.install_guide_after),
            style = MaterialTheme.typography.bodySmall,
            color = GlowpadColors.TextMuted,
        )
    }
}

@Composable
private fun PickedApk(apk: ApkFile) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(apk.name, style = MaterialTheme.typography.titleMedium)
        Text(
            text = Formatter.formatShortFileSize(LocalContext.current, apk.size),
            style = MaterialTheme.typography.bodySmall,
            color = GlowpadColors.TextMuted,
        )
    }
}

@Composable
private fun Status(progress: InstallProgress) {
    when (progress) {
        InstallProgress.Idle -> Unit
        InstallProgress.NotAnApk -> Message(stringResource(R.string.install_not_an_apk), isError = true)
        InstallProgress.Installed -> Message(stringResource(R.string.install_done))
        is InstallProgress.Failed -> Message(progress.error.text(), isError = true)
        is InstallProgress.Running -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val step = progress.step
            Message(step.text())
            if (step is InstallStep.Sending) {
                LinearProgressIndicator(
                    progress = { step.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = GlowpadColors.Accent,
                )
            } else {
                // It only moves: TalkBack reads the message above.
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                    color = GlowpadColors.Accent,
                )
            }
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else Color.Unspecified,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun InstallStep.text(): String = stringResource(
    when (this) {
        InstallStep.Connecting -> R.string.install_connecting
        InstallStep.WaitingForApproval -> R.string.install_approve
        is InstallStep.Sending -> R.string.install_sending
        InstallStep.Installing -> R.string.install_installing
    },
)

@Composable
private fun InstallError.text(): String = when (this) {
    InstallError.Unreachable -> stringResource(R.string.install_error_unreachable)
    InstallError.NotApproved -> stringResource(R.string.install_error_not_approved)
    InstallError.Unsupported -> stringResource(R.string.install_error_unsupported)
    InstallError.Interrupted -> stringResource(R.string.install_error_interrupted)
    InstallError.Unreadable -> stringResource(R.string.install_error_unreadable)
    InstallError.Storage -> stringResource(R.string.install_error_storage)
    is InstallError.Refused -> refusal(code)
}

/** The refusals a user can do something about; the others show Android's code, which can be looked up. */
@Composable
private fun refusal(code: String): String = when (code) {
    "INSTALL_FAILED_NO_MATCHING_ABIS" -> stringResource(R.string.install_refused_abi)
    "INSTALL_FAILED_OLDER_SDK" -> stringResource(R.string.install_refused_old_android)
    "INSTALL_FAILED_INSUFFICIENT_STORAGE" -> stringResource(R.string.install_refused_space)
    "INSTALL_FAILED_MISSING_SPLIT" -> stringResource(R.string.install_refused_split)
    "INSTALL_FAILED_UPDATE_INCOMPATIBLE" -> stringResource(R.string.install_refused_signature)
    "INSTALL_FAILED_VERSION_DOWNGRADE" -> stringResource(R.string.install_refused_downgrade)
    else -> stringResource(R.string.install_refused, code)
}
