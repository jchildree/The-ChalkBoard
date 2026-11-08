# Android release

Release builds are signed with an upload key that is never committed. Settings come from
environment variables (CI) or `android/local.properties` (local, ignored by git).

## One-time: create the upload keystore

```powershell
keytool -genkeypair -v -keystore chalkboard-upload.jks -alias chalkboard -keyalg RSA -keysize 2048 -validity 10000
```

Keep the .jks and its passwords in a password manager and a second backup. Losing the upload
key means a support request to Google to reset it. Do not put the file in the repo.

## Settings

| Name | Purpose |
|------|---------|
| CHALKBOARD_API_URL | Production API, must start with https:// (release builds fail without it) |
| CHALKBOARD_KEYSTORE_FILE | Absolute path to the .jks |
| CHALKBOARD_KEYSTORE_PASSWORD | Keystore password |
| CHALKBOARD_KEY_ALIAS | Key alias (chalkboard above) |
| CHALKBOARD_KEY_PASSWORD | Key password |
| CHALKBOARD_VERSION_CODE | Integer, must increase every Play upload (default 1) |
| CHALKBOARD_VERSION_NAME | Shown to users (default 0.1.0) |

## Local release build

Add the settings to `android/local.properties`, then from `android/`:

```powershell
.\gradlew.bat :app:bundleRelease
```

Output: `app/build/outputs/bundle/release/app-release.aab`. Without a keystore setting the
bundle is unsigned and Play will reject it.

## CI release

Add these GitHub repo secrets: CHALKBOARD_API_URL, CHALKBOARD_KEYSTORE_BASE64 (the .jks run
through base64), CHALKBOARD_KEYSTORE_PASSWORD, CHALKBOARD_KEY_ALIAS, CHALKBOARD_KEY_PASSWORD.
Then push a tag:

```powershell
git tag v0.1.0
git push origin v0.1.0
```

The workflow builds a signed AAB and attaches it as the `chalkboard-release-aab` artifact.
Version code is the workflow run number; version name is the tag without the v.
