# 11. Deploy (Play Store build)

Debug APK (personal use): automatic on every push (Actions -> Build APK).

## Signed release bundle (.aab) for the Play Store
1. **Make the repository private** (Settings -> General -> Danger zone -> Change visibility).
2. Actions -> **Create upload keystore** -> Run workflow. Download artifact `upload-key-KEEP-PRIVATE`. Save the files somewhere safe (cloud drive + USB), then delete the artifact.
3. Repo Settings -> Secrets and variables -> Actions -> New secret, add four:
   - `KEYSTORE_BASE64` = contents of `upload.jks.base64.txt`
   - `KEYSTORE_PASSWORD` and `KEY_PASSWORD` = the password in `secrets.txt`
   - `KEY_ALIAS` = `upload`
4. Actions -> **Release AAB (Play Store)** -> Run workflow -> download `app-release.aab`.
5. Upload the .aab in Play Console and enroll in Play App Signing (default).

## Before the first upload
- `applicationId` in `app/build.gradle.kts` (currently `com.mindgate.app`) can never change after upload. Pick a unique one such as `in.yourname.mindgate` now.
- Increase `versionCode` for every new upload.
- Never commit a .jks file (it is in .gitignore).
