# Firestore data model

**Status:** Built. Everything the app stores follows this model. There is no data to migrate and no
backwards compatibility to keep. Proposed fields for kids mode live in
[kids-mode.md](features/kids-mode.md#proposed-data) until it is built.

## Overview

All app data lives in one Firestore database. Each person has a `users` document; everything else
belongs to a household and lives under `households/{householdId}`. Security rules give household
data only to that household's members.

## Collections

### `users/{uid}`

`uid` is the Firebase Auth user ID. Only that user can read or write it.

| Field | Type | Notes |
|---|---|---|
| `name` | string | Display name, 1–40 characters. |
| `householdIds` | array of string | Every household this user belongs to. |
| `currentHouseholdId` | string or null | The household the app opens to. |
| `kidMessagesSeenAt` | map: householdId → timestamp, or absent | Kids only: when they last opened Messages in each household. A decision after it shows the red dot. |
| `createdAt` | timestamp | Server timestamp. |

### `households/{householdId}`

`householdId` is a Firestore auto-ID.

| Field | Type | Notes |
|---|---|---|
| `name` | string | 1–40 characters. Any member can change it. |
| `members` | map: uid → member | Membership. A key's presence is what makes someone a member. |
| `members.{uid}.name` | string | Copy of `users/{uid}.name`, so members can see each other's names without reading other users' documents. Updated in every household when the user renames. |
| `members.{uid}.joinedAt` | timestamp | |
| `members.{uid}.inviteCode` | string or absent | The invite used to join; absent for the creator. Security rules check it. |
| `createdAt` | timestamp | |
| `createdBy` | string | uid. Informational only; grants nothing. |
| `kids` | array of string or absent | uids of the members who are [kids](features/kids-mode.md#roles); every other member is a parent. Set when a kid joins and shrinks only when a kid leaves. |
| `shoppingTrip` | map or null | The active [shopping trip](features/shopping.md#shopping-trips); null when nobody is shopping. |
| `shoppingTrip.byUid` | string | The shopper. Starting a trip requires `shoppingTrip` to be null; **Take over** replaces it. |
| `shoppingTrip.byName` | string | For the "Sarah is shopping" banner. |
| `shoppingTrip.startedAt` | timestamp | |

Subcollections are listed in the feature that owns them:

- `connectionTests/{uid}`: scratch document for the **Test connection** button
  ([households-and-pairing.md](features/households-and-pairing.md)).
- `rooms/{roomId}`, `chores/{choreId}`, `chores/{choreId}/history/{entryId}`, `stores/{storeId}`,
  `shoppingItems/{itemId}`, `shoppingTrips/{tripId}`, `vacations/{vacationId}`, and `cleanSweeps/{year}`: below.
- `maintenance/cleanup`: when the [daily cleanup](#daily-cleanup) last ran.

### `households/{householdId}/rooms/{roomId}`

Managed in [Chore Maker](features/chore-maker.md).

| Field | Type | Notes |
|---|---|---|
| `name` | string | 1–40 characters. |

### `households/{householdId}/chores/{choreId}`

Behavior: [chores.md](features/chores.md) (doing) and [chore-maker.md](features/chore-maker.md)
(setting up).

Dates are calendar dates as `YYYY-MM-DD` strings in the phone's local time zone, not timestamps, so
"due Tuesday" means Tuesday wherever the phone is.

| Field | Type | Notes |
|---|---|---|
| `name` | string | |
| `roomId` | string or null | A room in this household; null = no room. |
| `assignedTo` | string or null | A member's uid; null = Anyone. |
| `schedule.type` | string | `once`, `everyXDays`, `daysOfWeek`, `dayOfMonth`, or `dayOfYear`. |
| `schedule.intervalDays` | number | `everyXDays` only. ≥ 1. |
| `schedule.daysOfWeek` | array of number | `daysOfWeek` only. ISO weekdays, 1 = Monday … 7 = Sunday. |
| `schedule.intervalWeeks` | number | `daysOfWeek` only. ≥ 1; 1 = every week. |
| `schedule.daysOfMonth` | array of number | `dayOfMonth`: the days picked, 1–31, ascending. Can be empty when `lastDay` is true. |
| `schedule.lastDay` | boolean | `dayOfMonth`: whether the month's last day is picked too. |
| `schedule.dayOfMonth` | number | `dayOfYear`: 1–31. `dayOfMonth`: written alongside `daysOfMonth` only when the schedule is one day (1–31, or 0 for the last day), for older versions of the app. A chore with only this field was saved before several days were allowed and reads as that one day. |
| `schedule.month` | number | `dayOfYear` only. 1–12. |
| `dueDate` | string | Next due date. For `once`, the date it's due. |
| `active` | boolean | False once a `once` chore is completed or skipped. Only active chores appear on the Chores tab. |
| `vacationRule` | string | `before`, `after`, `beforeAndAfter`, `skip`, or `ask` (default). See [vacations.md](features/vacations.md). |
| `rewardCents` | number or null | What an approved completion pays, in whole cents ($0.01 to $1,000.00). Set only when `assignedTo` is a [kid](features/kids-mode.md); null otherwise. |
| `deletedAt` | timestamp or absent | Set when the chore is deleted. Deleted chores are hidden everywhere in the app; the document and its history are kept for the year-end review. |
| `expiresAt` | timestamp or absent | Deleted chores only: `deletedAt` + 18 months. The [daily cleanup](#daily-cleanup) deletes the chore after this. |
| `createdAt` | timestamp | |
| `createdBy` | string | uid |

### `households/{householdId}/chores/{choreId}/history/{entryId}`

One entry per completion, skip, push, due now, or vacation move. Entries are never edited, only
created or deleted.

| Field | Type | Notes |
|---|---|---|
| `type` | string | `completed`, `skipped`, `pushed`, `dueNow`, or `vacationMove`. |
| `vacationId` | string or absent | `vacationMove` only. |
| `doneOn` | string or absent | `completed` only: the date it was done (today or backdated). |
| `byUid` | string | Who recorded it. |
| `byName` | string | Their name at the time, so history still reads correctly after they leave. |
| `recordedAt` | timestamp | Server timestamp. |
| `dueDateBefore` | string | The chore's `dueDate` before this entry. |
| `dueDateAfter` | string or null | The chore's `dueDate` after; null if a `once` chore was retired (completed or skipped). |
| `expiresAt` | timestamp | `recordedAt` + 18 months. The [daily cleanup](#daily-cleanup) deletes the entry after this. |

Undo and history deletion restore the chore from the most recent entry's `dueDateBefore` (and set
`active` back to true), in the same batch that deletes the entry.

### `households/{householdId}/stores/{storeId}`

Managed on the [Shopping tab](features/shopping.md).

| Field | Type | Notes |
|---|---|---|
| `name` | string | 1–40 characters. |

### `households/{householdId}/shoppingItems/{itemId}`

| Field | Type | Notes |
|---|---|---|
| `name` | string | 1–100 characters. |
| `storeId` | string or null | null = Any store. |
| `position` | number | Sort key within the store's group, ascending. Reordering gives the moved item a value between its new neighbours, so only that one document is written. |
| `checked` | boolean | Only true during a shopping trip. |
| `createdAt` | timestamp | |
| `createdBy` | string | uid |

### `households/{householdId}/shoppingTrips/{tripId}`

A [finished shopping trip](features/shopping.md#finished-trips). Never edited. The trip in progress is
the household's `shoppingTrip` instead.

| Field | Type | Notes |
|---|---|---|
| `boughtOn` | string | `YYYY-MM-DD`, the day the trip was finished. |
| `items` | array of map | What was checked: `name`, and `storeName` (string, or null for Any store). Copies, so they still read correctly after the item or store is gone. |
| `totalCents` | number or null | What the trip cost, in whole cents ($0.00 to $10,000.00); null when it wasn't entered. |
| `byUid`, `byName` | string | The shopper, and their name at the time. |
| `startedAt` | timestamp | Copied from `shoppingTrip.startedAt`. |
| `finishedAt` | timestamp | Server timestamp. |
| `expiresAt` | timestamp | When it was finished + 18 months. The [daily cleanup](#daily-cleanup) deletes it after this. |

### `households/{householdId}/vacations/{vacationId}`

Behavior: [vacations.md](features/vacations.md).

| Field | Type | Notes |
|---|---|---|
| `name` | string | 1–40 characters. |
| `startDate` | string | `YYYY-MM-DD`, first vacation day. |
| `endDate` | string | `YYYY-MM-DD`, last vacation day (inclusive). |
| `choices` | map: choreId → string | For every affected chore: `before`, `after`, `beforeAndAfter`, or `skip`. Copied from the chore's rule (`skip` for a `skip` chore), or answered at setup for `ask` chores. Used by later next-due calculations. |
| `originalDueDates` | map: choreId → string | Each moved chore's `dueDate` before the vacation moved it, for Edit and Cancel. |
| `movedDueDates` | map: choreId → string | Where the vacation moved each chore. Absent for a `once` chore it retired. Edit and Cancel only undo a move while the chore is still there. |
| `moveEntryIds` | map: choreId → string | The `vacationMove` history entry written for each moved chore, deleted when the move is undone. |
| `createdAt` | timestamp | |
| `createdBy` | string | uid |

### `households/{householdId}/reminders/{reminderId}`

A [chore reminder](features/reminders.md). It rings on the phone of the person it's for.

| Field | Type | Notes |
|---|---|---|
| `forUid` | string | The member whose phone it rings on. |
| `minuteOfDay` | number | When it rings, in minutes after midnight on the phone's clock (0–1439). |
| `daysOfWeek` | array of number | ISO weekdays it rings on, 1 = Monday … 7 = Sunday. |
| `people` | array of string | uids whose chores it covers. A kid's reminder covers just the kid. |
| `includesAnyone` | boolean | Whether it covers unassigned chores too. Always false for a kid's. |
| `enabled` | boolean | Off reminders stay listed but don't ring. |
| `updatedAt` | timestamp | Server timestamp. |

Security rules: parents manage every reminder in the household. A kid may read, add, change, and
remove only their own, and only covering their own chores (`people` is just them, `includesAnyone`
is false), since a kid's phone may read only the kid's chores.
### `households/{householdId}/cleanSweeps/{year}`

Per-year state for [The Clean Sweep](features/clean-sweep.md). The report itself is computed from
chore history on the phone, not stored.

| Field | Type | Notes |
|---|---|---|
| `dismissedSuggestions` | array of string | `{choreId}:{kind}` for each dismissed or applied suggestion. |
| `cardDismissedBy` | array of string | uids who dismissed the Chores-tab card. |

### `households/{householdId}/submissions/{submissionId}`

A chore a [kid](features/kids-mode.md) sent for review, and the parents' decision.

| Field | Type | Notes |
|---|---|---|
| `choreId`, `choreName` | string | The chore, and its name when sent. |
| `kidUid`, `kidName` | string | Who sent it. |
| `rewardCents` | number | What approving pays, copied from the chore when sent. |
| `doneOn` | string | `YYYY-MM-DD`, the day the kid sent it; approving records the chore as done that day. |
| `sentAt` | timestamp | Server timestamp. |
| `comment` | string or null | The kid's optional note. |
| `status` | string | `pending`, `approved`, `denied`, or `doneByParent` (a parent completed or moved the chore first). |
| `decidedByUid`, `decidedByName`, `decidedAt` | string, string, timestamp, or absent | The parent who decided. |
| `decisionComment` | string or null | The parent's optional note for the kid. |
| `expiresAt` | timestamp | `sentAt` + 18 months. The [daily cleanup](#daily-cleanup) deletes it after this. |

### `households/{householdId}/wallets/{kidUid}`

A kid's wallet in this household.

| Field | Type | Notes |
|---|---|---|
| `balanceCents` | number | The balance, in whole cents. |

Each change is an entry under `wallets/{kidUid}/entries/{entryId}`: `type` (`approved`, `added`, or
`subtracted`), `deltaCents`, `balanceAfterCents`, `choreName` and `submissionId` for an approval,
`byUid`, `byName`, `at`, and `expiresAt` (`at` + 18 months, removed by the daily cleanup; the balance
stays).

### `invites/{code}`

The document ID is the 6-character code without the dash, upper-case.

| Field | Type | Notes |
|---|---|---|
| `householdId` | string | |
| `createdBy` | string | uid |
| `expiresAt` | timestamp | Creation time + 10 minutes. |
| `role` | string or absent | `parent` or `kid`: what whoever joins with it becomes. Absent means `parent`. |

Expired invites are never deleted. The rules reject them, and the app can't find them to delete
them because invites can't be listed. Each is a few bytes.

## Security rules

Rules live in `firestore.rules` and are tested against the Firestore emulator
(`firestore-tests/`). What they must enforce:

- **Everything requires sign-in.**
- **`users/{uid}`:** read and write only when `request.auth.uid == uid`.
- **Parents and kids:** a member listed in `kids` is a kid; any other member is a parent. Nobody's
  role ever changes.
- **`households/{id}` read:** caller is a key in `members`.
- **`households/{id}` create:** `members` contains exactly the caller, with no `inviteCode`, and
  `kids` is empty or absent.
- **`households/{id}` update by a member:** may change their own `members` entry (rename) and remove
  it (leave); a kid who leaves removes themselves from `kids` in the same write, and `kids` changes no
  other way. A parent may also change `name` and `shoppingTrip`. May not touch anyone else's entry. A
  `shoppingTrip` that is set must have `byUid` equal to the caller.
- **`households/{id}` update by a non-member (joining):** may only add their own `members` entry,
  whose `inviteCode` names an invite for this household with `expiresAt` in the future. Joining with
  a kid invite must add them to `kids`; joining with any other invite must leave `kids` alone.
- **`households/{id}` delete:** caller is the only parent (kids may still be members), or the
  household is already gone (so a retried delete whose first attempt went through still succeeds).
- **`households/{id}/{subcollection}/{doc}`:** read and write when the caller is a parent in the
  parent household. Kids may read the chores assigned to them, the vacations, their own
  `submissions`, and their own `wallets/{uid}` and its entries, and may delete those wallet documents
  (the app does when they leave). A kid may create a `submissions`
  document only for a chore assigned to them, with their own `kidUid` and `status` `pending`, and
  can't change it afterwards. Kids may also clear the
  assignee on their own chores only in the write that removes them from the household. A household's
  subcollections must be deleted *before* the household document, because these rules look up the
  parent.
- **`invites/{code}`:** create only by a parent in `householdId`, with `role` absent, `parent`, or
  `kid`, with a code from the invite
  alphabet and `expiresAt` in the future but no more than 11 minutes after `request.time` (10 minutes
  plus a minute of slack for the phone's clock). Any signed-in user may `get` one by ID. `list` is denied, so
  codes can't be enumerated. No updates. Delete by members of the household.

## Daily cleanup

The project has no billing, so there are no TTL policies or Cloud Functions
([ADR 0003](adr/0003-stay-on-the-free-spark-plan.md)). Instead the app removes expired data itself:

- Runs at most once per household per day, when a parent opens the app. The date of the last run is
  `households/{householdId}/maintenance/cleanup.lastRunOn` (`YYYY-MM-DD`); the run claims the day by
  setting it first, in a transaction, so two phones opening at once don't both run it.
- Deletes every chore `history` entry whose `expiresAt` has passed.
- Deletes every deleted chore whose `expiresAt` has passed, after first deleting any history it
  still has.
- Deletes every finished `shoppingTrips` document whose `expiresAt` has passed.
- Deletes every kid `submissions` document and wallet entry whose `expiresAt` has passed. Wallet
  balances stay.
- A failed run is retried the next time a member opens the app; nothing is shown to the user.

## Multi-document writes

Changes that touch more than one document go in one batch or transaction so they can't half-apply:

- Create household: the `households` document + `users/{uid}` (`householdIds`, `currentHouseholdId`).
- Join: the caller's `members` entry (and `kids`, for a kid invite) + `users/{uid}`.
- Approve a kid's chore (a transaction): the submission's decision + the chore's `dueDate` and a
  `completed` history entry by the kid + the wallet's `balanceCents` + a wallet entry.
- A parent completing, skipping, or moving a chore with a pending submission: the history entry + the
  chore + the submission closed as `doneByParent`.
- Leave: removing the caller's `members` entry (and `kids` entry, for a kid) + `users/{uid}` +
  setting `assignedTo` to null on their assigned chores in that household. The last parent leaving
  deletes the household instead; each kid's app then removes it from their own `users/{uid}`.
- Rename yourself: `users/{uid}.name` + `members.{uid}.name` in every household (one batch; nobody
  belongs to anywhere near Firestore's 500-write batch limit of households).
- Complete, skip, push, or make due now: the new `history` entry + the chore's `dueDate` / `active`.
- Save, edit, or cancel a vacation: the `vacations` document + every affected chore's `dueDate` +
  their `vacationMove` history entries (or deleting them, when undoing).
- Undo, or delete the latest history entry: deleting the entry + restoring the chore.
- Delete a room: setting `roomId` to null on its chores + deleting the room.
- Delete a store: moving its items to Any store (`storeId` null, `position` after the last Any store
  item) + deleting the store.
- Finish a shopping trip (a transaction, which checks the caller is still the shopper): deleting every
  checked item + setting `shoppingTrip` to null + the `shoppingTrips` document.

The exception is deleting a whole household: subcollections first (in batches of up to 500), then
the household document. Firestore doesn't delete subcollections with their parent, and the
security rules need the parent to exist while its children are deleted.
