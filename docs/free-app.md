# Free app

## Context

Showvie needs to decide whether any of its features cost money, and so whether it needs billing, a store that takes payments, and options that are locked until paid for.

## Decision

Showvie is free, with every feature available to everyone. It has no paid tier, no billing and no locked options. Browsing, tracking, lists, ratings and backups work without an account. The optional [MDBList connection](mdblist.md) gives access to account data, discussions and combined scores. Donations through the GitHub repository's Sponsor button are optional and unlock nothing.

## Consequences

- Showvie uses the same sync features on every account tier. [Sync frequency](sync.md) adapts to the requests MDBList allows.
- Showvie doesn't depend on a store with payments, as [distribution.md](distribution.md) describes.
- A feature is added only once it's built. The app doesn't show options as teasers for later.
