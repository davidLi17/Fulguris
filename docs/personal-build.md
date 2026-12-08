# Fulguris 自用版

This fork is a separate distribution of Fulguris. The original application,
credits, copyright notices, `LICENSE`, `LICENSE-MPL-2.0` and `LICENSE-CPAL-1.0`
remain in the source tree. The original in-app attribution is retained.

## Release identity

- Application label: `Fulguris 自用版`
- Application ID: `org.fulguris.personal.full.fdroid`
- Variant: `slionsFullFdroidRelease`
- Version: `26.12.8-lhg` (`2026120801`)
- Source and signed downloads: <https://github.com/davidLi17/Fulguris/releases>

The application ID is separate from all official Fulguris distributions, allowing
both applications to be installed together. This build uses the existing complete
F-Droid source set and does not include the Firebase integrations.

## Build

Initialize the pinned `Preference`, `AppIntro`, `AutoTest` and `l10n` submodules.
Use the checked-in Gradle wrapper (8.14.3), JDK 21, the project's Java/Kotlin 17
toolchain, Android platform 36 and Android build tools. On Windows, the build can
run in WSL2 Ubuntu. Keep its build directory on the Linux file system and ensure
`gradlew` uses LF line endings and is executable.

```sh
python3 scripts/tools/build.py --build-type personalRelease
```

This command assembles only `slionsFullFdroidRelease`. It does not run device
tests or the lint tasks. The unsigned output is under
`app/build/outputs/apk/slionsFullFdroid/release/`.

Align the unsigned APK using Android `zipalign -P 16`, then sign it with
`apksigner`. Keep the private signing keystore and password outside the repository;
use that same keystore for all future updates. Verify the signature, ZIP alignment,
application ID and label before uploading the signed APK to a release. Never
commit a private key or its password.

## Verification scope

The initial personal release is checked by compilation and APK metadata,
signature, archive and alignment verification. UI behavior on phones and tablets
is intentionally left for the user to try after installation. No emulator,
AI-driven UI testing, full test suite or lint suite is part of this delivery.

Android reserves gestures at the screen edges for system navigation. Its transient
system bars may appear in response to those gestures even in immersive mode:
<https://developer.android.com/develop/ui/views/layout/immersive>.
