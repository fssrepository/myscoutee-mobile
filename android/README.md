# Android app

This is an independently buildable Android project. It compiles the MyScoutee
Angular frontend and embeds the resulting static files in the APK/AAB. The app
serves those files from its bundled assets; API and WebSocket requests use the
origin selected by the Android build profile. The origin is configuration, not
an Android source-code constant.

## Prerequisites

- Android SDK platform 36 and a compatible Android SDK Build Tools installation
- JDK 17 or newer
- Node.js and npm versions allowed by `myscoutee-frontend/package.json`

## Build

From this directory:

```sh
git submodule update --init --recursive
./gradlew assembleLocalDebug
```

The app's frontend is packaged once per Gradle build and served from the APK.
`local`, `dev` and `prod` are Android product flavors. The flavor in the task
name selects its matching `.env` file beside this README: `assembleLocalDebug`
loads `.env.local`, `assembleDevDebug` loads `.env.dev`, and so on. Each file
contains one `MOBILE_ORIGIN` entry. For example:

```sh
./gradlew installLocalDebug -Pmobile.origin=http://localhost:18080
adb reverse tcp:18080 tcp:18080
./gradlew bundleProdRelease -Pmobile.origin=https://api.example.test
```

Normally, leave off `-Pmobile.origin` to use the selected profile's `.env`
value. `-Pmobile.origin` is only a one-build override, useful when testing a
local server on a different port.

The emulator's `localhost` normally refers to the emulator itself. `adb reverse`
forwards that port to the development host; use the port exposed by the running
development server. The local flavor permits HTTP for this loopback setup. Dev
and production flavors require HTTPS.

The Gradle build runs `scripts/build-frontend.sh` before Android compilation.
That script installs the locked frontend dependencies, runs its production
build and copies `prod/` into Android assets. The generated bundle is ignored by
Git.

Release APKs and bundles use the local `keystore.properties` file in this
directory. Set `storeFile`, `storePassword`, `keyAlias` and `keyPassword` there;
`storeFile` is relative to this directory. Keep both that file and the
keystore private. Release tasks fail when the signing configuration is missing.
Then build with `./gradlew assembleProdRelease` for an APK or
`./gradlew bundleProdRelease` for a Play Store bundle. Do not commit signing
keys or credentials.
