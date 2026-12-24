# Email

## Context

People need a way to contact the developer without posting on GitHub. End-to-end tests also need an inbox to receive the one-time codes MDBList sends during browser sign-in.

## Decision

Under **Settings → Misc**, Showvie links to the GitHub bug report form and Discussions, following the [README](../README.md#feedback). **Contact Developer** opens an email draft addressed to `showvie@ricardoamaral.dev`. The address is visible even if the device has no email app.

The MDBList test account uses the same address. Cloudflare Email Routing hands that address's mail to the `showvie-email` Worker, which forwards each message to the address in its `FORWARD_TO` secret and keeps the latest one in its `INBOX` KV namespace, under the key `latest`, for a day. An unattended test starts the connection in Showvie, chooses email in the browser, then reads the one-time code from the message's `text/plain` part. It enters the code in the browser and approves Showvie so the test also exercises the [return to Android](website.md).

`email/` is a small npm package, like `website/`: `cloudflare.config.ts` describes the Worker, `cf` is a dev dependency, and `npm run deploy` publishes it. The Worker has no public URL.

## Consequences

- A contact email can replace a sign-in code in storage. Tests should read the latest message promptly and confirm it is the expected MDBList email before using the code.
- Read the code in memory. Keep the raw message, code, OAuth callback parameters and tokens out of logs and test reports.
- The forwarding address lives only in the Worker's secret, not in the repository.
- Deploying needs `npm install` in `email/` once, and a Cloudflare login for `cf`.
