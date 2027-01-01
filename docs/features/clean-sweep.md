# The Clean Sweep

**Status:** Built.

## Overview

A year-end review of the household's chores, built to help reorganize the schedule for the coming
year: which chores keep getting skipped or pushed, which should happen more or less often, and which
are really done on a different day than scheduled. It opens with "When the dust settles…" and ends
with concrete suggestions that can be applied in one tap. It also sums up the year's grocery
spending.

## Availability

- The current year's review can be opened any time, in every build. Before **December 24** (phone's
  local date) it's the year so far.
- Covers January 1 through December 31 of that year, using history up to the day it's viewed.
- From Dec 24 through Jan 31 a card on the [Chores tab](chores.md) says "The Clean Sweep is here",
  dismissible per user.
- [Settings](settings.md) has a **The Clean Sweep** entry with a button per year: this year ("2027 so
  far" until Dec 24, then "2027"), and last year's while its history lasts (18 months).
- Household-wide: every member sees the same report.

## Data used

- Every chore's history for the year, including deleted chores ([chore-maker.md](chore-maker.md#deleting)).
- Completion dates use `doneOn`, the day it was actually done, so backdated entries count on the right
  day.
- Vacation moves are excluded from every count and rule below.
- An **occurrence** is closed by one `completed` or `skipped` entry. An occurrence counts as
  **pushed** if at least one Push happened between it and the previous occurrence.

## Layout

One scrolling page, in this order.

1. **When the dust settles…** Headline numbers for the year: chores done, % done on time (on or
   before the due date), skips, pushes, backdates, and days on vacation.
2. **Suggestions.** The reorganizing advice, most impactful first (see below). Each card explains
   why, in plain numbers, and has **Apply** and **Dismiss**.
3. **Groceries.** The year's shopping trips in numbers (see [Groceries](#groceries)).
4. **Chore by chore.** Every chore with any history this year, alphabetical: times done, skipped,
   pushed, backdated, and average days late. Deleted chores are marked "(deleted)".

## Groceries

Computed from the year's [finished shopping trips](shopping.md#finished-trips). With none, it says so.
A number that can't be known, such as a tied top store, is left out.

| Number | How it's worked out |
|---|---|
| Total spent, average per trip, biggest trip | Only trips with a cost. A note says how many have none. |
| Average per week | Total spent, over the weeks from January 1, or from the first trip ever recorded if that's later, through today or December 31. At least one week. |
| Shopping trips | Every finished trip, with or without a cost. |
| Time shopping, average time per trip | From starting a trip to finishing it. A trip over 4 hours was left open by mistake and isn't counted. |
| Usual shopping day, top store | The weekday with the most trips, and the store bought from on the most trips. |
| Most bought | The 5 items bought on the most trips, ignoring case; ties are alphabetical. |

## Suggestions

Only for chores that still exist and had at least 4 occurrences in the year. A chore gets at most
one suggestion of each kind, and none that would leave its schedule unchanged. **Apply** asks for
confirmation, then edits the chore and records nothing in its history (the schedule changes, not an
occurrence). The chore keeps its due date, and the new schedule takes over from its next completion.
Thresholds are starting values to tune; they live together in the code as named constants.

| Kind | Fires when | Suggests |
|---|---|---|
| **Less often** | Skipped + pushed occurrences ≥ 50% of occurrences. | The interval it was actually done at: the median days between completions. |
| **More often** | Due now used on ≥ 30% of occurrences, or the median days between completions ≤ 75% of the scheduled interval. | The median days between completions. |
| **Different day** | Days-of-the-week chore where ≥ 60% of completions fell on one weekday other than a scheduled one. | Swap the scheduled weekday for the one it's actually done on. "Never gets done on Monday: done on Tuesday 9 times out of 12." |
| **Different date** | Day-of-the-month or day-of-the-year chore done a median of 3 or more days late. | Move the date by that median. |
| **Delete it?** | No completions at all, only skips and pushes. | Delete the chore. |
| **Reassign** | Assigned chore whose completions were ≥ 70% by one other member. | Assign it to that member. |

When a days-of-the-week chore is scheduled on several days, **Different day** swaps out the scheduled
day it is least often done on. **Different date** that would pass the 31st moves the chore to the last
day of the month; it's only offered for a one-day monthly schedule.

Converting an interval to a schedule: Every X days takes the median directly. Days of the week
becomes every *round(median / 7)* weeks (at least 1) on the same weekdays. Day of the month and day
of the year can't express other intervals, so they suggest switching to Every X days.

Example card: "**Wipe baseboards** was skipped or pushed 7 of 10 times. You actually did it about
every 6 weeks. **Change to every 6 weeks?**"
