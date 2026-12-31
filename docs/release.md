# Releasing

Pushing a tag such as `v1.2.3` runs [`release.yml`](../.github/workflows/release.yml): it tests the app, builds a signed
app bundle and puts it on Google Play's **internal testing** track. The tag sets the version: `v1.2.3` becomes version
name `1.2.3` and version code `10203`.

```bash
git tag v0.1.0
git push origin v0.1.0
```

## Once, before the first release

1. **Play Console.** Create a developer account and an app with the package name `com.lucaquaglio.glowpad`, which can
   never change afterwards. Accept Play App Signing: Google then keeps the key that signs the installed app, and the one
   below only proves who uploads.
2. **Upload key.** Create it on your own computer, and keep the file and its passwords somewhere safe outside the
   repository:

   ```bash
   keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

3. **Service account.** In Google Cloud create a service account with a JSON key and enable the Google Play Android
   Developer API. In the Play Console, under Users and permissions, invite its address with permission to release to
   testing tracks for this app only.
4. **Secrets.** In the repository's settings create an environment named `play-internal` with these secrets:

   | Secret | Value |
   | --- | --- |
   | `UPLOAD_KEYSTORE_BASE64` | `base64 -w0 upload.jks` |
   | `UPLOAD_KEYSTORE_PASSWORD` | The keystore's password |
   | `UPLOAD_KEY_ALIAS` | `upload` |
   | `UPLOAD_KEY_PASSWORD` | The key's password |
   | `PLAY_SERVICE_ACCOUNT_JSON` | The service account's JSON key |

5. **First upload.** Google Play accepts uploads from the API only after one made by hand. Download `release-bundle` from
   the first run, whose last step fails, and upload it in the Play Console. Then finish setting up the app and roll that
   release out to internal testing **before pushing another tag**: while the app is still a draft, Play refuses the
   releases that the workflow sends.
6. **Declarations.** The answers are in [`store/listing.md`](store/listing.md). For the foreground service of type
   `connectedDevice` Play also wants a link to a video that shows a Quick Settings tile and the widget in use.

## From internal testing to everyone

Internal testing takes up to 100 testers, from a list of email addresses. A personal developer account created after
November 13, 2023 must then run a **closed test with at least 12 testers, opted in for 14 days in a row**, before it can
[apply for production access](https://support.google.com/googleplay/android-developer/answer/14151465). Google usually
answers within seven days. Promote the release to the closed test, and later to production, by hand in the Play Console:
the workflow only fills internal testing.

## A signed build on your computer

Set `UPLOAD_KEYSTORE_FILE`, `UPLOAD_KEYSTORE_PASSWORD`, `UPLOAD_KEY_ALIAS` and `UPLOAD_KEY_PASSWORD`, then run
`./gradlew :app:bundleRelease -PreleaseVersion=1.2.3`. Unless all four are set the bundle isn't signed.
