# Branding

## Context

Showvie is an app of its own, with its own name, so it needs its own icon. It tracks, discovers and lists movies and TV shows, with MDBList as its backend, so its icon often sits next to MDBList's blue logo.

Android launchers crop an app's adaptive icon to their own shape, and stores apply their own corners, so one icon has to work in many shapes and sizes.

## Decision

Showvie's icon is a capital S drawn as a folded bookmark ribbon: the S stands for Showvie, and the bookmark for watchlists and lists. The ribbon is blue, its middle turns over to show a white back, and it sits on a dark background.

The files in `branding/` are the source of every icon asset:

- `icon-foreground.svg`, `icon-background.svg` and `icon-monochrome.svg`: the adaptive icon's layers, on its 108 by 108 canvas.
- `icon.svg`: the full icon as a square, without corners.
- `mark.svg`: the ribbon S alone, on a transparent background.
- `png/`: exports for stores, the web and marketing.

Every icon in the app and the repository is made from them:

- The adaptive launcher icon, drawn as vector drawables, with a monochrome layer for themed icons.
- Fixed launcher icons for Android versions without adaptive icons.
- A grayscale copy for debug builds, so they're easy to tell apart from releases.
- The round logo on screens and widgets, and the notification icon.
- The store icon that [distribution.md](distribution.md) describes.
- The icon on the website that [website.md](website.md) describes.

The S stays inside the adaptive icon's safe zone, so no launcher shape cuts it. The store icon is a full square without rounded corners, since stores and launchers apply their own.

The app takes its colors from the icon:

- The accent is the ribbon's blue, for highlights, controls and anything branded, such as notifications and shortcuts.
- The second accent is the white of the ribbon's back, for selected tabs and menu items.
- The background and surfaces are dark, with the same blue tint as the icon's background.

Errors stay red, so they always read as errors.

## Consequences

- A change to the icon starts in `branding/`, and every asset above is exported again from it.
- No asset is drawn by hand on its own, so they all match.
- A new color in the app comes from the icon's palette, or stays a neutral gray.
