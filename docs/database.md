# Database

## Context

Showvie stores its data in a Room database. Room keeps the database's version and a hash of its schema in the file, and won't open a database whose schema doesn't match the code at the same version. Migrations carry existing users' data from one schema to the next.

Until Showvie's first release, there are no users with data to carry.

## Decision

Showvie's database started at version 1, with no migrations. `Migrations.kt` holds `DATABASE_VERSION` and the list of migrations, and `StorageModule` registers that list.

Until the first release, a schema change goes straight into the entities, with no migration and no version bump. From the first release on, every schema change bumps `DATABASE_VERSION` and adds a migration to the list.

## Consequences

- The schema can change freely during development.
- A development install created with an older schema won't start until the app's data is cleared or the app is reinstalled.
- Once Showvie is released, a schema change without a migration crashes the app for every user who updates.
