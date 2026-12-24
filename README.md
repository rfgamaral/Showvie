![Version](https://img.shields.io/github/v/tag/trakt/showly?label=version)
![Build](https://img.shields.io/github/actions/workflow/status/trakt/showly/android.yml?branch=master)
[![RB Shield](https://shields.rbtlog.dev/simple/com.michaldrabik.showly2)](https://shields.rbtlog.dev/com.michaldrabik.showly2)
[![Crowdin](https://badges.crowdin.net/showly-android-app/localized.svg)](https://crowdin.com/project/showly-android-app)
[![Crowdin](https://badges.crowdin.net/showly-ios-app/localized.svg)](https://crowdin.com/project/showly-ios-app)

[![Twitter](https://img.shields.io/twitter/follow/AppShowly?style=social)](https://twitter.com/AppShowly)

# Showly available on iOS 🍎

I am happy to announce that starting Jan 2025, Showly is available on iOS!

Check AppStore link below to jump straight into action.

# Showly

<img src="https://github.com/user-attachments/assets/b31c6ce6-7257-4c90-a13b-b12603e105a9" align="left" width="180" hspace="0" vspace="80" />

Showly is a modern TV Shows and Movies tracking app.

The OSS version for Android available in this repo is completely free of all Google services.

<a href="https://play.google.com/store/apps/details?id=com.michaldrabik.showly2"><img
    alt="Get it on Google Play"
    height="80"
    src="https://github.com/user-attachments/assets/3e49d1b3-1046-4e76-ad50-dfd859c23f3a"/></a>
&nbsp;&nbsp;
<a href="https://apt.izzysoft.de/packages/com.michaldrabik.showly2"><img
    alt="Get it at IzzyOnDroid"
    height="80"
    src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png"/></a>
&nbsp;&nbsp;
<a href="https://apps.apple.com/us/app/6739016219"><img
    alt="Get it on App Store"
    height="80"
    src="https://github.com/user-attachments/assets/f43c7c55-01d8-4ac3-99dd-ca8e0f574283"/></a>

## Screenshots

<div>
   <img src="https://github.com/user-attachments/assets/84f00049-6593-4cb6-bbe3-9cff7ffd313f" width="160" alt="Screenshot 1">
  &nbsp;&nbsp;
   <img src="https://github.com/user-attachments/assets/81dcb5a1-0db0-40bd-bba4-0bb82fbc7a4e" width="160" alt="Screenshot 2">
  &nbsp;&nbsp;
   <img src="https://github.com/user-attachments/assets/a6959690-57d0-40c9-a2e3-f02216aacc71" width="160" alt="Screenshot 3">
  &nbsp;&nbsp;
  <img src="https://github.com/user-attachments/assets/255505c5-ddc4-4ae6-b130-1ef47057e9b8" width="160" alt="Screenshot 4">
</div>

## Issues & Contributions

Feel free to post problems with the app as GitHub [Issues](https://github.com/trakt/showly/issues).

Features ideas should be posted as new GitHub [Discussion](https://github.com/trakt/showly/discussions).

Pull requests are welcome. Remember about leaving a comment in the relevant issue if you are working on something.

## Dev Notes

The codebase has been around for a few years now and it grew a bit rusty.
A few things surely could be addressed:

- Overall architecture should be simplified and refactored into a more strict feature-based one
- The single responsibility principle is broken and should be refactored in a few places like some of the Use Cases
- Retrofit could be replaced in favor of Ktor Client
- Jetpack Compose migration (although there is no **_real_** benefit of it currently from end-user point of view)
- Add more unit tests to complete the suite and increase coverage

## Translations

Want to help translating Showly into your native language? Spotted a mistake?<br>
Join the CrowdIn project which is used to manage translations:<br>

Android: https://crowdin.com/project/showly-android-app <br>
iOS: https://crowdin.com/project/showly-ios-app <br>

Translations status for 20 Jan 2025:

iOS:

![image](https://github.com/user-attachments/assets/e09f6a03-6c90-43fa-8f91-f17de80e1d84)

Android:

![image](https://github.com/user-attachments/assets/24736105-a9be-49ef-864e-b4f2624671f6)

## FAQ

1. **Can I watch/stream/download shows and movies with the Showly app?**

   No, that is not possible. Showly is a progress tracking type of app - not a streaming service.

2. **I'm a user from India. I can't see any images and also encounter errors!**

   There is a known issue with TMDB API being blocked by Indian gov.
   For more details and a possible solution please see the thread here:
   [https://www.themoviedb.org/talk/65d226e5c433ea0187b5b958#65d2dd5128d7fe017c34e9b5](https://www.themoviedb.org/talk/65d226e5c433ea0187b5b958#65d2dd5128d7fe017c34e9b5)

3. **The Show/Episode/Movie I'm looking for seems to be missing. What can I do?**

   Showly uses [Trakt.tv](https://trakt.tv) as its main data source.
   If something is missing please use "Import Show" / "Import Movie" option located at the bottom of Trakt.tv website.
   It's also possible to contact Trakt.tv support about any related issue.

## Contact

Twitter: https://twitter.com/AppShowly

Landing Page: www.showlyapp.com

Email: showlyapp@gmail.com

## Building from source

You'll need JDK 21 and Android SDK Platform 37. Set `ANDROID_HOME` to your Android SDK directory. Android Studio is optional.

1. Clone the repository and open a terminal in the project root.
2. Add your [TMDB API Read Access Token (v4)](https://www.themoviedb.org/settings/api) to `local.properties` in that directory. Create the file if needed.

   ```properties
   tmdbApiKey="your TMDB read access token"
   ```

3. Run `./gradlew :app:assembleDebug` to build the APK. Gradle signs it with the included `app/debug.keystore`.

Run `./gradlew testDebugUnitTest ktlint` for unit tests and lint checks. The build and tests work without an MDBList account.

### Testing MDBList locally

Debug builds can use a local redirect with an explicit port. Release builds require an HTTPS redirect on a domain you control.

To test sign-in locally, you'll need `adb` from Android SDK Platform-Tools and an emulator or a device connected via USB.

Use a test account. Sync can change your MDBList data, and comments you post are public.

1. Register a [Public PKCE app](https://mdblist.com/developer) with `http://127.0.0.1:8000/mdblist/` as the redirect URI, including the trailing slash. Showvie requests the `write` scope.
2. Add your client ID and the same redirect URI to `local.properties`.

   ```properties
   mdblistClientId="your MDBList client ID"
   mdblistRedirectUri="http://127.0.0.1:8000/mdblist/"
   ```

3. From the project root, start the JDK's web server for the [sign-in page](website/public/mdblist/index.html). Leave it running while you sign in.

   ```sh
   cd website/public
   jwebserver -p 8000 -o none
   ```

4. In a second terminal at the project root, forward the device's port to your computer and install the debug build.

   ```sh
   adb reverse tcp:8000 tcp:8000
   ./gradlew :app:installDebug
   ```

5. In Showvie, go to **Settings → Connect to MDBList** and approve access in the browser. If the browser stays open, tap **Open Showvie**. If Android asks which app to open, choose the gray Showvie icon.

Once you're signed in, stop the server with Ctrl+C and run `adb reverse --remove tcp:8000`.

### Publishing a fork with MDBList support

If you distribute an independent app, use your own application ID, signing certificate, and domain.

1. Register a [Public PKCE app](https://mdblist.com/developer) with an HTTPS redirect on your domain. Set `mdblistClientId` and `mdblistRedirectUri` in `local.properties` to the registered values.
2. Serve the [return page](website/public/mdblist/index.html) at that URL. Use your own fallback scheme in the page, the Android manifest, and `MdbListSession` so the browser opens the right app when Showvie is also installed.
3. Publish [`assetlinks.json`](website/public/.well-known/assetlinks.json) at `/.well-known/assetlinks.json` on the same host. Replace Showvie's entries with your application ID and the SHA-256 fingerprint of your signing certificate.
