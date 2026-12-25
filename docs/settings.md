# Settings

## Context

People may need to switch apps while adjusting a setting, especially when checking Android permissions.

## Decision

The category filter belongs to the current Settings screen. Returning to that screen keeps the selected category and the position of the filter bar so people can pick up where they left off.

### Adding shows

**General & UX → Also add to Watchlist** applies when someone adds an unwatched title to My Shows from its details or long-press menu. **No** is the default so existing users keep their current workflow. **Always** saves the show to both lists in one tap. **Ask** offers both lists or My Shows only. Dismissing the prompt cancels the action.

A show already on the Watchlist keeps its place without a prompt. Adding to the Watchlist alone leaves Progress unchanged. Removing a show from either list leaves the other alone. Hiding a show removes it from both.

### Collection layouts

The button beside the filters shows the current layout. Tapping it cycles through a detailed list, a compact list, posters with titles and posters only. Each layout has a distinct icon. A screen reader announces both the current layout and the next one.

Each Collection tab remembers its own choice. The button stays visible when the filters scroll sideways. Custom lists share a choice and use the detailed list while reordering so the drag handles stay available. Switching layouts keeps the same sort, filters and Recently Added section.

Movie History shows the latest watch time under the description in the detailed list. It uses the device's time zone and the same date format as movie details. Compact rows keep the title, release date and ratings.

### MDBList

**MDBList Account** shows who is signed in and offers sign-out. **Automatic Import** checks for changes in the background and when Showvie opens. **Instant Upload** sends new edits to MDBList as the user makes them. These switches sit together so users can control each direction independently. The MDBList icon in Progress opens the [sync screen](sync.md).

**Sync Removals** covers both prompts and automatic removals. Showvie offers to remove watch history, Watchlist entries and entire linked lists from MDBList. With Instant Upload also on, removing an item from a custom list or moving back in Quick Progress queues the removal without a second prompt.

## Consequences

Tapping the selected category again shows all settings. Leaving Settings and opening it again also shows all categories.
