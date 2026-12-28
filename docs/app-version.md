# App version

## Context

Android treats an install as an update by its `versionCode`, and installs a build with the same `versionCode` over an existing one. The `versionName` is the label users see.

## Decision

Showvie's `versionName`, in `versions.gradle`, started at 1.0.0. It changes only when a new version is released publicly, and stays as it is between releases.

The build works out the `versionCode` from it: major × 10000 + minor × 100 + patch, so 1.2.3 becomes 10203. There's a single number to change, and the code tells which version it belongs to.

`CHANGELOG.md` holds the notes for every release, newest first, and the app includes a copy. Changes that aren't released yet go under Unreleased. At release, that heading becomes the version and its date, such as `## 1.6.0 - 2027-01-24`, and its notes are published as the GitHub release notes.

A change gets a line when users will notice it. Refactors, documents, tests and CI don't.

- New is for something the app couldn't do before, Improved for something that works better, and Fixed for something that was broken.
- Each line is one short sentence, without technical terms.
- A change that adjusts something unreleased edits its line instead of adding another.
- Whoever commits the change shows the line to the user.

What's New opens after an update to a new minor or major version, with the notes of every version since the last time it opened. Patch updates don't interrupt, and their notes wait for the next time it opens. It stays closed after a first install, where nothing is new yet.

## Consequences

- Development and test builds install over each other without changing the version.
- Every public release has a higher `versionCode` than the one before it.
- Minor and patch can't go above 99. The build stops if they do, because the codes would overlap with a later version's.
