# Database

## Context

Showvie stores its data in a Room database. Room keeps the database's version and a hash of its schema in the file, and won't open a database whose schema doesn't match the code at the same version. Migrations carry existing users' data from one schema to the next.

Until Showvie's first release, there are no users with data to carry.

## Decision

TMDB identifies each show, movie, season, episode, collection and person. References to more than one kind of media include the kind because TMDB numbers can overlap. Seasons and episodes keep their parent identifiers so a history or rating can be matched without a title search.

A custom list has a local key and an optional MDBList list ID. Linking a list leaves its local items intact. Pending [sync](sync.md) changes and the last confirmed account values are separate from the user's library, so disconnecting can clear both without losing local progress.

My Shows stores the original addition date separately from episode history. A first watch saved in `mdblist_sync_log` can predate every episode's latest play. Disconnecting keeps that date for shows with watched episodes so the local collection stays in order. The same table holds the watches waiting for a [rating reminder](settings.md#rating-prompts) and the dismissed ones. Disconnecting clears both.

A rating and its pending upload are written in one transaction. Each upload keeps its original value, time and parent information. That lets a season rating be removed after the local record disappears and prevents a later local-only change from being sent by an earlier upload.

Showvie's database started at version 1, with no migrations. `Migrations.kt` holds `DATABASE_VERSION` and the list of migrations, and `StorageModule` registers that list.

Until the first release, a schema change goes straight into the entities, with no migration and no version bump. From the first release on, every schema change bumps `DATABASE_VERSION` and adds a migration to the list.

## Consequences

- The schema can change freely during development.
- A development install created with an older schema won't start until the app's data is cleared or the app is reinstalled.
- Once Showvie is released, a schema change without a migration crashes the app for every user who updates.
