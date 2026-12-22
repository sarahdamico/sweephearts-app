# Households and pairing

**Status:** Built: sign-in, the name step, households, invites, the household page, sign out, and
account deletion. Sign out and Delete account sit in an Account card in Settings until the Settings
rebuild moves them.

## Overview

A household is a shared space for chores and shopping lists. People sign in with Google, give the
app their name, then start a household or join one by scanning a QR code from someone already in it.
Everything a household owns is visible only to its members.

## First launch

1. **Sign in with Google.** One tap using the account already on the phone (Credential Manager).
2. **Enter your name.** Pre-filled from the Google account's display name; editable. Required,
   1–40 characters after trimming. This is the only profile information the app collects.
3. **Start or join.** Two buttons:
   - **Start a new household** asks for a household name (required, 1–40 characters), creates it with
     you as the only member, and opens it.
   - **Join a household** offers **Scan QR code** (Google's code scanner, which needs no camera
     permission) and a field to type the code. On success, opens the joined household.

A returning user (signed in, has a name, belongs to at least one household) skips straight to their
current household. A signed-in user with a name but no households lands on step 3.

## Current household

- The app always shows one household at a time. Its name is shown at the top of the app.
- The current household is stored in Firestore (`users/{uid}.currentHouseholdId`), not on the phone,
  so the app reopens to it after a restart, a reinstall, or on a new phone.
- If the current household no longer exists or you are no longer a member, fall back to another
  household you belong to, or to the start-or-join screen if there are none.

## Household settings page

Reached from Settings. Everything here applies to the current household unless noted.

| Action | Behavior |
|---|---|
| **Add to household** | Asks whether you're adding an adult or a [kid](kids-mode.md), then creates an invite for that role and shows its QR code plus the typed code (e.g. `K7P-29X`) and a countdown. Kids are marked "(kid)" in the member list. |
| **Join household** | Same scan / enter-code flow as first launch. Joining switches you to that household. |
| **Switch household** | Lists every household you belong to; picking one makes it current. |
| **Start a new household** | Same as first launch; the new household becomes current. |
| **Members** | Lists members by display name. Duplicate names are allowed. |
| **Rename household** | Any member can rename. Same validation as creation. |
| **Leave household** | Removes you. If you are the last member, or the only parent, warn first: leaving deletes the household and all its data, for any kids too. |
| **Test connection** | Writes then reads back a document in this household, reading from the server, and shows success or the error plus round-trip time. |

**Change your name** lives on the main Settings page and updates your name in every household you
belong to.

## Invites

- An invite is a 6-character code drawn from an unambiguous alphabet (no `0`, `O`, `1`, `I`, `L`),
  displayed as `XXX-XXX`. Input is case-insensitive and ignores the dash and spaces.
- The QR code encodes `sweephearts://join?code=XXXXXX`.
- Valid for 10 minutes from creation. Any number of people can use it while valid.
- Opening **Add to household** again creates a new invite; older unexpired invites keep working
  until they expire.
- Scanning or entering a code for a household you already belong to just switches to it.
- Expired or unknown code: show "This code has expired or doesn't exist. Ask for a new one." and
  stay on the join screen.
- If the scanner can't open, or scans something that isn't a SweepHearts code, say so and point to
  the code field.

## Roles

There are none. Every member can do everything: rename the household, invite people, edit and delete
any data. No member can remove another member; people only remove themselves.

## Leaving, deleting, and account deletion

- **Leave** removes you from the household's members and from your `householdIds`. If it was your
  current household, switch to another one, or go to the start-or-join screen.
- **Last member leaves:** after the warning, the client deletes every document under the household,
  then the household itself.
- **Delete my account** (main Settings page, behind a confirmation): leaves every household, applying
  the last-member rule to each, deletes `users/{uid}`, then deletes the Firebase Auth user. Firebase
  only deletes accounts that signed in within about five minutes, so an older session signs in again
  before anything is deleted, and a late refusal signs in again and retries. This exists because the Play Store
  requires it for apps with accounts.
- **Sign out** returns to step 1 of first launch.

## Online-only behavior

Every screen in this flow needs a live connection (see
[ADR 0001](../adr/0001-online-only-no-local-data.md)). If a write fails or the app is offline, show
the error and leave the screen as it was; never pretend the action succeeded.

## Data and security

The documents behind this feature and the rules that protect them are in
[data-model.md](../data-model.md).
