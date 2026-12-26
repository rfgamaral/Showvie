# Backups

## Context

A user can move a library between installations without connecting an account. Local database row numbers can change on the new device. Season progress can be calculated from the watched episodes.

## Decision

Showvie writes version 1 of its Android JSON format. Before the first release the format can change in place. Import checks the version and accepts the current format only. After release an incompatible change needs a new format version and a reader for every released version.

The file uses TMDB IDs for titles, watched episodes, pinned and on-hold titles and personal ratings. Season and episode ratings keep the parent show and numbers, and ratings keep half points. List entries keep the media type, TMDB ID, position and dates. A linked list also carries its MDBList ID, so a restore can reconnect the list without creating a duplicate.

My Shows and the Watchlist each store their own entries. Restore can add a missing membership even when the show is already in the other list. Hidden shows stay separate. This preserves unwatched shows in Progress across devices without creating a watch.

My Shows keeps the original addition date for unwatched shows and for undoing all watches. The optional `f` field preserves an earlier first watch when episode records only contain the latest play. Restore uses the earliest known watch so rewatches leave Recently Added in the same order. Movie History keeps the first and latest watch dates separately.

Restore uses the [catalog](catalog.md) to fill in missing details. It recalculates season completion from the episode records. List counts and identities must agree with the saved items before import.

## Consequences

- A backup carries local history, watchlists, hidden items, progress, ratings and custom lists. A hidden movie or an unwatched hidden show can travel between devices even when the account cannot store that status.
- A restore can need network access to TMDB. It does not sign in, send changes to MDBList or restore pending uploads, account credentials or the last sync time.
- A development backup with an incompatible layout is outside the compatibility guarantee. Compatible additions after release can use optional fields.
