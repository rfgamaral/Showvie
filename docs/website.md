# Website

## Context

MDBList only accepts `https` or loopback redirect URIs for sign-in, so the app can't receive the result through its own `showvie://` scheme directly. MDBList also shows each connected app's icon from a public URL.

## Decision

Showvie has a small static website at `https://showvie.ricardoamaral.dev`, hosted on Cloudflare as a Worker that only serves static files. `website/` is a small npm package: `cloudflare.config.ts` names the Worker and its domain, `cf` is a dev dependency, and `npm run deploy` publishes `public/`, which holds:

- `mdblist/`: the sign-in redirect URI. Android opens the app straight from it through App Links; when it doesn't, the page forwards the result to `showvie://mdblist`.
- `.well-known/assetlinks.json`: the App Links verification, with each signing certificate's SHA-256 fingerprint for its package name.
- `icon.png`: the full square icon, without corners, for places that link to a public icon, such as MDBList.

## Consequences

- A new signing key, or a new package name, needs its entry in `assetlinks.json` before App Links work for it.
- The sign-in redirect depends on the website being up.
- Deploying needs `npm install` in `website/` once, and a Cloudflare login for `cf`.
- The website is public, like the repository will be: it holds nothing secret.
