# Chores tab

**Status:** Built.

## Overview

The home tab: what needs doing, and the place to mark it done. Chores are created and edited only in
Chore Maker; this tab has no create or edit controls.

## What's shown

- Active chores of the current household whose due date falls in the selected filter, plus every
  overdue chore regardless of filter.
- Each chore appears once, at its next due date. A chore repeating Mon/Wed/Fri shows only its next
  occurrence; completing or skipping it reveals the following one.
- Completed chores disappear from this tab immediately. They are kept in the chore's history (see
  [History](#history)).

On a [vacation](vacations.md) day the tab shows no chores, just "On vacation: *name*, back *date*".
From Dec 24 through Jan 31 a dismissible card at the top opens [The Clean Sweep](clean-sweep.md).

## Filters

Two dropdowns at the top, each a pill showing its current choice:

| Dropdown | Options | Default |
|---|---|---|
| Time frame | **Today**, **Today & tomorrow**, **Next 7 days**, **All dates** | Today |
| People | **Mine** (assigned to me or to Anyone), **Everyone** | Mine |

"Today" means the phone's local date. Overdue chores always show, whatever the time frame.

The phone remembers each person's choices, so the tab opens on them every time, even after the app
is closed. The [Shopping tab](shopping.md)'s store filter isn't remembered.

With nothing to show, the tab shows a sparkle and "All done for today. Enjoy your home!"

## Layout

- Sections in this order, each shown only if it has chores: **Overdue**, **Today**, **Tomorrow**, then
  one heading per later date (e.g. "Thu, Dec 24").
- Chores aren't grouped by room. Within a section, they're sorted alphabetically by name.
- Each chore is a card with its name and badges: its room (if any), so two chores with the same
  name can be told apart; who it's assigned to (**You** for the current user, the member's name for
  anyone else, nothing for Anyone); what it pays a kid; and, when overdue, its due date ("due Tue").

## Actions

Any member can act on any chore, whoever it's assigned to.

A round **+** button at the bottom right adds a chore: it opens the same form, starting as a one-time chore. It sits above the Undo bar while that shows, and is hidden offline.

**Tapping or pressing and holding a chore card** opens the chore's edit form (the [Chore Maker's](chore-maker.md#create-and-edit-form) form, with **Delete chore** at the bottom after a confirmation). Tapping a card that's swiped open closes it instead. Offline, nothing opens.

**Swiping a chore card to the left** uncovers a green **Done** button on its right edge. **Swiping it
to the right** uncovers the other actions on its left edge, each a small colored icon with its label
underneath:

| Chore is… | Swipe actions, in this order |
|---|---|
| Overdue or due today | **Backdate**, **Push**, **Skip** |
| Due in the future | **Backdate**, **Push**, **Skip**, **Due now** |

| Action | Effect |
|---|---|
| **Done** | Records a completion dated today. |
| **Backdate** | A date picker (typed date, with the calendar one tap away) limited to today or earlier; records a completion on the chosen date. |
| **Push** | A date picker limited to today or later, with vacation days greyed out on its calendar; records a push, and the due date becomes the chosen date. The schedule carries on from there. |
| **Skip** | Records a skip; the chore moves to its next occurrence. A skipped one-time chore is retired without being done and doesn't come back. |
| **Due now** | Makes the chore due today, so it shows under Today. Not available on a vacation day. |

After any action, show an **Undo** bar for about 5 seconds. Undo deletes the history entry the action
created, which restores the chore exactly as it was.

## Next due date

When a chore is completed on date *D* (today, or the backdated date) or skipped (*D* = today):

| Schedule | Next due date |
|---|---|
| One-time / specific date | None. Completing or skipping it retires the chore. |
| Every *X* days | *D* + *X* for a completion. For a skip, the later of today and the current due date, + *X*. |
| Days of the week, every *W* weeks | First scheduled weekday after the later of *D* and the current due date, in an "on" week. Weeks run Monday–Sunday; the week containing the current due date is "on", and so is every *W*th week after it. |
| Days of the month | First picked day after the later of *D* and the current due date, in this month or the next. **Last day** is its own option. Two picks landing on the same date in a short month count once. A numbered day the month doesn't have (e.g. the 31st) falls on that month's last day. |
| Day of the year | First occurrence of the month and day after the later of *D* and the current due date. Feb 29 falls on Feb 28 in non-leap years. |

If the result falls inside a [vacation](vacations.md), the chore's vacation rule (or the answer
given when the vacation was set up) decides the date instead.

Examples:

- A Mon/Wed/Fri weekly chore due Wednesday and done Tuesday next comes due Friday.
- A Mon/Thu chore every 2 weeks, due Thursday of week 1 and done on time, next comes due Monday of
  week 3.
- An every-3-days chore due Monday and done Wednesday next comes due Saturday.
- A chore missed several times shows once as overdue, and completing it moves it to the next
  scheduled date after today.

## History

Every completion, skip, push, due now, and [vacation](vacations.md) move is saved as a history entry on that chore: what happened, who did
it, when it was recorded, and the due date before and after. Entries are viewed and deleted from the
chore's details in [Chore Maker](chore-maker.md#chore-details), and expire after 18 months.

- Deleting the chore's **most recent** entry restores the due date the chore had before it, so a
  wrongly checked-off chore comes back to the list. A retired one-time chore becomes active again.
- Deleting an older entry only removes the record; the current due date is unchanged.

## Online-only behavior

Offline, chore cards don't swipe open, so no action can run, and the app-wide "can't connect" state shows
(see [ADR 0001](../adr/0001-online-only-no-local-data.md)). An action that fails shows an error and
leaves the list unchanged.

## Data

Chore documents and their history entries are defined in [data-model.md](../data-model.md).
