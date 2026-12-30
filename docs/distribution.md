# Distribution

## Context

Showvie needs a way to reach users. It's free, as [free-app.md](free-app.md) describes, so it doesn't need a store that takes payments.

[Orion Store](https://github.com/RookieEnough/Orion-Store) is an open-source Android store that installs apps from their GitHub, GitLab or Codeberg releases. During submission, Orion looks for an icon and screenshots in the app's repository.

## Decision

Showvie is distributed through Orion Store, from releases on its GitHub repository. It isn't on Google Play, and the app doesn't refer to Google Play.

Showvie keeps its store images in `metadata/` so [Orion can find them automatically](https://github.com/RookieEnough/Orion-Store/blob/3.5.8/app/src/main/java/com/orion/store/data/Logic.kt#L1984-L1989).

- `metadata/en-US/images/icon.png`
- `metadata/en-US/images/phoneScreenshots/`

[Orion sorts screenshots by their leading number and takes up to eight](https://github.com/RookieEnough/Orion-Store/blob/3.5.8/app/src/main/java/com/orion/store/data/RepoDetect.kt#L159-L173). The files are named `01.png` through `08.png` to preserve the display order.

The first four screenshots use the same captures as the [README](../README.md#screenshots), in the same order. Orion Store gets the full-resolution PNGs from the emulator without the phone frames so the text stays legible.

The other four show a custom list, statistics, Profile and the home screen widget. All eight use the same sample library. They leave out sign-in forms and real accounts, so Profile shows a made-up one.

## Consequences

- A change to the app's icon or look also updates the corresponding images in `metadata/`.
- Each release is a GitHub release with the APK, built from the source in the repository.
