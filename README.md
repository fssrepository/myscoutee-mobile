# MyScoutee Mobile

Platform projects for packaging the MyScoutee frontend as installable mobile apps.
Each platform lives in its own directory and can be built independently.

| Platform | Project | Status |
| --- | --- | --- |
| Android | [`android/`](android/) | WebView app with the Angular frontend bundled into the APK/AAB |
| iOS | [`ios/`](ios/) | iPhone app with WKWebView, native sign-in and Firebase push through APNs |
| Huawei | [`huawei/`](huawei/) | Android WebView app for AppGallery with Huawei Push Kit |

The Android project tracks the frontend as a Git submodule. Its Gradle build
compiles that frontend and packages the generated files into the app. The app
then renders the bundled frontend locally and sends its `/api` requests to the
MyScoutee backend at the same HTTPS origin. It does not load the website as a
remote page.

See the [Google Play build instructions](android/README.md),
[iOS build and APNs setup](ios/README.md) and
[AppGallery build and Push Kit setup](huawei/README.md).

## WebView update notices

Each installed app identifies its distribution channel and positive integer build in its existing WebView user agent. The API can return `X-MyScoutee-Mobile-Build` on an ordinary response such as deployment configuration, login or profile. For example, an APK with `MyScouteeBuild/apk/2` can receive `apk/3`. There is no polling, new endpoint, profile field or push delivery. A resumed WebView learns of changes on its next successful API response.

Increment Android `versionCode` or the iOS `CURRENT_PROJECT_VERSION` for every distributed native build, including native-only fixes. Keep the numbers increasing across marketing versions. The web build ID and marketing version do not trigger notices.

| Distribution | Server setting | Notification opens |
| --- | --- | --- |
| Direct Android APK | `MOBILE_APK_BUILD` | Latest public GitHub mobile release |
| Google Play installation | `MOBILE_PLAY_BUILD` | Google Play listing for this application ID |
| AppGallery build | `MOBILE_HUAWEI_BUILD` | AppGallery listing for this application ID |
| iOS | `MOBILE_IOS_BUILD` | App Store listing for the configured Apple ID |

Once a build is available to everyone on a channel, run the signed partial deployment with `profilemanagement` selected and `LAB_MOBILE_BUILDS=apk=2` for direct APK build 2. Use `play`, `huawei` or `ios` for store releases. The API reads these per-channel overrides from its read-only update directory. Omitted channels retain their values. Zero disables a channel. The environment settings above supply defaults for installations without overrides. Uploading an APK or rolling out a web release alone leaves these settings unchanged. For iOS, set `IOS_APP_STORE_ID` to the numeric App Store Connect Apple ID when running `./ios/prepare.sh prod`. The app skips the notice if its listing is missing.

The app posts a quiet local notification once per newer build when system notifications are allowed. The update check does not ask for permission or interrupt the WebView. Tapping the notice opens the distribution page. The response cannot supply notification text or a destination URL. Existing installations without this feature need one manual or store update first.
