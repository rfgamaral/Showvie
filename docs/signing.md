# Signing

## Context

Android only installs an update when it's signed with the same key as the installed app, so a lost or replaced release key cuts existing users off from updates. App Links also check each build's signing certificate against the website's `assetlinks.json`.

## Decision

Showvie signs release builds with one PKCS12 keystore, kept at `app/release.keystore` with its alias and password in `app/keystore.properties`. Git ignores both files, and they never enter the repository. A backup of the keystore and its password is kept outside the repository.

Gradle signs [preview and debug builds](builds.md) with the included `app/debug.keystore` and Android's standard debug alias and password. The key is public so contributors can build and test App Links without access to release credentials. Only release builds require `app/keystore.properties`.

The Release Android App workflow on GitHub signs with the same keystore, kept with its passwords as GitHub Secrets. The alias is written in the workflow instead, because it's also the app's name and GitHub hides a secret's value everywhere in the logs. Before publishing, it checks that the APK's certificate is the release one in `assetlinks.json`.

The SHA-256 fingerprints of the release key and of the debug key are listed in `website/public/.well-known/assetlinks.json`, as [website.md](website.md) describes.

## Consequences

- Every release, from any machine, has to be signed with this same keystore.
- Showvie's domain recognizes both the debug and release certificates. [Local MDBList testing](../README.md#building-from-source) uses the browser fallback without domain verification.
- The Release Android App workflow runs the debug unit tests for all modules, so the API, sync and backup checks stay included as the module list changes.
- Replacing the release key also means replacing the GitHub Secrets and the fingerprint in `assetlinks.json`. Until they match, the workflow doesn't publish.
