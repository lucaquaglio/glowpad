# Telecomando OLED

A phone app to control the **Philips 65OLED803** TV (4K OLED, Android TV, 3-sided Ambilight).

## Status

The approved UI mock lives in `design/`:

- `Connect.dc.html`: pairing with the TV using the PIN shown on screen.
- `Main.dc.html`: the remote, with three tabs.
  - **Remote**: power, Back, Home, Menu, D-pad with OK, volume, channels, Mute, Google Assistant, Source, and shortcuts for Netflix, YouTube and Prime Video.
  - **Ambilight**: Follow video, Follow audio, Fixed color, Lounge and Off modes, plus colors and brightness.
  - **Sources**: TV, HDMI 1–4, USB and apps.
- `canvas.json`: how the screens are laid out on the design canvas.

The `.dc.html` files are the source of a Claude design canvas and don't open on their own in a browser. The mock's on-screen text is in Italian.

## Style

- Background `#17151F`, surfaces `#221F2C`, borders `#34303F`, text `#F2EFF7`, secondary text `#A9A3B8`.
- Font: Hanken Grotesk.
- Signature element: a small TV at the top of the screen whose Ambilight glow changes color with the selected mode.

## Next steps

- Pick the app platform (for example React Native or Flutter).
- Talk to the TV through Philips' JointSPACE API (Android TV models, port 1926 with PIN pairing).
