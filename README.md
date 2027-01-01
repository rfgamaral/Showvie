# <img src="branding/png/icon-512.png" width="48" align="absmiddle" alt=""> Showvie

Showvie is an elegant companion for your TV shows and movies, with optional [MDBList](https://mdblist.com/) sync.

Keep track of what you've watched, pick up where you left off, and see when new episodes and movies are coming out. Discover what's trending and save anything that catches your eye to your watchlist.

**Free for Android. No ads. No account required.**

<a href="https://github.com/rfgamaral/Showvie/releases/latest"><img src=".github/readme/github-releases.svg" alt="Get Showvie on GitHub Releases" height="48"></a>
&nbsp;
<a href="https://rookieenough.github.io/Orion-Data/app/?id=showvie"><img src=".github/readme/orion-badge.png" alt="Get Showvie on Orion Store" height="48"></a>

## Screenshots

<div>
  <img src=".github/readme/01.png" width="180" alt="Progress">
  &nbsp;&nbsp;
  <img src=".github/readme/02.png" width="180" alt="Discover">
  &nbsp;&nbsp;
  <img src=".github/readme/03.png" width="180" alt="Movie details">
  &nbsp;&nbsp;
  <img src=".github/readme/04.png" width="180" alt="Collection">
</div>

## FAQ

**Can I watch shows and movies in Showvie?**

No. Showvie helps you discover and keep track of what you watch. It doesn't provide streaming or playback.

**How is Showvie different from Showly?**

Showvie is based on Showly, but it connects to MDBList instead of Trakt and has no Premium tier. It also adds rating reminders, lets you resume dropped shows from Progress, and can keep a show in My Shows and on your Watchlist at the same time. Showly's custom images and news section aren't included.

**What do I get by connecting MDBList?**

You can sync your watch history, watchlist, ratings, and custom lists across devices. Connecting also gives you access to ratings from additional sources and community discussions.

**Do I need a paid MDBList account?**

No. Every Showvie feature works with a free account. MDBList [sets limits for each account tier](https://docs.mdblist.com/docs/supporter), so a paid account lets you sync more custom lists and lets Showvie check for changes more often in the background.

**Will connecting MDBList upload my existing library?**

No. You choose whether to export your existing library. New changes sync automatically by default, and you can adjust this in Settings.

**Can I import my data from Showly?**

Yes. In Showly for Android, go to **Settings → Backup & Restore → Export**. Then, in Showvie, go to **Settings → Backup & Restore → Import from Showly** and select the exported file.

You can review your data before importing. Existing entries are preserved. Showly exports only one watch date per movie and episode, so previous rewatches cannot be recovered.

**Can I use my Trakt account?**

No, but you can bring your data over. Export it from Trakt, [import it into MDBList](https://docs.mdblist.com/docs/import_export) under **Preferences → Third-Party Imports**, then connect MDBList in Showvie. This includes your watch history, ratings, watchlist, and lists.

**Can I transfer my library to another device without an MDBList account?**

Yes. Go to **Settings → Backup & Restore**, export your data, and import the backup on your new device. You can also schedule automatic backups.

**What if a show or movie is missing or has incorrect information?**

Showvie gets its catalog from [TMDB](https://www.themoviedb.org/). You can contribute missing titles and corrections directly there.

## Feedback

Questions and ideas are welcome in [Discussions](https://github.com/rfgamaral/Showvie/discussions). If you're suggesting a feature, share a quick example of how you'd use it.

Please report bugs in [Issues](https://github.com/rfgamaral/Showvie/issues). Include your Showvie and Android versions and the steps to reproduce the problem. If it only happens with a particular show or movie, a link to its TMDB page helps.

Before opening a pull request, please talk through the proposed change in an issue or discussion. That way, we can see whether it fits Showvie before you spend time on it.

## Building from source

You'll need JDK 21 and Android SDK Platform 37. Set `ANDROID_HOME` to your Android SDK directory. Android Studio is optional.

1. Clone the repository and open a terminal in the project root.
2. Add your [TMDB API Read Access Token (v4)](https://www.themoviedb.org/settings/api) to `local.properties` in that directory. Create the file if needed.

   ```properties
   tmdbApiKey="your TMDB read access token"
   ```

3. Run `./gradlew :app:assemblePreview` to build the APK. Gradle signs it with the included `app/debug.keystore`.

The preview build is optimized like a release and installs beside it, with a gray icon. To attach a debugger or read network requests, run `./gradlew :app:assembleDebug` instead. It installs over Preview and keeps its data. [Builds](docs/builds.md) explains the differences.

Run `./gradlew testDebugUnitTest ktlint` for unit tests and lint checks. The build and tests work without an MDBList account.

### Testing MDBList locally

Preview and debug builds can use a local redirect with an explicit port. Release builds require an HTTPS redirect on a domain you control.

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

4. In a second terminal at the project root, forward the device's port to your computer and install the preview build.

   ```sh
   adb reverse tcp:8000 tcp:8000
   ./gradlew :app:installPreview
   ```

5. In Showvie, go to **Settings → Connect to MDBList** and approve access in the browser. If the browser stays open, tap **Open Showvie**. If Android asks which app to open, choose the gray Showvie icon.

Once you're signed in, stop the server with Ctrl+C and run `adb reverse --remove tcp:8000`.

### Publishing a fork with MDBList support

If you distribute an independent app, use your own application ID, signing certificate, and domain.

1. Register a [Public PKCE app](https://mdblist.com/developer) with an HTTPS redirect on your domain. Set `mdblistClientId` and `mdblistRedirectUri` in `local.properties` to the registered values.
2. Serve the [return page](website/public/mdblist/index.html) at that URL. Use your own fallback scheme in the page, the Android manifest, and `MdbListSession` so the browser opens the right app when Showvie is also installed.
3. Publish [`assetlinks.json`](website/public/.well-known/assetlinks.json) at `/.well-known/assetlinks.json` on the same host. Replace Showvie's entries with your application ID and the SHA-256 fingerprint of your signing certificate.

## License

Showvie is a modified version of [Showly](https://github.com/trakt/showly) by Michał Drabik, modified since December 2026. Like Showly, it's licensed under the [GPLv3](LICENSE).
