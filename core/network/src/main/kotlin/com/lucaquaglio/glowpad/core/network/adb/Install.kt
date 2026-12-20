package com.lucaquaglio.glowpad.core.network.adb

import java.io.InputStream

/** An APK to send: exactly [size] bytes from the stream that [open] returns. */
class ApkSource(val size: Long, val open: () -> InputStream)

/** Where an installation is, in this order. */
sealed interface InstallStep {
    data object Connecting : InstallStep

    /** The TV is asking its user whether to trust this phone. */
    data object WaitingForApproval : InstallStep

    /** [progress] goes from 0 to 1. */
    data class Sending(val progress: Float) : InstallStep

    /** The TV has the whole APK and is installing it. */
    data object Installing : InstallStep
}

sealed interface InstallResult {
    data object Installed : InstallResult

    data class Failed(val error: InstallError) : InstallResult
}

sealed interface InstallError {
    /** Nothing answers at the debugging port: debugging is off, or the TV is. */
    data object Unreachable : InstallError

    /** Nobody accepted the request on the TV, or someone refused it. */
    data object NotApproved : InstallError

    /** The TV's debugging service doesn't offer what the app needs. */
    data object Unsupported : InstallError

    /** The connection broke, or the TV stopped answering. */
    data object Interrupted : InstallError

    /** The phone couldn't read the APK. */
    data object Unreadable : InstallError

    /** The phone couldn't keep the key that the TV is asked to trust. */
    data object Storage : InstallError

    /** The TV refused the app, with Android's own code, such as `INSTALL_FAILED_OLDER_SDK`. */
    data class Refused(val code: String) : InstallError
}
