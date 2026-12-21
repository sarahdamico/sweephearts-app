# 0001. Online-only: no local copy of app data

**Status:** Accepted, 2026-12-21

## Context

Household members share chores and shopping lists across several phones. Firestore's offline
persistence would let each phone keep working without a connection, but then two phones can show
different lists until they resync, and a person can't tell whether what they see is what's actually
shared.

## Decision

The app keeps no local copy of app data. If it can reach Firestore, it shows what's in the shared
database; if it can't, it says so and blocks edits.

- Firestore uses the memory cache only (`MemoryCacheSettings`); disk persistence stays off.
- No Room database, DataStore, or SharedPreferences for app data. Things that feel like local
  preferences, such as the current household, live in Firestore.
- The only thing persisted on the phone is the Firebase Auth / Google sign-in session.
- When the connection is lost, show an app-wide "can't connect" state and disable controls that
  write. Writes are awaited; a failed or timed-out write is reported, never assumed to have succeeded.

## Consequences

- No conflicting lists between phones, and no sync conflicts to resolve.
- The app is unusable without signal, including in stores with poor reception. Accepted deliberately.
- Dependencies that exist only for local storage (Room, DataStore) should be removed once nothing
  uses them.
