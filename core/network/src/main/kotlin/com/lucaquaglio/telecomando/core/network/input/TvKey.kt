package com.lucaquaglio.telecomando.core.network.input

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult

/** The remote keys the app sends, with their JointSPACE `input/key` names. */
enum class TvKey(val wireName: String) {
    Back("Back"),
    Home("Home"),

    /** The Philips "Options" key, shown as Menu in the app. */
    Menu("Options"),
    Up("CursorUp"),
    Down("CursorDown"),
    Left("CursorLeft"),
    Right("CursorRight"),
    Ok("Confirm"),
    VolumeUp("VolumeUp"),
    VolumeDown("VolumeDown"),
    Mute("Mute"),
    ChannelUp("ChannelStepUp"),
    ChannelDown("ChannelStepDown"),
    Source("Source"),
    Standby("Standby"),
}

/** One press of [key]. */
suspend fun JointSpaceClient.press(key: TvKey): TvResult<Unit> = sendKey(key.wireName)
