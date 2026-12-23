# History tab

**Status:** Built.

## Overview

The household's chore activity, one Monday-to-Sunday week at a time, for parents. It shows how much
got done, on which days, and by whom. Kids don't have this tab.

## Week

- The tab opens on this week. Arrows on either side of the title page back through earlier weeks;
  the forward arrow stops at this week.
- The title says **This week**, **Last week**, or **Week of Mar 1**, with the dates underneath
  ("Mar 15 to 21"). Weeks outside this year add the year ("Week of Mar 2, 2026", "Mar 2 to 8, 2026"),
  and a week across New Year names both years ("Dec 28, 2026 to Jan 3, 2027").
- A completion counts on the day it was done, so a backdated one lands in the week it was backdated
  to. Everything else counts on the day it was recorded.

## Dashboard

| Part | What it shows |
|---|---|
| Counts | **Done**, **Skipped**, and **Moved** (pushes, due-now changes, and vacation moves) for the week. |
| Done each day | A bar per day, Monday first, on one baseline. Only the busiest day is labeled with its number; each bar tells screen readers its day and count. |
| Who did what | A badge per person with how many chores they did, most first. |
| Activity | Each day with anything recorded, newest first, under its heading ("Today", "Yesterday", "Mon, Mar 15"). Each entry is a card with the chore name and badges for what happened ("Done", "Skipped", "Pushed to Sat, Mar 20"), who did it, and the chore's room. |

A week with nothing recorded shows the counts at zero and "Nothing recorded this week."

## Deleting

Swiping an activity card left uncovers a red **Delete**, the way a chore card uncovers Done on the
[Chores tab](chores.md#actions). Delete asks to confirm, then works like deleting from the chore's
[details page](chore-maker.md#chore-details): deleting a chore's most recent entry puts the chore back
to the due date it had before; deleting an older one only removes the record. Offline, cards don't
swipe open.

Tapping or pressing and holding an activity card opens its chore's edit form, the same as on the
[Chores tab](chores.md#actions). Nothing opens for a chore that's been deleted, or offline.

## Loading

The week is read once from the server when the tab opens, and again on each change of week. Pulling
down on the dashboard reloads the week on show, which picks up anything recorded on other phones
since. A failed load says so, with **Try again**.

Deleted chores' history still counts. History expires after 18 months, like the
[Chores tab's history](chores.md#history).

## Data

History entries are defined in [data-model.md](../data-model.md).