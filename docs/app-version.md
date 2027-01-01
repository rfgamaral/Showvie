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
- Every release has at least one line. When there's nothing users will notice, it's a generic one under Improved: "Minor fixes and improvements."

Releases are started by hand, with the Release Android App workflow on GitHub. It picks the version from the changelog: a minor one when there's something under New, and a patch when there are only Improved or Fixed changes. A major version is picked by hand, for big changes. A version in `versions.gradle` that was never released goes out as it is, which is how the first release is 1.0.0.

The workflow commits the version and the dated changelog to `main`, adds the tag, such as `v1.6.0`, and publishes the APK. It does that only after lint, tests, the build and the signature check pass, so a failed check changes nothing. If only the last step fails, the release stays a draft on GitHub's Releases page. Set its tag to the version's and publish it there, because a new run has nothing left to release.

A test run stops before publishing and attaches the APK to its page instead. That APK has the next version and the release key, so it installs over the released app. Android then refuses lower versions until it's uninstalled, which matters after a Major test run.

What's New opens after every update, patches included, so users always see what changed. It has the notes of every version since the last one they opened, and stays closed after a first install, where nothing is new yet. [Preview and debug builds](builds.md) don't open it, because it's for users.

## Consequences

- Development and test builds install over each other without changing the version.
- Every public release has a higher `versionCode` than the one before it.
- Minor and patch can't go above 99. The build stops if they do, because the codes would overlap with a later version's.
