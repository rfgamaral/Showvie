# Showvie

An Android app for tracking TV shows and movies, forked from Showly to become an app of its own. It's written in Kotlin and builds with Gradle. TMDB supplies the catalog. Connecting MDBList adds account sync, combined ratings and discussions.

## Where to look

- [docs/AGENTS.md](docs/AGENTS.md): the decisions behind Showvie and the direction it's taking.

## Commands

- Build: `./gradlew :app:assemblePreview`
- Build for debugging: `./gradlew :app:assembleDebug`
- Test: `./gradlew testDebugUnitTest`
- Lint: `./gradlew ktlint`

Use Preview for everyday work: it's optimized like Release and installs beside it. Debug installs over Preview and keeps its data. It runs slower, so it's only for debugging a crash, or when Preview and Release aren't enough. [docs/builds.md](docs/builds.md) compares the three.

Every build needs `tmdbApiKey` in `local.properties`. Preview and Debug use the included `app/debug.keystore`. To test MDBList sign-in, set `mdblistClientId` and `mdblistRedirectUri` as described in the [README](README.md#building-from-source). Only release builds need `app/keystore.properties` and `app/release.keystore`.

## Modules

- `app`: the activity, the app class, What's New and shortcuts.
- `common` and `common-test`: shared configuration, extensions and test helpers.
- `data-local`: the Room database.
- `data-remote`: the TMDB, MDBList and AWS clients.
- `repository`: repositories, settings stored in preferences, and mappers between data and UI models.
- `ui-base`: shared views, sheets, workers and resources.
- `ui-model`: UI models shared across modules.
- `ui-navigation`: the navigation graph and its arguments.
- `ui-*`: one module for each screen or feature, such as `ui-discover`, `ui-my-shows` and `ui-settings`.

## Rules

### Working with the user

1. Do what was asked, and only that. A question gets an answer, not a change.
2. Don't suggest what comes next. The user decides it.
3. Don't assume facts about the user's setup. Ask, or leave it out.
4. Ask before installing anything, or changing how the machine or Git is set up.
5. Leave alone what isn't yours: uncommitted changes, stashes, and other branches and worktrees.
6. Don't open the app, an emulator or any other window unless told to. Build and run the tests instead.
7. Reply in a few lines, answer first. When the work matches the request, acknowledge it and nothing more.
8. State only what was checked: in the code, the docs, the app or a measurement.
9. Use plain words, with no coined or internal terms.

### Making a change

1. Read the documents in [docs/](docs/AGENTS.md) that apply first.
2. Once the user says a change is done, write its tests, update its documents and add what users will notice to `CHANGELOG.md`, then commit it all together.
3. Keep Showly's changes easy to merge, as [docs/upstream.md](docs/upstream.md) describes.
4. Leave no dead code: what only served a removed feature goes with it.
5. New UI reuses the layout, views and styles of existing screens.
6. Build Preview after a change. Build Debug only when [docs/builds.md](docs/builds.md) calls for it, and Release only when asked.
7. Write in US English: code, documents and the app's own strings.
8. Fix a problem at its cause, everywhere it occurs.
9. Remove temporary code once it has served: switches, alternatives, logs.

### Using Git

1. Leave a change uncommitted while the user tests it and asks for adjustments. Commit only when they explicitly say it's done: silence or another request doesn't count. Push only when told to.
2. Never rewrite or force-push a pushed commit. Its fix is a new commit.
3. Amend an unpushed commit only when told to. If a request adjusts one, ask whether to amend it.
4. Keep a commit's author and committer the same: name, email and date.
5. Before starting an unrelated change while another is uncommitted, ask whether the first one is done.

### Writing a commit

1. One commit per logical change, with its tests and documents, however many files it touches. Everything adjusted before the commit is part of it. Unrelated changes get their own.
2. No whitespace or style changes mixed with functional ones.
3. It builds, passes its tests and works without the commits after it.
4. Stage only the commit's own changes, then build and test what's staged.
5. Header: as Conventional Commits, around 80 characters.
6. `docs` and `test` are for documentation or tests alone, never a change's own.
7. Description: starts with an imperative verb, lowercase, no period.
8. Body: only what the diff and the code don't make clear. Never restate the diff.
