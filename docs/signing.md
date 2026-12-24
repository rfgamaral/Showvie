# Signing

## Context

Android only installs an update when it's signed with the same key as the installed app, so a lost or replaced release key cuts existing users off from updates. App Links also check each build's signing certificate against the website's `assetlinks.json`.

## Decision

Showvie signs release builds with one PKCS12 keystore, kept at `app/release.keystore` with its alias and password in `app/keystore.properties`. Git ignores both files, and they never enter the repository. A backup of the keystore and its password is kept outside the repository.

Gradle signs debug builds with the included `app/debug.keystore` and Android's standard debug alias and password. The key is public so contributors can build and test App Links without access to release credentials. Only release builds require `app/keystore.properties`.

The SHA-256 fingerprints of the release key and of the debug key are listed in `website/public/.well-known/assetlinks.json`, as [website.md](website.md) describes.

## Consequences

- Every release, from any machine, has to be signed with this same keystore.
- Showvie's domain recognizes both the debug and release certificates. [Local MDBList testing](../README.md#building-from-source) uses the browser fallback without domain verification.
- The workflow templates run the debug unit tests for all modules so the API, sync and backup checks stay included as the module list changes.
- CI doesn't build Showvie yet. The workflows in `.github/` run on pushes to `master` and decrypt secrets Showvie doesn't have. Building releases on CI needs the release keystore, alias and password as GitHub Secrets, written back to `app/release.keystore` and `app/keystore.properties` before the build. The alternative is encrypting those files into the repository with only the passphrase as a secret, which leaves their safety to the passphrase once the repository is public.
