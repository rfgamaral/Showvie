# Branding

## Context

Showvie is an app of its own, with its own name, so it needs its own icon. Showvie uses the TMDB catalog and offers optional MDBList sync.

Android launchers crop an app's adaptive icon to their own shape, and stores apply their own corners, so one icon has to work in many shapes and sizes.

## Decision

Showvie's icon is a capital S drawn as a folded bookmark ribbon: the S stands for Showvie, and the bookmark for watchlists and lists. The ribbon is blue, its middle turns over to show a white back, and it sits on a dark background.

The S takes its shape from [Righteous](https://fonts.google.com/specimen/Righteous), a Google font. Marketing images that show the name next to the logo set it in the same font.

The source files for Showvie's icon live in `branding/`.

- `icon-foreground.svg`, `icon-background.svg` and `icon-monochrome.svg`: the adaptive icon's layers, on its 108 by 108 canvas.
- `icon.svg`: the full icon as a square, without corners.
- `mark.svg`: the ribbon S alone, on a transparent background.
- `png/`: exports for stores, the web and marketing. `banner.png` shows the logo and the name beside the store screenshots, for posts and announcements.

These files supply the icons used in the app and on the web.

- The adaptive launcher icon, drawn as vector drawables, with a monochrome layer for themed icons.
- Fixed launcher icons for Android versions without adaptive icons.
- A grayscale copy for [preview and debug builds](builds.md), so they're easy to tell apart from releases.
- The round logo on screens and widgets, and the notification icon.
- The store icon that [distribution.md](distribution.md) describes.
- The icon on the website that [website.md](website.md) describes.

Profile, Settings and the links for shows, movies and episodes share the [MDBList logo](https://mdblist.com/static/android-chrome-512x512.png) from `ui-base`. They use a circular mask to match Showvie's icon. The app bundles the original logo so it appears before sign-in and offline.

In Progress, Shows and Movies use the same monochrome MDBList logo inside the ring that fills when you pull down to sync. The transparent M lets the logo match the tint of the progress ring in either theme.

The S stays inside the adaptive icon's safe zone, so no launcher shape cuts it. The store icon is a full square without rounded corners, since stores and launchers apply their own.

The app takes its colors from the icon:

- The accent is the ribbon's blue, for highlights, controls and anything branded, such as notifications and shortcuts.
- The second accent, for selected tabs and menu items, is the white of the ribbon's back in the dark theme and a near-black with the same blue tint in the light theme.
- In the dark theme, the background and surfaces are dark, with the same blue tint as the icon's background.
- In the light theme, surfaces are white on a pale gray background with the same blue tint. The accent is a darker shade of the ribbon's blue so text in it stays readable on white.

While a poster, backdrop or photo loads, its place shows a plain filled tile, and the image fades in over it. An icon appears only when the image is missing or fails to load, so it never looks like something is still loading. Tiles on sheets and cards use a lighter shade in the dark theme because the usual one matches those surfaces.

The account picture and the Profile background only fade in after a download. Saved on the device, they appear without a fade, because they would otherwise flash each time a screen opens. The circle with the first letter of the name follows the same rule as the icons: it only appears when there's no picture or it fails to load.

Profile has a default background for each theme, a blur in the icon's blues. The dark one makes the status bar hard to read in the light theme, so the light theme has a paler version. Both fade out at the bottom to blend into the page. An image pinned on MDBList gets a tint of the page's color that does the same and keeps the text over it readable. The tint is drawn into the image so that both always appear together.

Third-party logos keep their colors. Logos with white or pale lettering have a light theme version with dark lettering.

Show and season progress bars keep both blue and gray visible while some episodes are watched and others remain. A single episode can take up less than one pixel on a long show, so the count beside the bar gives the exact progress.

The floating navigation bar shows all three labels. Only the selected tab shows an icon beside its label, with both in white on blue. The bar fits the three labels and one icon, so its width stays the same when switching tabs. It's 52dp tall, because 48dp looked too small and 58dp too large. The round [search](navigation.md) button beside it has the same height and look, so both read as one set of controls.

The selected tab takes its full width immediately so the label stays readable as the tap ripple fades.

Swiping across the bar switches between Shows and Movies when both are enabled. During the swipe, both labels use the same text size as the tabs. The TV and clapperboard icons stay beside their labels in either display order so both choices are easy to recognize before lifting a finger.

A subtle shadow separates the bar from the content beneath it. The shadow is half as opaque in the light theme because it stands out more against pale backgrounds. The blue-gray border is 30% opaque in the dark theme and 45% in the light theme to keep the edge visible on white.

Errors stay red, so they always read as errors.

## Consequences

- A change to the icon starts in `branding/`, and every asset above is exported again from it.
- New store screenshots also mean a new banner.
- No asset is drawn by hand on its own, so they all match.
- A new color in the app comes from the icon's palette, or stays a neutral gray.
