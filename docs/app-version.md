# App version

## Context

Android treats an install as an update by its `versionCode`, and installs a build with the same `versionCode` over an existing one. The `versionName` is the label users see.

## Decision

Showvie's `versionName`, in `versions.gradle`, started at 1.0.0. It changes only when a new version is released publicly, and stays as it is between releases.

The build works out the `versionCode` from it: major × 10000 + minor × 100 + patch, so 1.2.3 becomes 10203. There's a single number to change, and the code tells which version it belongs to.

The What's New notes in `app/src/main/assets/release_notes.txt` describe the next public release, and are published as its GitHub release notes. Until a change is added after a release, they still describe that release.

## Consequences

- Development and test builds install over each other without changing the version.
- Every public release has a higher `versionCode` than the one before it.
- Minor and patch can't go above 99. The build stops if they do, because the codes would overlap with a later version's.
