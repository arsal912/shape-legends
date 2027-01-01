# Release

## Build

The release build is minified and resource-shrunk by R8. It is signed only when
`keystore.properties` exists in the project root. That file and the keystore are never committed:
`.gitignore` excludes `keystore.properties`, `*.jks` and `*.keystore`.

1. Create your upload keystore once (keep it and its passwords safe; losing it blocks updates
   unless you use Play App Signing key reset):

   ```bash
   keytool -genkeypair -v -keystore ~/keys/zunogen-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
   ```

2. Create `keystore.properties` in the project root:

   ```
   storeFile=/home/you/keys/zunogen-upload.jks
   storePassword=…
   keyAlias=upload
   keyPassword=…
   ```

3. Build the bundle:

   ```bash
   ./gradlew :app:bundleRelease
   ```

   Output: `app/build/outputs/bundle/release/app-release.aab` (about 7.6 MB). Without
   `keystore.properties` the same command builds an unsigned bundle.

4. Upload it to Play Console with **Play App Signing** on, and upload
   `app/build/outputs/mapping/release/mapping.txt` so crash reports are readable.

The minified build was verified on the emulator (fresh install through the FTUE into the tutorial
battle, no errors) by signing a local copy with the debug key. That copy is never distributed.

## Versioning

- `versionName` is `MAJOR.MINOR.PATCH` (semantic), shown in Settings → About and on the loading screen.
- `versionCode` increases by 1 for every upload.
- Bump both in `app/build.gradle.kts`.
- The save format has its own `formatVersion`, and `SaveMigrations` upgrades older saves.

## Play Console answers

**Data safety:** the app collects **no data** and shares **no data**.
- There is no INTERNET permission in the merged manifest. The permissions are VIBRATE,
  POST_NOTIFICATIONS (optional reminders, asked only when turned on) and RECEIVE_BOOT_COMPLETED
  (re-arms reminders). Check it yourself with
  `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`.
- Runtime libraries are AndroidX, Jetpack Compose, kotlinx, and `com.google.android.play:review`
  (the in-app review sheet). The review library does not send data from the app. The Play Store
  app shows the sheet, and the game never receives the rating. None of these libraries changes
  the "no data collected" answer.
- Saves stay on the device. Android Auto Backup may copy them to the user's own Google account
  backup (`backup_rules.xml`), which is the user's choice and not collection by the developer.

**Content rating (IARC questionnaire):**
- Violence: cartoon or fantasy violence. Shapes fight with no blood or gore.
- No user interaction or chat, no sharing of location or personal information.
- No ads, no purchases, no gambling or simulated gambling. Forge odds are shown and use only
  earned currency.
- Expected rating: Teen / PEGI 7–12.

**Target audience:** 13 and older. Do not opt into the Families program unless you decide to.

**Ads:** No ads. **In-app products:** none.

**Privacy policy:** host [store/privacy-policy.md](../store/privacy-policy.md) as a web page and
paste its URL in **Play Console → App content → Privacy policy**. The in-game About screen also
shows the policy text offline.

**Store listing:** copy is in [store/listing.md](../store/listing.md). The icon is
`store/play-icon-512.png`. Capture screenshots from the release build at 1920×1080 (landscape),
at least 4, and a 1024×500 feature graphic.

## Pre-launch checklist

| Item | State |
|---|---|
| targetSdk is the level Play requires (36) | ✅ |
| 16 KB page size | ✅ The only native code is AndroidX's `libandroidx.graphics.path.so` (from Compose), 16 KB-aligned (`0x4000`) for all four ABIs (checked with `readelf -lW`). |
| R8 mapping uploaded | Upload `mapping.txt` with each release |
| Baseline Profile included | ❌ Not generated yet (see PROGRESS.md) |
| No debug flags (`debuggable` false, StrictMode only in debug) | ✅ |
| In-game version matches `versionName` | ✅ Read from `BuildConfig.VERSION_NAME` |
| Credits and licences complete | ✅ [CREDITS.md](../CREDITS.md) |
| Keystore created and backed up | You |
| Privacy policy hosted | You |
