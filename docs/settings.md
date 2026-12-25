# Settings

## Context

People may need to switch apps while adjusting a setting, especially when checking Android permissions.

## Decision

The category filter belongs to the current Settings screen. Returning to that screen keeps the selected category and the position of the filter bar so people can pick up where they left off.

### Adding shows

**General & UX → Also add to Watchlist** applies when someone adds an unwatched title to My Shows from its details or long-press menu. **No** is the default so existing users keep their current workflow. **Always** saves the show to both lists in one tap. **Ask** offers both lists or My Shows only. Dismissing the prompt cancels the action.

A show already on the Watchlist keeps its place without a prompt. Adding to the Watchlist alone leaves Progress unchanged. Removing a show from either list leaves the other alone. Hiding a show removes it from both.

## Consequences

Tapping the selected category again shows all settings. Leaving Settings and opening it again also shows all categories.
