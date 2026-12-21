# Building and signing

## Debug (development)

Use JDK 17 and Android SDK platform 35:
`./gradlew :app:assembleDebug :app:testDebugUnitTest` (Windows: `gradlew.bat`).

The Android debug signing key is generated on the development machine. This is intentional: no official signing material is committed.

## Release

Set the environment variables below privately in your terminal or CI secret configuration:
- `BOOX_KEYSTORE_PATH`: absolute path to the private signing keystore
- `BOOX_KEYSTORE_PASSWORD`: keystore password
- `BOOX_KEY_ALIAS`: signing alias
- `BOOX_KEY_PASSWORD`: key password

Run `./gradlew :app:testDebugUnitTest :app:assembleRelease`. The output is in `app/build/outputs/apk/release/`. Without those variables Gradle produces an unsigned release APK, not an official distributable build. Always verify the signed APK before publishing. To preserve user data across upgrades, use the same package ID, stable signing certificate and nondecreasing versionCode.

The project owner keeps the private upgrade key separately. Never commit any keystore or password, including test signing credentials. For official releases, publish only the signed APK in GitHub Releases, not its signing material.

## GitHub Actions

The Android CI workflow is temporarily manual-only (`workflow_dispatch`) while GitHub Actions access is locked. Commits and pull requests do not automatically trigger cloud builds. The owner can run CI manually when GitHub resolves the account restriction. In the meantime, build and sign locally using the instructions above, then attach the verified APK to a GitHub Release. Release publication stays manual; never commit the private signing key.

## Validation checklist

- MP3/M4A, sample track, offline access and album art
- Multiple folders and permission recovery
- Favorites/playlist and updates preserving user data
- Seek, pause, background playback, Bluetooth, sleep timer
- Text size, effects and responsive layout on real E-Ink devices
- Verify release signing with Android SDK `apksigner verify --print-certs`
