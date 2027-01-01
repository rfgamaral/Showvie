# Builds

## Context

Android turns off many optimizations in an app that allows debugging, so it runs slower than the one users install. Judging a feature or a fix in such a build is misleading. A release build is a fair test, but it needs the release key and replaces the installed app.

## Decision

Showvie has three build types:

| | Preview | Debug | Release |
| --- | --- | --- | --- |
| Use it for | Everyday development | Debugging | Publishing |
| Debugging allowed | No | Yes | No |
| Code shrunk and optimized by R8 | Yes | No | Yes |
| Catalog refresh times | Same as Release | Shorter | Days or hours |
| Logs | Everything except network requests | Everything | None |
| Tips | Hidden at first | Hidden at first | Shown |
| What's New after an update | No | No | Yes |
| Developer section in Settings | Shown | Shown | Hidden at first |
| Signing key | Debug | Debug | Release |
| Application ID | `app.showvie.debug` | `app.showvie.debug` | `app.showvie` |
| Name and icon | Showvie, gray | Showvie, gray | Showvie, color |

- **Preview** is the default. Use it to develop features, fix bugs, and judge how the app looks, feels and performs.
- **Debug** is for finding the cause of a crash, or for when Preview and Release aren't enough: attaching a debugger, reading network requests, or inspecting the layout or database.
- **Release** is for publishing, which the workflow in [app-version.md](app-version.md) does. Build it locally only to check something that depends on the release key or application ID.

Preview and Debug share an application ID and key, so either one installs over the other and keeps its data. When Preview crashes, Debug can look into it with the same library.

Preview is a development build that runs as fast as Release, so it keeps every development tool that doesn't slow the app down. Logs stay on because the app catches many errors and only logs them, so a failure would otherwise leave no trace. Network logs, Android's StrictMode checks and shorter refresh times stay in Debug, because their extra work would skew how Preview performs. [Settings](settings.md#developer) brings back tips and opens What's New in any build.

Preview copies Release's build settings and changes only its application ID, icon and key, so a new Release setting reaches Preview too. It also accepts a [local sign-in redirect](website.md), which Release rejects. Modules other than `app` have no Preview of their own, so Preview uses their Release version.

Unit tests and tests on a device run against Debug.

## Consequences

- Preview and Debug can't be installed at the same time. Release stays separate, with its own data. [Sync](sync.md) or a [backup](backups.md) brings a library over.
- Android's app info shows which one is installed: the version ends in `-preview` or `-debug`.
- Release opens the same [sign-in return link](website.md) as Preview and Debug. When two apps are verified for it, Android opens the [most recently installed](https://developer.android.com/training/app-links/add-applinks) one, and sign-in only works in the app that started it. Install an app last to sign in to it.
- Problems that only appear in optimized code, such as a missing R8 rule, show up during development instead of after a release.
- Preview takes longer to build than Debug, because R8 processes the whole app after every code change.
- Crash reports from Preview and Release have shortened names. `retrace`, from the Android SDK, restores them with the `mapping.txt` that the same build writes to `app/build/outputs/mapping/`. Reproducing the crash in Debug avoids this.
- Code that checks `BuildConfig.DEBUG` treats Preview like Release. What Preview and Debug share checks the injected `isDevelopment`, so tests can cover Release too. Only the app class checks `IS_DEVELOPMENT` directly.
