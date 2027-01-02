# Documents

The decisions behind Showvie and the direction it's taking, one document for each area.

## Documents

### Project

- [upstream.md](upstream.md): rebasing on Showly, and keeping it simple.
- [free-app.md](free-app.md): every feature free for everyone.
- [distribution.md](distribution.md): how Orion Store finds Showvie's icon and screenshots.
- [legal.md](legal.md): the GPLv3 license, what every release needs, and the credits for TMDB.
- [branding.md](branding.md): the icon, its source files and the assets made from them, and the app's colors.
- [website.md](website.md): the website for sign-in redirects, app links and the public icon.
- [builds.md](builds.md): the Preview, Debug and Release builds, and when to use each.
- [signing.md](signing.md): the release keystore, debug keys, and signing on CI.
- [email.md](email.md) covers developer contact and the test inbox for MDBList sign-in codes.
- [mdblist.md](mdblist.md) covers connecting an account and sharing its request budget.

### Versions and data

- [catalog.md](catalog.md) explains the catalog and discovery feeds.
- [sync.md](sync.md) explains how Showvie syncs user data.
- [navigation.md](navigation.md): the main screens, search, the filter and Profile.
- [settings.md](settings.md) covers the theme, and how Settings keeps the selected category.
- [widgets.md](widgets.md) explains how the home screen shows progress and releases.
- [app-version.md](app-version.md): the app's version numbers, the changelog, What's New and releases.
- [database.md](database.md): the database's version, and when schema changes need migrations.
- [backups.md](backups.md): the backup format's version, and reading older files.

## Rules

1. Document decisions and the reasons for them, so new work can build on them.
2. Describe Showvie, not what it changed from or how things used to be.
3. Leave out details that the code already shows or that will go out of date.
4. One area per document, named for it.
5. Start from [template.md](template.md).
6. Edit a document in place when a decision changes, so it always describes the current one.
7. Keep the lists above current.
