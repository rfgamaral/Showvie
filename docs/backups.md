# Backups

## Context

Users can export their data to a backup file and import it later, also into another install. The file records the version of its format, `SCHEME_VERSION` in `BackupConfig`, so that a file in an older format can still be read after the format changes.

## Decision

Showvie's backup format started at version 1. Import reads files in Showvie's format.

When the format changes in a way that older files can't be read with the current one, `SCHEME_VERSION` is bumped, and import gets a way to read every older version.

## Consequences

- A backup made with any Showvie version can be imported into any later one.
- Compatible changes, such as a new optional field, don't need a new version.
