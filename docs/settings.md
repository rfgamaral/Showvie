# Settings

## Context

People may need to switch apps while adjusting a setting, especially when checking Android permissions.

## Decision

The category filter belongs to the current Settings screen. Returning to that screen keeps the selected category and the position of the filter bar so people can pick up where they left off.

### Adding shows

**General & UX → Also add to Watchlist** applies when someone adds an unwatched title to My Shows from its details or long-press menu. **No** is the default so existing users keep their current workflow. **Always** saves the show to both lists in one tap. **Ask** offers both lists or My Shows only. Dismissing the prompt cancels the action.

A show already on the Watchlist keeps its place without a prompt. Adding to the Watchlist alone leaves Progress unchanged. Removing a show from either list leaves the other alone. Hiding a show removes it from both.

### MDBList

**MDBList Account** shows who is signed in and offers sign-out. **Automatic Import** checks for changes in the background and when Showvie opens. **Instant Upload** sends new edits to MDBList as the user makes them. These switches sit together so users can control each direction independently. The MDBList icon in Progress opens the [sync screen](sync.md).

**Sync Removals** covers both prompts and automatic removals. Showvie offers to remove watch history, Watchlist entries and entire linked lists from MDBList. With Instant Upload also on, removing an item from a custom list or moving back in Quick Progress queues the removal without a second prompt.

## Consequences

Tapping the selected category again shows all settings. Leaving Settings and opening it again also shows all categories.
