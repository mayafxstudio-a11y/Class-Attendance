# Android app

A small, locked-down Android shell that opens the Class Attendance site
(`https://mayafxstudio-a11y.github.io/Class-Attendance/`).
Pushing changes to the website updates the app on every phone. No reinstall.

## Build (on GitHub, one-time setup)

1. Repo **Settings > Secrets and variables > Actions > New repository secret**. Add:
   - `KEYSTORE_BASE64`: the text inside `release.jks.base64.txt` (sent privately, never commit it)
   - `KEYSTORE_PASSWORD`: the password sent with it
2. **Actions > Build Android app > Run workflow**.
3. When it finishes, open **Releases** and download `ClassAttendance.apk` on the phone.

Keep the key file and password safe. A later APK only installs over this one if it is signed with the same key.

## Security

- Only internet permission. No camera, storage, contacts, location, SMS.
- Only the app's own https address loads inside the app; other links open in the browser (https only), anything else is blocked.
- No JavaScript bridge to Android, no file or content access, camera/mic/location requests refused.
- HTTPS only with system certificates; certificate errors stop loading.
- No cloud backup of app data; app screen hidden in recent-apps previews.
- The page itself has a strict Content Security Policy: it can only talk to Google Apps Script.
