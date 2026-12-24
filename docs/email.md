# Email

## Context

End-to-end tests sign in to MDBList the way a user does, in the device's browser. MDBList's email sign-in sends a one-time code, so unattended tests need to read the mail that the test account receives.

## Decision

The MDBList test account uses `showvie@ricardoamaral.dev`. Cloudflare Email Routing hands that address's mail to the `showvie-email` Worker, which forwards each message to the address in its `FORWARD_TO` secret and keeps the latest one in its `INBOX` KV namespace, under the key `latest`, for a day. An unattended test starts the connection in Showvie, chooses email in the browser, then reads the one-time code from the message's `text/plain` part. It enters the code in the browser and approves Showvie so the test also exercises the [return to Android](website.md).

`email/` is a small npm package, like `website/`: `cloudflare.config.ts` describes the Worker, `cf` is a dev dependency, and `npm run deploy` publishes it. The Worker has no public URL.

## Consequences

- Only the latest message is kept, so a test reads it right after asking MDBList for a code.
- Read the code in memory. Keep the raw message, code, OAuth callback parameters and tokens out of logs and test reports.
- The forwarding address lives only in the Worker's secret, not in the repository.
- Deploying needs `npm install` in `email/` once, and a Cloudflare login for `cf`.
