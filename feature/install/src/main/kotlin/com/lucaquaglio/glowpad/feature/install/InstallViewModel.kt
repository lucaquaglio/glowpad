package com.lucaquaglio.glowpad.feature.install

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.glowpad.core.data.install.ApkFile
import com.lucaquaglio.glowpad.core.data.install.ApkInstaller
import com.lucaquaglio.glowpad.core.data.store.PairingStore
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.adb.InstallError
import com.lucaquaglio.glowpad.core.network.adb.InstallResult
import com.lucaquaglio.glowpad.core.network.adb.InstallStep
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstallState(
    val tvName: String = "",
    val apk: ApkFile? = null,
    val progress: InstallProgress = InstallProgress.Idle,
)

sealed interface InstallProgress {
    data object Idle : InstallProgress

    /** The picked file isn't an APK that the phone can read. */
    data object NotAnApk : InstallProgress

    data class Running(val step: InstallStep) : InstallProgress

    data object Installed : InstallProgress

    data class Failed(val error: InstallError) : InstallProgress
}

@HiltViewModel
class InstallViewModel internal constructor(
    private val installer: ApkInstaller,
    private val currentTv: Flow<PairedTv?>,
) : ViewModel() {
    @Inject
    constructor(installer: ApkInstaller, store: PairingStore) : this(installer, store.currentTv)

    private val apk = MutableStateFlow<ApkFile?>(null)
    private val progress = MutableStateFlow<InstallProgress>(InstallProgress.Idle)
    private var job: Job? = null

    val state: StateFlow<InstallState> = combine(currentTv, apk, progress) { tv, apk, progress ->
        InstallState(tv?.name.orEmpty(), apk, progress)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), InstallState())

    fun pick(uri: Uri) = replaceJob {
        // Until the new file is checked there's nothing to install.
        apk.value = null
        progress.value = InstallProgress.Idle
        val picked = installer.inspect(uri)
        apk.value = picked
        progress.value = if (picked == null) InstallProgress.NotAnApk else InstallProgress.Idle
    }

    fun install() = replaceJob {
        val file = apk.value ?: return@replaceJob
        val tv = currentTv.first() ?: return@replaceJob
        progress.value = InstallProgress.Running(InstallStep.Connecting)
        val result = installer.install(file, tv) { progress.value = InstallProgress.Running(it) }
        progress.value = when (result) {
            InstallResult.Installed -> InstallProgress.Installed
            is InstallResult.Failed -> InstallProgress.Failed(result.error)
        }
    }

    /** The TV drops an app that arrived only in part. */
    fun cancel() = replaceJob { progress.value = InstallProgress.Idle }

    private fun replaceJob(block: suspend () -> Unit) {
        val previous = job
        previous?.cancel()
        // Started at once and not cancelled while it waits, so a third job waits for the first one too.
        job = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { previous?.join() }
            block()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
