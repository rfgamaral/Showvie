# Settings

## Context

People may need to switch apps while adjusting a setting, especially when checking Android permissions.

## Decision

The category filter belongs to the current Settings screen. Returning to that screen keeps the selected category and the position of the filter bar so people can pick up where they left off.

**General & UX** covers how the app looks and what it shows. **Tracking** covers what happens when someone watches, rates or follows something. Each section has its own header and category, so none of them needs dividers.

### First launch

The welcome screen introduces tracking and discovery. A separate notice asks people to acknowledge that they can’t watch, stream or download shows and movies in Showvie. A violet outline and a light tint distinguish the notice from the page and the blue action button in both themes.

Setup then offers tracking and display preferences, Quick Ratings and Rating Reminders, and spoiler controls. These settings affect everyday use and can be hard to find after setup.

Tracking, Ratings and Spoilers each open with a short introduction. Each card explains one setting next to its choices so people can see what their selection affects. Selected options use a blue fill and outline. Android also exposes the selection state to screen readers.

Welcome centers its content above the button. The landscapes behind the logo use the same blue gradient as the other illustrations. The gradient sits between the outline and the fill in brightness in both themes so all three shades stay distinct. Thinner lines and smaller sparkles keep the logo prominent at this larger size.

Tracking, Ratings and Spoilers use equally sized illustrations and start at the same distance below the navigation bar so the artwork and headings stay in place between steps. Longer screens scroll while the navigation controls stay in place.

**What to Track** controls what people can browse and track. When both shows and movies are enabled, **Display Order** lets people choose which appears first. Tracking reserves that space when only one is enabled so the choices stay in place as people switch modes.

Side-by-side options share the available width and size their height to fit their content. This keeps them visible when labels wrap. Android balances centered text across lines to avoid leaving a single word on its own. In Movies only mode, each rating preference has a single switch. Both icons use the same size so the artwork doesn’t stretch either row.

