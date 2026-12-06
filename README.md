# MSZ Phone + MSZ Helper

Two Android apps (one Gradle project):

- **MSZ Helper** (`helper/`) – an accessibility service that detects calls and records them. Stores recordings privately and exposes them only to MSZ Phone.
- **MSZ Phone** (`phone/`) – the app you use: list, play, share, delete recordings and change settings.

Features: auto-record incoming/outgoing calls, choose audio source, record all calls or only numbers not in contacts, optional speakerphone, auto-delete after N days, English + Persian UI.

## Build the APKs on GitHub

1. Create a GitHub repo and push this folder to the `main` branch.
2. Open the **Actions** tab, wait for **Build APKs**, then download the artifacts `MSZ-Helper` and `MSZ-Phone` (each contains an APK).

Local build (Android Studio): open the folder, then *Build > Build APK(s)*. Or: `gradle assembleDebug`.

## Install and set up

1. Install **MSZ Helper first**, then **MSZ Phone**. Both APKs must come from the same build (same signing key), otherwise Phone cannot read the recordings.
2. Open MSZ Helper, tap *Grant permissions*, then *Open accessibility settings* and enable **MSZ Helper**.
3. On Xiaomi/MIUI/HyperOS also: Settings > Apps > MSZ Helper > Autostart ON, Battery saver > No restrictions.
4. Open MSZ Phone, check the status lines, and adjust Settings. Make a short test call.

## Limits

- Android restricts access to the other person's voice during calls. On many phones only your microphone (or the speakerphone echo) is captured. Try the audio sources and the speakerphone option in Settings.
- Google Play does not allow this accessibility use, so distribute through GitHub only.
- Uninstalling MSZ Helper deletes the recordings.
- Record calls only with the other person's consent. The law differs by country.
