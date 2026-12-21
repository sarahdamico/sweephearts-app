# 0003. Stay on the free Spark plan

**Status:** Accepted, 2026-12-21

## Context

The design used Firestore TTL policies to delete expired invites, chore history older than 18
months, and deleted chores. Creating a TTL policy fails on project `sweephearts-f6864` with "billing
disabled": TTL, like Cloud Functions, requires the pay-as-you-go Blaze plan and a card on file.

## Decision

The project stays on the free Spark plan, with no billing account.

- No TTL policies, Cloud Functions, or other features that require billing.
- The app deletes expired chore history and deleted chores itself, in a once-a-day cleanup
  ([data-model.md](../data-model.md#daily-cleanup)).
- Expired invites are left in place. The rules already reject them, and the app can't list them.

## Consequences

- No card on file, and no way to be charged. Exceeding a free quota makes requests fail until the
  next day instead of billing.
- A little client code and its tests replace what TTL would have done for free.
- Push-notification reminders (on the ideas list) need Cloud Functions, so they would require
  revisiting this decision.
