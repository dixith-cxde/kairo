# Release builds

Release APKs are minified (R8) and signed with Kairo's own release key.

## The key (one time)

- Keystore: `~/.android/kairo-release.jks`, alias `kairo`. **Back it up** (with its password) somewhere safe:
  if it's lost, no future update can install over the app; users would have to uninstall first.
- Gradle reads it through `keystore.properties` in the `kairo/` folder (git-ignored):

```
storeFile=/home/<you>/.android/kairo-release.jks
storePassword=...
keyAlias=kairo
keyPassword=...
```

## Build

```
./gradlew :app:assembleRelease --max-workers=2
```

Output: `app/build/outputs/apk/release/app-release.apk`.
The release key differs from the debug key, so the first install over a debug build needs an uninstall (that deletes the app's data).

## Releases on GitHub (Actions)

`.github/workflows/release.yml` builds the signed APK on GitHub and publishes a GitHub Release
`vX.Y.Z` with `kairo-X.Y.Z.apk` attached. **It never commits**: the next version comes from the
latest `vX.Y.Z` tag and is passed to Gradle for that build only (`-PkairoVersionName`,
`-PkairoVersionCode`); versionCode = major×10000 + minor×100 + patch, so it always goes up. The
APK is only a Release asset, never in git. The values in `app/build.gradle.kts` are for local builds.

Start one:

- **Actions → Release → Run workflow**, pick the bump: `minor` (default, 2.8.0 → 2.9.0), `major` (→ 3.0.0) or `patch` (→ 2.8.1).
- Or push to `main` with `[release]` in the commit message (minor) or `[major]` (major).

Other pushes build nothing (saves the free minutes). The tag and Release are made only after the
APK built and its signature checked, so a failed run adds nothing.

### Secrets (one time)

Repository → Settings → Secrets and variables → Actions → New repository secret:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 ~/.android/kairo-release.jks` |
| `KEYSTORE_PASSWORD` | the store password from `keystore.properties` |
| `KEY_ALIAS` | `kairo` |
| `KEY_PASSWORD` | the key password from `keystore.properties` |

With the same key as local builds, a GitHub-built APK installs over a locally built one.
