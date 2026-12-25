# Widgets

## Context

People can open titles and record watches from the home screen. A [sync](sync.md) or [restore](backups.md) can change what belongs in a widget while the launcher is still showing an older copy.

## Decision

Theme and background transparency are device preferences shared by Progress, Calendar and Search. The default theme is System so widgets follow Android’s light and dark modes even when Showvie is closed. Choosing Dark or Light keeps that theme until the user changes it.

Background defaults to Opaque. Transparency ranges from Opaque to 100% in 25% steps and affects only the background. The Titles switch controls the title bars on Progress and Calendar separately.

Widget actions identify the show or movie by its TMDB ID. A show check also carries the season and episode IDs. Showvie checks that the episode still belongs to the followed show and season and is unwatched, or that the movie is still on the watchlist. A valid action follows the same local tracking and Instant Upload rules as the app. Checking off an episode keeps the show in My Shows and removes it from the Watchlist.

For shows on both lists, the calendar uses the episodes from My Shows to avoid duplicate reminders and entries. Calendar entries use the episode ID so that different episodes of a single show have distinct rows. A show with a premiere date can appear on the watchlist before its season details are available. That row has a temporary key derived from the show, never stored or sent as an episode ID.

On Android 12 and newer, [collection widgets](https://developer.android.com/develop/ui/views/appwidgets/collections) send rows directly to the launcher. This avoids launching a service through a forwarded intent. Showvie uses cached thumbnails and sends up to 48 rows at a time to keep bitmap memory and the size of the [Android transaction](https://developer.android.com/reference/android/os/TransactionTooLargeException) bounded. Earlier versions request rows from the widget service as needed.

When someone adds a widget, Android shows a picture of it with sample titles, in light or dark to match the device. A picture works on every supported Android version and shows posters without loading anything.

## Consequences

- A change to how a widget looks also needs new pictures in both themes.
- Sync and restore refresh widgets even when the app is in the background.
- A stale tap cannot recreate a removed watchlist entry or change an existing watch date.
- Large collections remain available in full in Showvie. A missing poster does not prevent an update.