The last step offers [Connect to MDBList](mdblist.md) so people can bring in their watch history before they start browsing. Sign-in opens in the browser. Returning without signing in keeps the choices available to review, retry or skip. A successful connection saves the choices, opens Discover and starts the [first import](sync.md#when-to-sync). If an account is already connected or the build has no MDBList client ID, setup ends with **Done** on Spoilers.

**Back** keeps the choices made so far. **Skip** and **Done** save them and open Discover. Closing the app before saving leaves setup incomplete. Existing installs keep their settings and go straight to the app.

Spoilers groups choices by media type so people can hide different details for shows, episodes and movies without going through every list. The cards use labels alone because a real example could give away the story. Show choices apply to all shows. Movie choices apply to Watchlist, Hidden and movies outside the collection. Episode choices apply to unwatched episodes. **Tap to Reveal** lets people uncover individual details. Setup preserves movie History preferences and any list choices people leave untouched.

### What to track

**General & UX → What to Track** offers Shows only, Movies only, or both. With both enabled, **First Tab** sets the order in Progress, Discover and Collection. Showvie starts on the first tab. Switching tabs carries over between screens for the current session without changing the startup preference. Collection keeps Lists available in every mode.

The choice controls navigation, search results, announcements and rating prompts. It leaves the library and MDBList sync intact so switching back restores access to the same titles. Mixed lists and person credits keep disabled titles visible for context.

Changing what to track or which tab comes first requires a restart to refresh the open screens. Both dialogs let people review their selection before choosing **Apply and restart**. Dismissing the dialog keeps the current setting.

### Language and region

**General & UX → Language** controls the interface and the [catalog translations](catalog.md). Android’s app language setting selects the same language. When Android follows the system language, Showvie uses the first supported language in the device preferences, falling back to English.

**Português (Brasil)** and **Português (Portugal)** are separate choices. A saved Portuguese preference without a country keeps Brazilian Portuguese so an update preserves the user's choice. **Region** controls where Showvie looks for streaming services, independently of the language.

### Theme

**General & UX → Theme** offers System, Light and Dark. **System** is the default so Showvie follows Android's light and dark modes. Choosing Light or Dark keeps that theme until the user changes it. The change applies at once, without a restart, and the splash screen matches it on Android 12 and newer. [Widgets](widgets.md) have a theme setting of their own.

In the light theme, status bar icons turn white while the language prompt or a tip dims the screen. Before Android 11 they stay dark, because changing them there can leave screens blank.

### Adding shows

**Tracking → Also add to Watchlist** applies when someone adds an unwatched title to My Shows from its details or long-press menu. **No** is the default so existing users keep their current workflow. **Always** saves the show to both lists in one tap. **Ask** offers both lists or My Shows only. Dismissing the prompt cancels the action.

A show already on the Watchlist keeps its place without a prompt. Adding to the Watchlist alone leaves Progress unchanged. Removing a show from either list leaves the other alone. Hiding a show removes it from both.

Marking an episode as watched adds the show to My Shows, whether or not it was on a list, because someone who watches an episode is following the show. Hidden shows stay hidden.

### Shows in Progress

**Tracking → Next Episode** chooses which episode Progress shows for each show, not whether the show appears. **Last watched episode** continues from the latest watch. When nothing after it has aired, Progress goes back to the oldest skipped episode, so a show stays until every aired episode is watched. Episodes marked together share a watch date, so the latest of them counts as the last watched. With either option, aired episodes come before upcoming ones because people can already watch them. To clear an episode skipped on purpose, mark it as watched or drop the show. Specials don't count.

**Upcoming**, **On Hold** and **Dropped** are mutually exclusive. Tap the selected filter again to return to regular Progress. A hidden show appears under Dropped only after at least one episode has been watched. This keeps titles hidden before watching out of Progress. Dropped shows stay off the home screen widget.

**Tracking → Upcoming Section** sets how far ahead Progress looks for new episodes. A show in My Shows that hasn't been started and premieres after that, or has no date yet, goes to **Later**. It isn't in History either, so without this section it wouldn't appear anywhere. Later comes last, starts collapsed and only appears when it has shows. It stays off the home screen widget.

A show on hold stays under **On Hold** even when there's nothing left to watch, because someone chose to keep it there. The home screen widget only shows it when it has an episode to watch or one airing soon.

The Dropped filter shows the next unwatched episode when available. **Resume** returns a show to My Shows without marking an episode watched. Showvie keeps its watch dates and sends the status change to MDBList when Instant Upload is on.

### Rating prompts

Two options in **Tracking** ask for a rating. **Quick Ratings** opens the rating sheet right after someone marks something as watched in Showvie. **Rating Reminders** shows a bar above the tabs for things watched elsewhere and [imported from MDBList](sync.md#what-to-sync) or marked from a widget. Each option has its own choice of Movies, Shows, Seasons and Episodes because the two interrupt people differently. Both start as **Off**. People rate different things, so any other default would guess for them.

- A movie or an episode qualifies once it's watched. A season qualifies once all its episodes are watched. A show qualifies only when it has ended or been canceled and every regular episode has been watched. Specials only count as episodes.
- Neither option asks about anything already rated or watched more than seven days ago. Marking a whole season skips its episodes, and Quick Progress never asks because it changes many episodes at once.
- For one reminder, tapping the poster or title opens the details page and keeps the bar visible. The outlined star opens the rating sheet. This lets people check what they watched before choosing a score.
- Several reminders share one bar. Tapping the titles or star opens a list of the 100 latest items. Opening a title from the list keeps draft scores and comments for when the user returns. Rating some items leaves the remaining reminders in the bar.
- Dismissing the bar stops reminders for the items in it. **Undo** brings them back. Closing the rating sheet without saving keeps the bar and leaves the item watched.

With an MDBList account, an internet connection and Instant Upload on, people can add a public comment to a movie, show or episode rating and mark it as a spoiler. A single rating has a one-line field. In a list, each field opens on request so several ratings fit on screen.

### Shows in Collection

**History** lists every show with at least one watched episode, as it does for movies. Removing, hiding or dropping a show keeps it there, because it was still watched. History in Progress lists the episodes of the same shows. My Shows only decides what's left to watch there.

A show in History follows the spoiler choices of the list it's in, or the ones for shows outside the collection once it's removed.

The **Watching** filter leaves out shows that aren't in My Shows. Removing a show can delete the seasons nobody started, so **Finished** and **Returning & Upcoming** check that none are missing before they count it as caught up.

### Collection layouts

The button beside the filters shows the current layout. Tapping it cycles through a detailed list, a compact list, posters with titles and posters only. Each layout has a distinct icon. A screen reader announces both the current layout and the next one.

Each Collection tab remembers its own choice. The button is aligned to the right, so it stays in the same place when the filters change or scroll sideways. Custom lists share a choice and use the detailed list while reordering so the drag handles stay available. Switching layouts keeps the same sort, filters and Recently Added section.

Movie History defaults to **Recently Added**, which sorts by first watch. Choose **Recently Watched** to bring rewatches to the top of the All list. The Recently Added grid always uses the first watch.

The detailed list shows the latest watch under the description when sorted by Recently Watched and the first watch for other sorts. It uses the device's time zone and the same date format as movie details. Compact rows keep the title, release date and ratings.

The [movie History sheet](sync.md#what-to-sync) uses Today, Yesterday and Last followed by the weekday for plays two to seven days ago. Older plays show the full date to avoid confusing different weeks. Local calendar days keep the labels accurate across midnight and daylight saving changes. Times follow the user's 12- or 24-hour setting.

### MDBList

**MDBList Account** shows who is signed in and offers sign-out. **Automatic Import** checks for changes in the background and when Showvie opens. **Instant Upload** sends new edits to MDBList as the user makes them. These switches sit together so users can control each direction independently. **Upload Existing Data** sends what's already on the device. When it isn't available, the row stays in place, disabled, and says why. [Sync](sync.md) itself starts from [Profile](navigation.md#profile).

**Sync Removals** covers both prompts and automatic removals. Showvie offers to remove watch history, Watchlist entries and entire linked lists from MDBList. With Instant Upload also on, removing an item from a custom list or moving back in Quick Progress queues the removal without a second prompt.

Sync Removals also enables individual play removal in movie History while online. The trash icon matches the date text so the action looks available in either theme. Each removal requires confirmation and affects only the selected MDBList play.

### Developer

The **Developer** section has tools for testing the app. It starts visible in [preview and debug builds](builds.md) and hidden in release builds, where most people don't need it. Tapping the app version or the ID below it seven times shows the section, with a countdown for the last three taps. **Hide This Section** hides it again. The choice survives a restart. Its text is in English only.

**Run Onboarding** opens setup with the current settings so developers can try the flow without clearing their library. The system Back button on the welcome screen cancels this replay.

**Show What's New** opens the unreleased notes, if there are any, and the latest release. Preview and debug builds don't open [What's New](app-version.md) on their own, so this is where to check how new notes read. Older releases are left out to keep it short.

Tips start hidden in preview and debug builds so they don't get in the way of everyday work, even after clearing the app's data. **Show All Tips** brings back every tip as on a new release install, and opening a tip dismisses only that one. **Hide All Tips** dismisses them all.

## Consequences

Tapping the selected category again shows all settings. Leaving Settings and opening it again also shows all categories.
