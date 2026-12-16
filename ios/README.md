# MyScoutee for iPhone

The Xcode project targets iPhone on iOS 16.4 and newer. It uses the same
Angular submodule as the Android and Huawei builds. Preparation bundles
the Angular entry point, lazy modules, styles, fonts and startup artwork.
WKWebView loads this local document with the selected server origin.
The app still needs the backend for accounts, live content, media and chat.

## Build and run

Use a Mac with a current Xcode and an installed iOS simulator runtime.
Install Python 3.9 or newer and the Node.js and npm versions required by
`android/myscoutee-frontend/package.json`. From the mobile repository root run

```sh
git submodule update --init --recursive
./ios/prepare.sh prod
./ios/test.sh
open ios/MyScoutee.xcodeproj
```

Select the MyScoutee scheme and an iPhone simulator. Run with Command-R.
Preparation is required after a fresh checkout, a frontend or configuration
change, or removal of `ios/build`. The project resolves Firebase, Google Sign-In
and Facebook SDKs with Swift Package Manager. Generated resources stay under
`ios/build`. Run the platform builds one at a time because they share npm
dependencies and the Angular production output.

The `local`, `dev` and `prod` arguments read the matching existing
`android/.env.*` profile. To override the origin for just this build use

```sh
MOBILE_ORIGIN=https://dev.example.org ./ios/prepare.sh dev
```

Only loopback HTTP in the local profile is accepted. An iPhone's localhost
is the phone. For hardware testing use a reachable HTTPS server. The simulator
can use the Mac's localhost. A debug build can open the bundled app without
a Firebase plist. Native Google and Facebook login and push require configuration.

## Configure Firebase and Apple

1. Register an iOS app with bundle ID `com.myscoutee.mobile` in the
   [Firebase project](https://firebase.google.com/docs/ios/setup) used by the
   deployment. Enable Google login if needed. Put the downloaded file at
   `ios/GoogleService-Info.plist`. Preparation checks the bundle ID and
   generates the Google callback URL from the matching reversed client ID.
2. For Facebook Limited Login, register the same bundle ID in the Meta app.
   Put its `FacebookAppID` and `FacebookClientToken` strings in a local
   `ios/Facebook.plist` dictionary. Keep the Facebook app secret on the server.
   The native bridge passes the identity proof to the existing Firebase
   web session. Email login uses the existing Angular flow.
3. Enable Push Notifications on the Apple App ID. In Xcode select the
   signing team under Signing & Capabilities and use a provisioning profile
   with push enabled. The project includes the push capability and
   `aps-environment` entitlement. Debug uses development. Release uses production.
4. Run `./ios/prepare.sh prod` again, then build and sign the app. Release
   requires the Firebase plist and an HTTPS origin. Installing the app does
   not automatically ask the user to grant notification permission.
5. The APNs key can be configured later. In Apple Developer create a push
   authentication key with the appropriate environment access. Upload the
   private `.p8` in Firebase Console under Project settings → Cloud Messaging
   → Apple app configuration → APNs authentication key. Provide the Key ID
   and Apple Team ID. See the [Firebase setup guide](https://firebase.google.com/docs/cloud-messaging/ios/get-started).
   Keep the private key out of Git and out of the app. Adding the APNs key
   in Firebase does not require rebuilding an already configured and signed app.

The device registers with APNs after permission is granted. The app supplies
that token to Firebase Messaging and sends the resulting FCM registration
token to MyScoutee with platform `ios-native`. The updated backend uses its
existing Firebase credentials and adds an Apple alert and sound. Deploy the
updated backend before testing actual delivery. No new server secret is needed
for APNs. The user can disable registration in the existing device settings.

## Test coverage and hardware checks

`./ios/test.sh` runs the Swift syntax check and portable Swift tests, JavaScript
bridge tests, and checks for configuration, project membership and the bundled
application. These checks also run on Linux with Swift installed. On macOS
the script additionally builds the simulator app with Xcode.

| Check | What to verify |
| --- | --- |
| Simulator | Open the app and check the Angular interface, login callbacks with configured providers, chat over WebSocket, file selection and the share sheet. |
| Location | Choose a simulated location, grant or deny permission, and return from Settings. Check real GPS movement and reduced accuracy on an iPhone. The app requests location only while in use via WebKit geolocation. |
| Camera and microphone | Use a real iPhone to scan a ticket and join a call. Check camera preview, audio in both directions, denied permissions and release of both devices after the call. |
| Notifications | Grant permission in MyScoutee. With the app in the background, inject the sample below and tap it. Foreground banners are suppressed while the app handles live updates. |
| End-to-end push | Use a signed iPhone and the configured Firebase project. Send a real event to the same account on iPhone, Android and Huawei. Check background and locked-screen delivery, token rotation, opt-out and return from Settings. Verify production delivery separately in TestFlight. |

From the mobile repository root, with one booted simulator and the app installed,
run

```sh
xcrun simctl push booted com.myscoutee.mobile ios/Tests/notification.apns
```

This injects a local payload and bypasses Firebase and APNs. It cannot verify
the key or server delivery. Some [simulator configurations](https://developer.apple.com/documentation/xcode-release-notes/xcode-14-release-notes/)
also support the APNs sandbox.
