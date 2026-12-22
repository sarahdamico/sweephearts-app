# Vacations

**Status:** Built.

## Overview

When the household goes away, nobody wants a pile of overdue chores waiting at home. A vacation is a
named date range during which no chores are due. Setting one up moves the chores that would have
come due during it to the day before, the day after, both, or skips them.

The whole household is on vacation together; vacations belong to the household, not to a person.
Any member can create, edit, or cancel one.

## Each chore's vacation rule

Set in the [Chore Maker form](chore-maker.md#create-and-edit-form), field **During vacations**:

| Rule | What happens to the chore's occurrences inside a vacation |
|---|---|
| **Before** | Replaced by one occurrence on the day before the vacation. |
| **After** | Replaced by one occurrence on the day after the vacation. |
| **Before and after** | Replaced by one occurrence on the day before *and* one on the day after. |
| **Skip** | Removed: the chore next comes due at its first normal occurrence after the vacation, and a one-time chore is retired. The same as answering Skip for an Ask chore, without being asked. |
| **Ask** (default) | Decided per vacation when it's set up: Before, After, Before and after, or **Skip** (removed; the chore next comes due at its first normal occurrence after the vacation). |

However many occurrences fall inside the vacation, they collapse into the one (or two) replacements.
A chore with no occurrence inside the vacation is untouched.

Example, vacation Jul 7–13:

- Water plants, every 2 days, rule Before and after: due Jul 6 and Jul 14, then every 2 days from
  when it's done.
- Mow lawn, weekly, normally due Jul 9, rule After: due Jul 14, then back to its usual weekday.
- Clean fridge, day of month 10th, rule Ask, answered Skip: next due Aug 10.

## Vacations page

Reached from [Settings](settings.md). Lists upcoming vacations (soonest first), then past ones, with a
**New vacation** button.

### Setting up a vacation

1. **Name** (required, 1–40 characters, e.g. "Beach trip") and **date range** picked on a calendar.
   The start can be today or later. Vacations can't overlap each other.
2. **Review chores.** Every chore with an occurrence inside the vacation, grouped:
   - **Moving automatically**: Before / After / Before and after / Skip chores, each showing the change,
     e.g. "Mow lawn: Jul 9 → Jul 14".
   - **Your call**: Ask chores, each with a Before / After / Before and after / Skip choice. Every
     one must be answered before saving.
3. **Save.** All the due-date changes are applied together, each recorded in the chore's history as a
   vacation move.

### Editing and cancelling

- **Edit** (upcoming vacations only) reopens the same flow with the new dates; the previous moves are
  undone and the review is redone.
- **Cancel** (upcoming vacations only, after a confirmation) undoes its moves: each affected chore
  whose due date is still the one the vacation set goes back to the due date it had before.
- A vacation in progress can only be ended early, which removes the remaining days; chores due on
  removed days come due as normal.
- Past vacations are read-only.

## During a vacation

- The [Chores tab](chores.md) shows no chores on vacation days, overdue ones included, just
  "On vacation: Beach trip, back Jul 14". Overdue chores reappear the day after.
- Any date calculation that would land a chore inside a vacation applies that chore's rule (or the
  answer given at setup) instead. This covers next-due dates after completing, skipping, or
  backdating.
- **Push** and **Due now** can't pick a vacation day; the calendar greys them out.
- A chore created or edited while an upcoming vacation exists, and having an occurrence inside it,
  gets the vacation question in its form if its rule is **Ask**; other rules apply on their own. A
  first due date that falls inside the vacation is moved when the chore is saved, except that a
  one-time chore the vacation would skip keeps its date.

## Year-end review

Vacation moves aren't counted as skips or pushes in [The Clean Sweep](clean-sweep.md); vacation days
are reported separately.

## Data

Vacations and the per-chore answers are defined in [data-model.md](../data-model.md).
