# 0002. Google sign-in, with membership stored in Firestore

**Status:** Accepted, 2026-12-21

## Context

Data must be private to a household, so Firestore security rules need to know who is asking. The
options were anonymous Firebase Auth (no login screen, but identity is lost on reinstall or a new
phone, and a sole member's household would be stranded) or a real login.

## Decision

- Users sign in with Google through Firebase Auth. No other providers.
- Profile is a name only, stored in `users/{uid}`.
- Membership is the `members` map on each `households/{id}` document; security rules key off it.
- People can belong to several households and switch between them. There are no roles: every member
  has full rights.
- Joining requires a short-lived invite code (QR or typed) created by an existing member.

See [data-model.md](../data-model.md) and
[households-and-pairing.md](../features/households-and-pairing.md) for the details.

## Consequences

- Identity and households survive reinstalls and new phones.
- Google sign-in needs each signing key's SHA-1 fingerprint registered in the Firebase project,
  including every developer's debug key.
- The app collects an account, so publishing to the Play Store requires in-app account deletion and
  a privacy policy. Account deletion is built in from the start.
