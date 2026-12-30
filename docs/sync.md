# Sync

## Context

The [MDBList API](https://api.mdblist.com/schema/?format=json) exposes activity timestamps per category. A watch or rating can be backdated. A removal can leave a category's last timestamp unchanged. A successful HTTP response can include rejected items. Local libraries can also contain items the user has never uploaded.

## Decision

### When to sync

Connecting enables Automatic Import and Instant Upload. Users can turn either one off in [Settings](settings.md#mdblist). Automatic Import checks MDBList for changes. Instant Upload sends new changes made in Showvie.

The sync card in [Profile](navigation.md#profile) shows the last sync time, any pending changes and the result of the last attempt. **Sync Now** and pulling down on Progress both send queued changes and import all categories. Neither uploads the rest of the library, even when Instant Upload is on.

After the first successful import, Showvie offers to upload eligible data on the device once per connection. The prompt shows counts by category. **Not Now** keeps the data local. **Upload Existing Data** in [Settings](settings.md#mdblist) opens the same review whenever there is data to send and the queue is empty. This separates a one-time decision about existing data from the settings for future edits.

Before uploading, Showvie imports again and checks that the connection and the items still match the review. A change to the selection requires another review even if the counts match. A partially successful upload leaves the remaining items available for review.

Signing in requests an immediate import. With Automatic Import on, opening or returning to Showvie requests a check if five minutes have passed since the last sync and the last foreground attempt. This catches up after Android delays background work without blocking the screen. A queued check waits for connectivity and checks eligibility again before contacting MDBList.

[WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent) keeps the periodic schedule across normal app exits and reboots. [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby) and battery restrictions can delay it. The app needs no continuously running service or persistent notification.

Android checks background eligibility at most every 15 minutes. The target interval in minutes is 4,320 divided by the square root of the account's daily request limit, rounded up and bounded by 15 minutes and one day. The square root gives larger allowances more frequent refreshes while keeping polling a small share of the budget. Unlimited accounts use 15 minutes. With an unknown allowance Showvie waits three hours between background checks. All automatic checks reserve the final tenth of a known allowance until reset and respect the server's retry time.

Showvie reads `/sync/last_activities` and fetches each changed category as a complete snapshot. A journal change also refreshes history and ratings. A manual import always checks everything. Automatic import does this on the first eligible check and again after a day to catch missed deletions. The app advances a category's timestamp only when it finishes that category.

### What to sync

- Recently Added and the date under Added to History use the earliest known movie watch. Recently Watched uses the latest watch, so a rewatch moves the movie up only in that sort. The current watched items determine membership because MDBList can retain plays for movies marked unwatched.
- Showvie checks movie plays on the first import of history dates, on full imports, when watched or journal activity changes, and when a confirmed watch changes or disappears. The journal catches backdated plays and removals that can leave the latest watch unchanged.
- For a movie with multiple known plays, tapping the first watch date opens its History sheet with the dates and times, newest first. Showvie reuses the full play log from sync so it works offline and avoids the per-title endpoint’s 200-play limit.
- With [Sync Removals](settings.md#mdblist) on and a network connection, users can remove one synced play. The confirmation shows the title from movie details and the full watch date and time so users can identify the entry before removing it. Showvie sends the MDBList play ID because two plays can display the same time. A local-only date has no play ID and stays read-only. This explicit action works independently of Instant Upload and never queues a deletion offline.
- Recently Added uses the date a show joined My Shows until the first watch. From then on, the grid and list use the earliest recorded episode watch, whether the show was added locally or imported. MDBList has no My Shows addition date, so this gives devices with the same history the same order. Later episodes and rewatches only change Recently Watched in Progress. Undoing all watches restores the original position.
- MDBList's usual snapshot gives only the latest watch per episode. Showvie checks all plays when it needs a first watch date, including when a previously synced episode disappears from a show's history. It ignores unchanged watches that the user removed locally and saves the earliest date per show to avoid downloading every play on each sync.
- Watchlist entries keep their account dates. An unwatched show can also be in My Shows so it appears in Progress. That membership stays on the device until the first watch because MDBList represents progress through episode history. Import and restore ignore the automatic Watchlist setting.
- Watching an episode moves a saved show into My Shows and clears its Watchlist entry, including any pending addition. An unchanged history import preserves a manual removal from My Shows. If a user removes a Watchlist entry locally and keeps it on MDBList, importing the account Watchlist can bring it back. Hidden shows stay hidden. Watched and hidden movies stay off the Watchlist.
- Hidden shows map to dropped. Hiding a started show keeps its history and cached episodes so [Dropped](settings.md#shows-in-progress) can show the next episode offline. Resuming clears the dropped status and keeps the original watch dates. On Hold keeps a show in progress in a separate section. MDBList returns both in the dropped feed. A show without account watch history can stay hidden or on hold locally. Showvie explains the limitation instead of inventing progress. Hidden movies remain local.
- Personal show, movie, season and episode ratings keep half points. The full ratings response includes parent information needed for seasons and episodes. Saving or removing a rating works offline. With Instant Upload on, Showvie sends the saved change when it has a connection. With Instant Upload off, users can review new local ratings later in Upload Existing Data.
- [Rating Reminders](settings.md#rating-prompts) use the first watch of each movie and episode that an import adds. Rewatches don't ask again. The first import and restored backups bring in old history, so they add no reminders. On opening the app, Showvie can display saved reminders while posters load. With reminders enabled, the opening sync checks history and ratings before the rest of the library. It can then show new reminders without asking about titles already rated elsewhere. If the ratings check fails, the new reminders wait for the next successful check.
- User-owned static lists support mixed movie and show order. Dynamic lists are computed by MDBList. Showvie creates private lists and preserves privacy on rename. List descriptions stay local because the write API accepts names and privacy. Import follows MDBList’s combined order and appends local additions in their existing order. Upload sends new lists, local renames and missing items. Only lists with additions need an order update.

### Conflicts and failures

When a user removes the first play on MDBList, the next import moves the movie to the first remaining date if the local dates still match the previous account snapshot. A date earlier than the first confirmed play may be a local watch, so the import keeps it even if the user clears the movie’s entire history on MDBList. Disconnecting clears the account’s play log and leaves the movie’s local dates intact.

Single-play removal waits for any running sync and checks the play still belongs to the movie. A pending watch change for the same movie must sync first. After MDBList reports the play removed or already absent, Showvie checks the movie’s watched status and remaining plays. A truncated history requires the paginated play log. The dates and sync log change together only after verification. If verification fails, the user can refresh with Sync Now.

MDBList can still reference a title that TMDB no longer serves. When a TMDB lookup returns HTTP 404, Showvie skips the unavailable entry and continues importing the other titles. It leaves the account entry in place and tries the lookup again on the next full import. List uploads move only new entries to the end so existing titles keep their relative order, including any that Showvie cannot display. Other HTTP errors still interrupt the import. Backup restores keep their stricter checks.

Instant Upload queues watch history, watchlist, personal ratings, list items and show status in Room. Saving a change and queueing its upload finish together even if the user leaves the screen. The latest pending change for an item replaces its predecessor. Acknowledging an upload removes only that queued version. The worker sends pending changes before importing. A rejected batch stays pending and blocks import of its category so a failed upload cannot be silently overwritten. Unrelated categories can still sync.

**Rate & post** saves scores locally even while a sync is running. Showvie waits for MDBList to confirm the rating before posting a public comment. A failed post leaves the score saved. Only unconfirmed comments stay in the sheet so retrying skips posts that MDBList already acknowledged. If the connection dropped after sending, checking the discussion before retrying helps avoid duplicates.

When [Android changes the default network](https://developer.android.com/develop/connectivity/network-ops/reading-network-state), Showvie closes idle connections. This prevents a retry from reusing an unreachable socket after airplane mode or a Wi-Fi handoff. The clients share the connection pool and keep credentials and logging separate.

Showvie compares incoming data with the last confirmed items. A first import leaves unrelated local data alone. A later import can remove an unchanged watch or rating that disappeared from the account. If a previously linked list disappears, Showvie removes a confirmed, unchanged copy and detaches a restored, edited or locally described list to preserve local work.

An unchanged account watch or show status leaves local corrections alone. If a new connection has a conflicting dropped or on-hold status, Showvie keeps the local choice. Watchlist and custom list entries use the creation time of the confirmed local entry. A remote deletion can then remove the original entry without erasing a later addition of the same title. Showvie tracks the last confirmed list name separately from item edits so an import can apply a remote rename while preserving a local one for review.

## Consequences

- Sync needs connectivity. Android can delay background work. Queued actions can survive loss of connectivity and process restarts.
- Showvie follows every continuation cursor before using a snapshot. A repeated cursor or missing continuation fails the import so a partial response cannot look like mass deletion.
- Turning off Instant Upload leaves previously queued changes in place.
- A [backup](backups.md) works independently of account sync. Disconnecting cancels work and clears pending uploads and account comparisons.
