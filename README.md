# Aura-X-Press · Android app

Android app (phone, tablet, Android TV / smart board) for the **Aura-X-Press** classroom quiz system by Auratron Technologies:
teachers, management, parents and the class display all use this one app. It opens your school's Aura-X-Press server and adds
WhatsApp OTP autofill, class-display (TV) mode and CSV import/export.

## Get the APK
**[Releases → "Aura-X-Press app - build N"](../../releases/latest)** → download `AuraXPress-2.0.N-test.apk` on the phone → open it →
allow *Install unknown apps* once → **Install**. Works on Android 5.0 and newer (phones, tablets, Android TV boxes).
On old devices, update **Android System WebView** from the Play Store if the app opens to a blank page.

First start asks for the school server address, for example `http://192.168.1.50:8080`
(the Aura-X-Press school server must be running - it is not in this repo).

## How the APK is built
Every push to `main` that changes `android/` builds the app automatically on GitHub (*Actions → Build APK*, about 5 minutes)
and replaces the APK on the Releases page. To build again without a change: *Actions → Build APK → Run workflow*.
Each build number goes up by one, so a new APK installs over the old one.

To build on a PC instead: open the `android` folder in Android Studio → *Build → Build APK(s)* (see `android/README.md`).

## Real release signing (needed before Play Store and for WhatsApp autofill)
The `-test.apk` is signed with a test key. For the real one:
1. In Android Studio: *Build → Generate Signed App Bundle or APK → Create new…* keystore `auraxpress-release.jks`.
   **Keep this file and its passwords safe and private - all future updates must use the same key.**
2. Turn the file into text: `base64 -w0 auraxpress-release.jks` (Linux/Mac) or `certutil -encode auraxpress-release.jks out.txt` (Windows, remove the BEGIN/END lines).
3. GitHub → this repo → *Settings → Secrets and variables → Actions → New repository secret*, add four secrets:
   `RELEASE_KEYSTORE_BASE64` (the text from step 2), `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`.
4. Run the workflow again. The Releases page then also has `AuraXPress-2.0.N.apk` (signed with your key).
5. Get the WhatsApp signature hash for that key: `sh android/whatsapp_signature_hash.sh auraxpress-release.jks <alias>`.

## Folders
```
android/                   Android Studio project (Kotlin, app ID com.auratron.auraxpress)
.github/workflows/         the automatic APK build
```
