# Website

## Context

Showvie uses an HTTPS redirect so Android can verify the link against the app's signing certificate. Contributors need a way to test [MDBList sign-in](mdblist.md) without a public website. MDBList also shows each connected app's icon from a public URL.

## Decision

Showvie has a small static website at `https://showvie.ricardoamaral.dev`, hosted on Cloudflare as a Worker that only serves static files. `website/` is a small npm package: `cloudflare.config.ts` names the Worker and its domain, `cf` is a dev dependency, and `npm run deploy` publishes `public/`, which holds:

- `mdblist/` serves the registered redirect `https://showvie.ricardoamaral.dev/mdblist/`. The trailing slash is part of the address. Both `app.showvie` and `app.showvie.debug` can open it as a verified App Link. The page forwards a browser return to `showvie://mdblist`.
- `.well-known/assetlinks.json`: the App Links verification, with each signing certificate's SHA-256 fingerprint for its package name.
- `icon.png`: the full square icon, without corners, for places that link to a public icon, such as MDBList.

Gradle uses Showvie's registered redirect by default. Setting `mdblistRedirectUri` in `local.properties` changes the OAuth redirect and Android intent filter together. When the redirect specifies a port, the filter matches only that port.

For [local testing](../README.md#testing-mdblist-locally), the browser reaches the same page through `adb reverse` on `127.0.0.1`. The local redirect must specify the local server's port. The server runs with request logging off to keep authorization codes out of the terminal. Release builds reject loopback redirects because they depend on the developer's machine.

Title links have a separate purpose. Android can open public TMDB, IMDb and MDBList show and movie links in Showvie. An IMDb ID can be resolved through TMDB for everyone. Only a connected account can resolve an opaque MDBList ID, so a signed-out user opens that link in the browser. Shared MDBList links use an IMDb ID when available so recipients can follow them without signing in to Showvie. TMDB and MDBList season and episode links keep the season and episode numbers. The app opens the matching season or episode after loading that show's TMDB data.

## Consequences

- A new signing key, or a new package name, needs its entry in `assetlinks.json` before App Links work for it.
- Android verifies the HTTPS return path. The page forwards the code and state to the app when the browser handles the link. Both paths use the same [sign-in checks](mdblist.md).
- Deploying needs `npm install` in `website/` once, and a Cloudflare login for `cf`.
- The website is public, like the repository will be: it holds nothing secret.
