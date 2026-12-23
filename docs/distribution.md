# Distribution

## Context

Showvie needs a way to reach users. It's free, as [free-app.md](free-app.md) describes, so it doesn't need a store that takes payments.

[Orion Store](https://github.com/RookieEnough/Orion-Store) is an open-source Android store that installs apps from their GitHub, GitLab or Codeberg releases. When an app is submitted, Orion Store takes its icon and screenshots from the app repository's fastlane folder.

## Decision

Showvie is distributed through Orion Store, from releases on its GitHub repository. It isn't on Google Play, and the app doesn't refer to Google Play.

The repository keeps the fastlane files Orion Store reads, showing Showvie's own branding:

- `fastlane/metadata/android/en-US/images/icon.png`
- `fastlane/metadata/android/en-US/images/phoneScreenshots/`

Other fastlane files, such as descriptions and feature graphics, aren't kept, because Orion Store doesn't use them.

## Consequences

- A change to the app's icon or look also updates the fastlane icon and screenshots.
- Each release is a GitHub release with the APK, built from the source in the repository.
