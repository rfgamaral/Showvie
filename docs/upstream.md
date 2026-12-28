# Upstream

## Context

Showvie is a fork of [Showly](https://github.com/trakt/showly) and is rebased on its `master` branch to bring in its fixes and improvements. Any file both projects change can conflict during a rebase.

Rebasing is temporary: Showvie takes Showly's fixes and features for now, then continues as its own app.

## Decision

Showvie keeps its changes to inherited code small and isolated, so rebases stay simple:

- Every string a user can read says Showvie, in every language.
- The `applicationId` is Showvie's own: `app.showvie`.
- Identifiers users don't see keep their inherited names by default, so rebases conflict less. Some are renamed case by case, such as the database file. Kotlin packages, the Gradle `namespace` and imports keep theirs, since renaming them would conflict across most files.
- New behavior goes into new files, new modules or Gradle-level overrides where it can, rather than into edits of existing files.
- Removing a feature removes everything that only served it. Dead code isn't kept to avoid conflicts.

When a rebase conflicts:

- In code Showvie removed, the incoming change is dropped.
- In `versions.gradle`, Showvie's are kept.
- In database migrations, the incoming migration isn't kept. Its schema change is applied the way [database.md](database.md) describes for any schema change.

When a rebase changes upstream's release notes, the entries that apply to Showvie are added to `CHANGELOG.md`, written for Showvie. Upstream's own file isn't kept.

## Consequences

- Rebasing usually means resolving only the files Showvie changed.
- Identifiers users don't see keep Showly's names until they're renamed case by case, or until rebasing stops.
