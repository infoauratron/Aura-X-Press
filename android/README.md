# Aura-X-Press Android app (APK)

One app for **teachers, management, parents and the class display**. It opens your school's
Aura-X-Press server inside the app and adds what a browser cannot do:

- **WhatsApp OTP that fills itself in** (zero-tap / one-tap, Meta's official OTP SDK)
- remembers the **school server address** (asked once on first start)
- **class-display mode** on a TV box, smart board or projector phone (screen stays on, full screen)
- CSV import from the phone and CSV export to *Downloads/Aura-X-Press*
- also installs on **Android TV** (shows in the TV launcher)

## Get the APK
The easiest way: GitHub builds it automatically on every change - download it from the repo's **Releases** page
(see the README at the top of the repo).

The `-test.apk` builds all use one test key that GitHub keeps between builds, so a newer test APK installs over
the older one. If nothing is built for 7 days GitHub forgets that key and the next build gets a new one: then
Android says *"App not installed"* - uninstall the old Aura-X-Press app once and install the new one.
The real release key (see the repo README) does not have this problem.

## Build the APK on a PC instead (about 10 minutes)
1. Install **Android Studio** (2025.1 or newer).
2. *File → Open* → choose this `android` folder. Wait for "Gradle sync" to finish (first time downloads ~1 GB).
   If Android Studio offers to upgrade the Android Gradle Plugin, accept.
3. Test APK: *Build → Build App Bundle(s) / APK(s) → Build APK(s)* → `app/build/outputs/apk/debug/app-debug.apk`.
4. Release APK for schools: *Build → Generate Signed App Bundle or APK → APK* → create a keystore
   (`auraxpress-release.jks`, alias `auraxpress`) → **keep the keystore and passwords safe**: every update must be
   signed with the same key, and WhatsApp autofill is bound to it.

Optional: pre-fill your server so schools never type it - in `app/build.gradle.kts` set
`buildConfigField("String", "DEFAULT_SERVER", "\"https://auraxpress.yourschool.in\"")`.

## WhatsApp autofill (after you have the release keystore)
1. Get the app's 11-character signature hash: `sh whatsapp_signature_hash.sh auraxpress-release.jks auraxpress`
2. In Meta WhatsApp Manager create an **AUTHENTICATION** template (e.g. `auraxpress_login_otp`) with an
   OTP button of type **zero_tap** (it falls back to one-tap / copy-code automatically), with
   `package_name` = `com.auratron.auraxpress` and `signature_hash` = the value from step 1.
3. Put the template name, phone-number ID and access token in the server's `config.json`
   and set `"otp_mode": "whatsapp"` (see the main README).

Without this the login still works: teachers copy the code from WhatsApp, or in demo mode the code is shown on screen.

## Class display on a TV / smart board
Install the APK on the Android TV box or smart board → connect to the school server → a teacher signs in once →
*More → Use this device as a class display* → choose the classroom device. From then on the screen opens straight
into the class display. (Any browser works too: open `http://<server>/app/#/display`.)
