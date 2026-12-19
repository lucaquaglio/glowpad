# ADR 0001: Talk to the TV over JointSPACE v6

- Status: accepted, with the open points listed below
- Date: 2026-12-19
- Work item: WI-04

## Context

The roadmap builds each screen only on calls proven on the real TV. This spike ran scripts from a PC against a
Philips 65OLED803/12 that reports API version 6.1.0 and OS type `MSAF_2018_O`. Times are from the PC, on the home
network.

"Read back" means the TV's own API confirmed the change. "Seen" means someone watching the TV confirmed it.

## Decision

Use JointSPACE v6 over HTTPS on port 1926 for everything the app does. The Android TV Remote v2 fallback isn't needed
for the keys in the mock.

### Connection

- The TV's certificate is self-signed, so the app pins the one it saw at pairing.
- Pairing is `pair/request` (the TV shows a PIN), then `pair/grant` with the PIN and an HMAC-SHA1 signature. After that
  every call uses HTTP digest auth.
- **The address is not the TV's identity.** When the TV moved from Wi-Fi to cable it got another address, with the same
  certificate, and the same credentials still worked. The app must find a paired TV again by its certificate and must
  not ask for a new pairing.

### Endpoints for the roadmap

What the spike proved, for the work items that build on it. The Ambilight and settings calls arrive with WI-13.

| Call | Used for | Result on the 65OLED803 | Median |
| --- | --- | --- | --- |
| `GET system` | Discovery, name | Works | 418 ms (1 call) |
| `POST pair/request`, `POST pair/grant` | Pairing | Works | not measured |
| `GET powerstate` | On or standby | `On` and `Standby`; also answers in standby | 119 ms |
| `POST input/key` | Keys | 200 for every key sent, listed below | 94 ms |
| `GET audio/volume` | Volume and mute | Works, from 0 to 60 | 38 ms |
| `GET activities/tv` | Current channel | Works | 96 ms |
| `GET applications` | Intents that open apps | Works, 11 kB; keep the answer | 864 ms (1 call) |
| `POST activities/launch` | Open apps, switch input | Works for Netflix, TV and HDMI 1 | 217 ms |
| `GET ambilight/currentconfiguration` | Current mode | Works | 50 ms |
| `POST ambilight/currentconfiguration` | Set a mode | Works, read back | 154 ms |
| `POST ambilight/power` | Ambilight off and on | Works, read back | 102 ms |
| `GET menuitems/settings/structure` | Find a setting's id by name | Works, 84 kB; keep the id | 216 ms (1 call) |
| `POST menuitems/settings/current` | Read brightness | Works, but see below | 82 ms |
| `POST menuitems/settings/update` | Set brightness | Works, read back | 190 ms |

Finding the TV can't rely on announcements alone. With the TV on cable, mDNS and SSDP questions sent to the whole network
got no answer, from any device, while the TV answered the same questions at once when asked directly. So the app also
tries port 1926 on every address of the phone's network.

Keys sent: `Back`, `Home`, `CursorUp`, `CursorDown`, `VolumeUp`, `VolumeDown`, `Mute`, `ChannelStepUp`,
`ChannelStepDown`, `Source` and `Standby`.

### Ambilight

| Mode | Configuration |
| --- | --- |
| Follow video | `FOLLOW_VIDEO`, menu setting `STANDARD` |
| Follow audio | `FOLLOW_AUDIO`, menu setting `ENERGY_ADAPTIVE_COLORS` |
| Fixed color | `FOLLOW_COLOR`, expert, algorithm `MANUAL_HUE`, color from 0 to 255 |
| Lounge | `FOLLOW_COLOR`, menu setting `ISF` (the TV's "Warm White") |
| Off | `ambilight/power` `Off` |

- `ambilight/lounge` works too, but reads back as a fixed color, so the app couldn't tell Lounge from Fixed color.
- Turned on again after Off, Ambilight came back as Warm White and not as the earlier style.
- Brightness is a slider from 0 to 10 in the TV's settings menu. Reading a setting once took 4 s and once got no answer
  in 10 s; right after that it took about 50 ms. The screen must not wait for it.

### Inputs

JointSPACE has no call to select an input. Two ways work, both seen on the TV:

- The Assistant's search activity, launched with the query "HDMI 1", switches to HDMI 1 in about 2.3 s.
- The `Source` key opens the TV's own input list in about 0.5 s.

### Power

- `Standby` while on turns the TV off. `powerstate` said `Standby` 3 to 7 s later, and the API kept answering for the
  20 s it was watched.
- `Standby` again, 20 s later, woke the TV: `powerstate` said `On` after 0.7 s.

## Open points

| Point | What it affects |
| --- | --- |
| Wake-on-LAN is inconclusive: the TV was already on when the packet was sent | WI-11 |
| Waking after a long time in standby, when the TV may leave the network | WI-11 |
| Wake-on-LAN over Wi-Fi; the setting is on, the test ran on cable | WI-11 |
| Ambilight changes and the first wake were read back, not yet seen | WI-11, WI-14 |
| Lounge while the TV is in standby | WI-14 |
| HDMI 2 to 4 and USB through the Assistant; only HDMI 1 was tried | WI-15 |
| `CursorLeft`, `CursorRight`, `Confirm` and `Options`; YouTube and Prime Video | Check with the app |

## Consequences

- The power button can use the `Standby` key both ways while the TV answers. The app promises nothing about waking a TV
  that has left the network until Wake-on-LAN is tested again.
- `core:data` has to look for a paired TV that stopped answering, and accept it only with the pinned certificate.
- App intents and setting ids come from the TV, because they can change with its software.
- Switching input depends on the Assistant app and possibly on the TV's language, so the input list stays as a fallback.
