# MDBList

## Context

An Android app cannot keep a client secret. Android can restart the app while the browser is open. Each user's other apps share their MDBList request budget. [Catalog](catalog.md) features need to work even when MDBList is unavailable.

## Decision

Showvie uses [MDBList's public PKCE flow](https://api.mdblist.com/docs/authentication/) in the browser with the write scope. The build supplies the public client ID and redirect URI. The authorization request, callback check and token exchange all use the same URI so developers can [test with their own client](../README.md#building-from-source) without changing the app's code. Leaving the client ID out disables sign-in. The catalog, local tracking and unit tests need no MDBList account.

Each attempt has a random state and an independent verifier with an S256 challenge. Only a single matching state and code can finish an attempt, once, within 15 minutes. The app saves the pending attempt off the main thread before opening the browser so the callback can survive a process restart. Both [return paths](website.md) use the same checks.

Before accepting the session, Showvie reads the account name, picture and allowance from the authenticated user profile. [Profile](navigation.md#profile) adds the followers, join date and background from the account's public page. It requests them every time it opens, so a change made on MDBList shows up right away. The last response is saved on the device, so Profile has something to show before the new one arrives, or when the request fails. The daily limit, remaining requests and reset time also come from successful response headers. A rate-limit response can refer to a five-minute window, so only its retry delay applies. It never replaces the daily allowance. This lets [sync](sync.md) adapt to tier changes without guessing limits from a plan name.

Showvie refreshes tokens within five minutes of expiry on the next authenticated request. It serializes refreshes so two requests cannot reuse a rotated refresh token. It tries once more after a 401. On disconnect it cancels sync, clears local credentials and the saved Profile details, and requests revocation of both tokens. A failed revocation is reported to the user.

The connected title page shows the MDBList aggregate and available IMDb, Metacritic and Rotten Tomatoes scores alongside TMDB. These distinguish audience and critic scores while fitting the existing ratings strip. Show and movie pages and episode details use MDBList discussions with replies and spoiler controls. A flagged spoiler stays concealed until tapped so scrolling through the thread does not reveal it. A second reviews feed would duplicate the discussion view.

## Consequences

- Browser authorization survives a process restart. Starting a new attempt invalidates the previous one.
- Credentials, pending sign-in data and the saved Profile details stay out of Android backups, device transfers and Showvie backup files.
- Disconnecting preserves the local library. MDBList controls how soon revocation reaches all its servers, so a successful response cannot guarantee immediate invalidation everywhere.
- Signed-out users see TMDB votes and their own ratings. The app skips MDBList calls and hides discussions and additional scores, including cached scores.
