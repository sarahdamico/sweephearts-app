# Chore Maker

**Status:** Built.

## Overview

Where chores and rooms are set up: create, edit, and delete chores, organize them by room, and review
or correct each chore's history. Parents open it from [Settings](settings.md); kids have no way in.
Doing chores happens on the [Chores tab](chores.md).

## List

- Chores of the current household, grouped under collapsible room headings.
- Rooms in alphabetical order, then **No room** for chores without one. Every group starts collapsed,
  and stays as you left it when you open a chore and come back.
- Only chores that repeat are listed. One-time chores, done or not, aren't, and search doesn't find
  them: they're edited by tapping them on the [Chores tab](chores.md#actions) or in
  [History](history.md).
- Chores alphabetical within each group. Each row shows the chore name, a short schedule summary
  (e.g. "Every 2 weeks: Mon, Thu"), the next due date, and the assignee (same rule as the Chores tab:
  **You**, the member's name, or nothing for Anyone).
- Top of the screen: the **Chore Maker** title, **New room** and **New chore** buttons, and a
  **Search chores** box. Typing narrows the list to chores whose names contain the text, ignoring
  case, and opens every group with a match. "No chores match" shows when nothing does. Clearing the
  box brings back the collapsed groups.
- Tapping a chore opens its [details](#chore-details).

## Create and edit form

| Field | Rules |
|---|---|
| **Name** | Required, 1–60 characters. |
| **Room** | Optional. Pick an existing room, or **+ New room** to create one without leaving the form. |
| **Assigned to** | **Anyone** (default) or one household member. Choosing a [kid](kids-mode.md) adds a required **Pays** amount, in dollars and cents. |
| **Repeat** | One of the schedules below. A new chore from the Chore Maker starts as **Every 7 days**; choosing **One-time** there notes that the chore will show on the Chores tab instead. |
| **During vacations** | **Before**, **After**, **Before and after**, **Skip**, or **Ask** (default). See [vacations.md](vacations.md). If an upcoming vacation covers one of this chore's occurrences, the form also asks what to do for that vacation. |
| **Due date** | Labelled "First due" when creating, "Next due" when editing. Pre-filled with the first date the schedule allows on or after today; editable. When editing, changing the schedule refreshes the suggestion, but the user can override it. |

### Schedules

| Repeat | Settings | Example |
|---|---|---|
| **One-time** | None beyond the due date. | "Clean the gutters" on Apr 12 |
| **Every X days** | X ≥ 1. | Every 3 days |
| **Days of the week** | One or more weekdays, and **every X weeks** (X ≥ 1, default 1). | Every 3 weeks on Monday; every week on Mon, Wed, Fri |
| **Days of the month** | Any number of days picked on a 1–31 grid, plus a **Last day of the month** checkbox. At least one is needed. | The 15th; the 10th, 20th, and last day |
| **Day of the year** | A month and day. | Mar 15 every year |

How each schedule picks the next due date is on the [Chores tab page](chores.md#next-due-date).

## Chore details

Opened by tapping a chore. Shows the name, room, assignee, schedule, and next due date, with **Edit**
and **Delete** buttons, then the chore's history, newest first. History reaches back more than a
year, so every date shows its year. Each entry reads like:

- "Done by Sarah | Dec 20, 2026 (backdated, recorded Dec 21, 2026)"
- "Skipped by Mike | Dec 18, 2026"
- "Pushed by Sarah | Dec 21, 2026 -> Dec 24, 2026"
- "Made due now by Mike | Dec 30, 2026 -> Dec 22, 2026"
- "Moved for a vacation | Jul 9, 2027 -> Jul 14, 2027"

Each entry has a delete action behind a confirmation. Deleting follows the
[history rules](chores.md#history): removing the most recent entry restores the chore to how it was.

History entries older than 18 months are deleted automatically, so a full year can be reviewed at the
end of the year.

## Deleting

- **Delete chore** (from details): confirmation, then the chore disappears from every screen for
  good; there is no archive or restore. Its history is kept (not viewable in the app) so it still
  counts toward the year-end review, and expires 18 months after the deletion along with the chore
  record.
- **Delete room** (room heading menu, which also has **Rename**): confirmation, then the room is
  deleted and its chores move to **No room**.
- Rooms are managed only here, not in Settings.

## When a member leaves

Chores assigned to someone who leaves the household switch to **Anyone**. History entries keep the
name they were recorded with.

## Online-only behavior

Offline, every create, edit, and delete control is disabled and the app-wide "can't connect" state
shows (see [ADR 0001](../adr/0001-online-only-no-local-data.md)).

## Data

Rooms, chores, and history are defined in [data-model.md](../data-model.md).
