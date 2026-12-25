# Sync

## Context

The [MDBList API](https://api.mdblist.com/schema/?format=json) exposes activity timestamps per category. A watch or rating can be backdated. A removal can leave a category's last timestamp unchanged. A successful HTTP response can include rejected items. Local libraries can also contain items the user has never uploaded.

## Decision

### When to sync

Connecting enables Automatic Import and Instant Upload. Users can turn either one off in [Settings](settings.md#mdblist). Automatic Import checks MDBList for changes. Instant Upload sends new changes made in Showvie.

Tapping the MDBList icon in Progress shows the last sync time, any pending changes and the result of the last attempt. **Sync Now** and pulling down on Progress both send queued changes and import all categories. Neither uploads the rest of the library, even when Instant Upload is on.

After the first successful import, Showvie offers to upload eligible data on the device once per connection. The prompt shows counts by category. **Not Now** keeps the data local. **Upload Existing Data** on the sync screen opens the same review whenever there is data to send and the queue is empty. This separates a one-time decision about existing data from the settings for future edits.

Before uploading, Showvie imports again and checks that the connection and the items still match the review. A change to the selection requires another review even if the counts match. A partially successful upload leaves the remaining items available for review.

Signing in requests an immediate import. With Automatic Import on, opening or returning to Showvie requests a check if five minutes have passed since the last sync and the last foreground attempt. This catches up after Android delays background work without blocking the screen. A queued check waits for connectivity and checks eligibility again before contacting MDBList.

[WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent) keeps the periodic schedule across normal app exits and reboots. [Doze](https://developer.android.com/training/monitoring-device-state/doze-standby) and battery restrictions can delay it. The app needs no continuously running service or persistent notification.

Android checks background eligibility at most every 15 minutes. The target interval in minutes is 4,320 divided by the square root of the account's daily request limit, rounded up and bounded by 15 minutes and one day. The square root gives larger allowances more frequent refreshes while keeping polling a small share of the budget. Unlimited accounts use 15 minutes. With an unknown allowance Showvie waits three hours between background checks. All automatic checks reserve the final tenth of a known allowance until reset and respect the server's retry time.

Showvie reads `/sync/last_activities` and fetches each changed category as a complete snapshot. A journal change also refreshes history and ratings. A manual import always checks everything. Automatic import does this on the first eligible check and again after a day to catch missed deletions. The app advances a category's timestamp only when it finishes that category.

### What to sync

- History keeps the latest watch of each movie and episode. Compact TMDB IDs identify both the episode and its parent. Progress follows from the actual episodes. Sorting uses the most recent remaining watch time, so entering an older date or removing a watch cannot push a show to the top. Adding a show alone cannot create a watch.
- Watchlist entries keep their account dates. An unwatched show can also be in My Shows so it appears in Progress. That membership stays on the device until the first watch because MDBList represents progress through episode history. Import and restore ignore the automatic Watchlist setting.
- Watching an episode moves a saved show into My Shows and clears its Watchlist entry, including any pending addition. An unchanged history import preserves a manual removal from My Shows. If a user removes a Watchlist entry locally and keeps it on MDBList, importing the account Watchlist can bring it back. Hidden shows stay hidden. Watched and hidden movies stay off the Watchlist.
- Hidden shows map to dropped. On Hold keeps a show in progress in a separate section. MDBList returns both in the dropped feed. A show without account watch history can stay hidden or on hold locally. Showvie explains the limitation instead of inventing progress. Hidden movies remain local.
- Personal show, movie, season and episode ratings keep half points. The full ratings response includes parent information needed for seasons and episodes. Saving or removing a rating works offline. With Instant Upload on, Showvie sends the saved change when it has a connection. With Instant Upload off, users can review new local ratings later in Upload Existing Data.
- User-owned static lists support mixed movie and show order. Dynamic lists are computed by MDBList. Showvie creates private lists and preserves privacy on rename. List descriptions stay local because the write API accepts names and privacy. Import follows MDBList’s combined order and appends local additions in their existing order. Upload sends new lists, local renames and missing items. Only lists with additions need an order update.

### Conflicts and failures

MDBList can still reference a title that TMDB no longer serves. When a TMDB lookup returns HTTP 404, Showvie skips the unavailable entry and continues importing the other titles. It leaves the account entry in place and tries the lookup again on the next full import. List uploads move only new entries to the end so existing titles keep their relative order, including any that Showvie cannot display. Other HTTP errors still interrupt the import. Backup restores keep their stricter checks.

Instant Upload queues watch history, watchlist, personal ratings, list items and show status in Room. The latest pending change for an item replaces its predecessor. Acknowledging an upload removes only that queued version. The worker sends pending changes before importing. A rejected batch stays pending and blocks import of its category so a failed upload cannot be silently overwritten. Unrelated categories can still sync.

When [Android changes the default network](https://developer.android.com/develop/connectivity/network-ops/reading-network-state), Showvie closes idle connections. This prevents a retry from reusing an unreachable socket after airplane mode or a Wi-Fi handoff. The clients share the connection pool and keep credentials and logging separate.

Showvie compares incoming data with the last confirmed items. A first import leaves unrelated local data alone. A later import can remove an unchanged watch or rating that disappeared from the account. If a previously linked list disappears, Showvie removes a confirmed, unchanged copy and detaches a restored, edited or locally described list to preserve local work.

An unchanged account watch or show status leaves local corrections alone. If a new connection has a conflicting dropped or on-hold status, Showvie keeps the local choice. Watchlist and custom list entries use the creation time of the confirmed local entry. A remote deletion can then remove the original entry without erasing a later addition of the same title. Showvie tracks the last confirmed list name separately from item edits so an import can apply a remote rename while preserving a local one for review.

## Consequences

- Sync needs connectivity. Android can delay background work. Queued actions can survive loss of connectivity and process restarts.
- Showvie follows every continuation cursor before using a snapshot. A repeated cursor or missing continuation fails the import so a partial response cannot look like mass deletion.
- Turning off Instant Upload leaves previously queued changes in place.
- A [backup](backups.md) works independently of account sync. Disconnecting cancels work and clears pending uploads and account comparisons.
