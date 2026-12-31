# Google Play listing

Paste these texts into the Play Console. `python3 docs/store/check.py` checks them against Play's limits.

## en-US title

Glowpad: Remote for Philips TV

## en-US short description

Remote for Philips Android TVs: keys, volume, Ambilight, sources and apps.

## en-US full description

Control your Philips Android TV from your phone, over your own Wi-Fi.

• Remote: arrows, OK, Back, Home, volume, channels and mute. Your phone's volume keys work too.
• Ambilight: follow the video, pick a fixed color or a mode, set the brightness.
• Sources and apps: switch between HDMI inputs and open Netflix, YouTube or Prime Video.
• Install apps: send an APK file you trust to the TV, after you turn on debugging there and accept on its screen.
• Widget and Quick Settings tiles: power, volume, mute and Ambilight without opening the app.
• More than one TV: pair them all and switch between them.

Pairing takes a moment: pick your TV and enter the code it shows.

Private by design: no account, no ads, no tracking. Commands go from your phone to your TV and nowhere else.

What you need: a Philips TV with Android TV that speaks JointSPACE version 6, on the same network as your phone. The app is developed on a 65OLED803; other models may work in part.

This is an independent app. It is not made, endorsed or supported by Philips, TP Vision or Google. Philips and Ambilight are trademarks of their owners.

## it-IT title

Glowpad per TV Philips

## it-IT short description

Telecomando per TV Philips Android: tasti, volume, Ambilight, sorgenti e app.

## it-IT full description

Controlla la tua TV Philips con Android TV dal telefono, attraverso il Wi-Fi di casa.

• Telecomando: frecce, OK, Indietro, Home, volume, canali e muto. Funzionano anche i tasti volume del telefono.
• Ambilight: segui il video, scegli un colore fisso o una modalità, regola la luminosità.
• Sorgenti e app: passa da un ingresso HDMI all'altro e apri Netflix, YouTube o Prime Video.
• Installa app: invia alla TV un file APK di cui ti fidi, dopo aver attivato il debug sulla TV e accettato sul suo schermo.
• Widget e riquadri delle Impostazioni rapide: accensione, volume, muto e Ambilight senza aprire l'app.
• Più TV: abbinale tutte e passa dall'una all'altra.

L'abbinamento richiede un attimo: scegli la TV e inserisci il codice che mostra.

Privata per scelta: nessun account, nessuna pubblicità, nessun tracciamento. I comandi vanno dal telefono alla TV e da nessun'altra parte.

Cosa serve: una TV Philips con Android TV che usi JointSPACE versione 6, sulla stessa rete del telefono. L'app è sviluppata su una 65OLED803; altri modelli potrebbero funzionare solo in parte.

Questa è un'app indipendente. Non è realizzata, approvata o supportata da Philips, TP Vision o Google. Philips e Ambilight sono marchi dei rispettivi proprietari.

# Play Console answers

| Question | Answer |
| --- | --- |
| App or game, price | App, free, category Tools |
| Ads | No |
| Data safety: collects user data | Yes, only "Files and docs": the APK the user sends to the TV. Optional, for app functionality, not encrypted in transit. Play counts anything that leaves the phone, even if the developer never gets it |
| Data safety: the rest | Not declared: commands and pairing go over HTTPS that only the phone and the TV can read, which Play leaves out |
| Data safety: shares user data | No. The user starts each transfer, to their own TV |
| App access | Needs a compatible TV; explain this to the reviewers and attach a short video |
| Target audience | 18 and over, so that the rules for children's apps don't apply |
| Foreground service `connectedDevice` | Keeps the connection to the TV while a command from a tile or the widget is sent. Play also wants a link to a video of a tile and the widget in use |
| Privacy policy | <https://github.com/lucaquaglio/glowpad/blob/main/docs/privacy-policy.md>, the page the app links to |

# Before publishing

- Installing an APK on the TV isn't something Play's
  [Device and Network Abuse policy](https://support.google.com/googleplay/android-developer/answer/16559646) names. It bans
  installing apps without the user's consent and helping to spread malicious ones. Here the user picks the file and
  accepts on the TV, but a reviewer may still object: the description says openly what the feature does.
- Try the app on the real TV: every claim in the description so far rests on a simulated one, except HDMI 1, the source
  list, Ambilight and standby. Installing an APK isn't confirmed there.
- Turning the TV on from standby isn't confirmed on the real TV.
- Graphics: `icon.png`, `feature.png`, and the phone screenshots in `en-US` and `it-IT`.
