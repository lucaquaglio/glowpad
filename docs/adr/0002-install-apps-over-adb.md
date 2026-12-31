# ADR 0002: Install apps on the TV over ADB

- Status: accepted, not yet tried on the real TV
- Date: 2026-12-20

## Context

JointSPACE can open the TV's apps but can't install one. Android's debugging service (adbd) can, over the home network,
once the user turns it on in the TV's developer options and accepts the phone's key on the TV's screen.

## Decision

The app speaks ADB itself, in `core:network`, and only the part it needs: log in with an RSA key, open one stream, and
send an APK to `cmd package install`.

The ready-made library we looked at, [dadb](https://github.com/mobile-dev-inc/dadb) 2.0.0, computes a packet's checksum
over its whole buffer, also when the packet fills only a part of it. Android 8's adbd, which the 65OLED803 is expected to
run, [drops the connection](https://android.googlesource.com/platform/system/core/+/refs/tags/android-8.0.0_r1/adb/transport_local.cpp)
over a wrong checksum, so the last piece of most APKs would fail. dadb also has no way to show that the TV is waiting for
an approval.

## Consequences

- The key is made on the phone the first time, and kept encrypted with the Keystore like the pairings. If it's lost, the
  TV asks again.
- ADB on port 5555 isn't encrypted, and the phone can't check which device answers there. The app sends only the APK that
  the user picked.
- TVs older than Android 7, and TVs that offer only debugging with a pairing code, aren't supported.
- Only debug builds have it. Google Play's
  [rules](https://support.google.com/googleplay/android-developer/answer/16559646) ban installing apps without consent and
  don't say whether this is fine with it, so the release build leaves the feature out.
- Split apps (`.apks`, `.xapk`) aren't supported: the user needs a single, complete APK.

## Open points

| Point | What it affects |
| --- | --- |
| Whether "USB debugging" alone opens port 5555 on the 65OLED803 | The steps shown in the app |
| The names of the TV's menus, in English and Italian | The steps shown in the app |
| Whether the TV also asks to allow apps from unknown sources | The steps shown in the app |
