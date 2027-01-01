# Navigation

## Context

Progress, Discover and Collection are the main screens. From any of them, people look for new titles, narrow down their own library, or check their account. Phones have little room above the content for these controls.

## Decision

The [floating navigation bar](branding.md) switches between the main screens. A round button beside it opens search across the catalog from all three. This keeps search within reach of the thumb and leaves the top of the screen to the content. Discover uses a compass so it’s easy to tell apart from the magnifying glass on the Search button.

### Filter

Progress, Shows, Movies and Lists have a filter in the header. It has its own icon because it narrows down the library, while the magnifying glass always means searching the catalog. The open field covers the names of the screens beside it, since people rarely switch between shows and movies while filtering. The tabs and filter chips below stay available, so the same text can apply to each of them.

The filter ignores leading and trailing spaces so a space added by the keyboard won’t hide a match. The field keeps the text as typed. A query containing only spaces shows all results allowed by the other filters.

Opening a result from Collection keeps the filter active. Back returns to the filtered results at the same scroll position with the keyboard closed, so people can check several matches without retyping the query. Closing the filter clears it.

### Profile

The picture in the header opens Profile, which leads to [sync](sync.md), statistics and [Settings](settings.md). One entry point keeps the main screens free of a button for each. A ring around the picture shows when a sync is running.

Profile works without an account and offers to connect one. Once connected, it shows the name, picture and followers from MDBList, and opens the public profile there. The background is the one chosen on MDBList, or else artwork from the last title watched, so the page looks personal in both cases.

Sync has no page of its own. Its status, progress and result fit on a single card, next to the account they belong to.

## Consequences

- Search looks and works the same from every main screen.
- A new account feature belongs in Profile, not in the header.
- Offline, Profile still shows the name, sync status and statistics. Followers appear once MDBList responds.
