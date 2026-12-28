# Catalog

## Context

The catalog, discovery feeds and local tracking must work without connecting an account. Progress needs the episode list for each season. Translated titles, credits, collections and ratings also need one identity across screens.

## Decision

[TMDB](https://developer.themoviedb.org/docs/finding-data) supplies title details, dates, next episodes, translations, images, community votes, related titles, movie collections and credits. Search uses the same IDs. A season request includes its episodes, so Showvie can fetch seasons in small batches without a request per episode. Specials stay in the data even when the user hides them. Dates without a time display as calendar dates. The links sheet looks up [external episode IDs](https://developer.themoviedb.org/reference/tv-episode-external-ids) only when opened. This keeps IMDb and TVDB links available without a second request for every episode.

When TMDB has no episode length for a show, its page shows the median length of the first season's episodes. The latest episode is often a longer finale, so it's used only when the first season has no lengths. The first season comes with the show's details, in the same request.

Showvie uses the [app language](settings.md#language-and-region) for titles, descriptions and biographies. TMDB can supply different text for Brazil and Portugal, so each has its own translations. Posters can be shared because TMDB identifies their language without a country.

Progress, Calendar and History load missing episode translations as rows appear. One request covers a season, so later episodes can reuse the same data.

Recent searches show each exact query once. Repeating a search moves it to the top so other queries stay within reach.

Discovery uses weekly trending titles, popular titles, recent premieres and anticipated titles. Recent covers the last three months. Anticipated ranks future show premieres and primary movie releases by popularity. Using TMDB for these feeds gives everyone the same catalog without spending an account's sync allowance.

TMDB's trending endpoint cannot apply the discovery filters. Filtered results use Discover with popularity ordering. Filters use TMDB genre and network IDs, plus keywords for narrower categories that have no matching genre. [Daily ID exports](https://developer.themoviedb.org/docs/daily-id-exports) provide the network and keyword names.

## Consequences

- A show and a movie can have the same number. Mixed results pair the media type with the TMDB ID.
- A search or feed summary cannot replace a saved detail page. Opening a title fills its missing details.
- A title without a known date cannot appear in Anticipated. A next episode needs an entry from TMDB.
- TMDB's images use a Let's Encrypt certificate that Android 7.0 doesn't trust. Showvie includes Let's Encrypt's root certificate so posters load there too.
- Changing language invalidates localized collection data. Missing translations fall back to the available title or overview.
- [MDBList](mdblist.md) adds scores and discussions to the same titles when the user connects an account.
