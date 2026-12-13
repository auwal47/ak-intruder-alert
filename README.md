# AK INTRUDER ALERT
Android security app by **Ak Auwal** — Kotlin, native, Android 8.0+ (API 26).
Phone: +2349168041310 · Website: https://ak-auwal-app-store.onrender.com

## What it does
- Password/PIN app lock (PBKDF2-HMAC-SHA256, random salt, stored in AES-256 EncryptedSharedPreferences).
- Wrong password → growing lockout (5th failure: 30 s … max 5 min) **and** a 5/10/15 s front-camera video clip (CameraX, video only).
- A red **REC** indicator is shown while recording.
- Clips are saved only in app-private storage, listed by date/time, with thumbnail, duration, size, play, delete, storage usage, and "export all to a folder you pick".
- Forgotten password → recovery key shown once at setup.
- No INTERNET permission: nothing can be uploaded.

## Honest limitations (Android rules, not bugs)
- Recording works **only while this app's lock screen is on screen.** Android does not allow apps to use the camera from the background, and this app does not try to bypass that. It does NOT lock other apps or the phone.
- If the app is uninstalled or its data cleared, recordings and the password are gone. If you lose BOTH password and recovery key, the only fix is Settings → Apps → AK INTRUDER ALERT → Clear data (this deletes recordings).
- Lockout timing uses the phone clock; changing the clock can shorten a lockout.

## Build the APK with GitHub (no PC tools needed)
1. Create a free account at github.com, tap **New repository** (name: `AKIntruderAlert`, Public or Private).
2. Upload ALL files from this folder, keeping the folder structure (`.github/workflows/build-apk.yml` must stay in place). On a phone, easiest is to unzip, then use the GitHub website "Add file → Upload files" (hidden `.github` folder may need a file manager that shows hidden files) — or use a computer once.
3. Open the **Actions** tab → **Build AK Intruder Alert APK** → **Run workflow** (it also runs on every push to `main`).
4. When it turns green (about 5–8 min), open the run → **Artifacts** → download **AK-Intruder-Alert-debug-apk**, unzip, install `app-debug.apk` (allow "Install unknown apps" for your browser/file manager).
5. If it turns red, open the failed step and send me the red error text.

Android Studio also works: File → Open → select this folder.
The workflow runs the unit tests first (`gradle testDebugUnitTest`), then `assembleDebug`.

## Test status
| Item | Status |
|---|---|
| Unit tests for hashing, lockout, recovery key, password rules (`app/src/test`) | Written. Run automatically by GitHub Actions. **Not yet run by me.** |
| Gradle compile / APK build | **Not compiled yet.** |
| Everything on a real phone (camera recording, thumbnails, playback, export, permission flows, background photo layout, animations) | **Not tested on a real phone.** |
