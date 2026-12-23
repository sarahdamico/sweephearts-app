# Chore reminders

**Status:** Built.

## Overview

Notifications at the times people choose, listing the chores due that day for the family members
they choose. Parents can set them up for their kids. Each phone schedules its own reminders, so the
project stays on the free Spark plan ([ADR 0003](../adr/0003-stay-on-the-free-spark-plan.md)): there
is no server sending pushes.

## Setting them up

**Settings > Reminders** lists the viewer's reminders under **Your reminders**, and for a parent,
each kid's under **Alex's reminders**. A note under each kid's says their reminders ring on the kid's
phone, which needs SweepHearts and notifications allowed. Each reminder is a card with its time,
days, and people, and a switch to turn it off without deleting it.

**Add reminder** or tapping a card opens the editor:

| Setting | Rules |
|---|---|
| Time | Hour, minute, and AM/PM. New reminders start at 7:00 AM. |
| Days | Any of Mon–Sun; at least one. New reminders start with every day. |
| Chores of | Any household members, plus **Anyone (unassigned chores)**; at least one. A kid's reminder covers only the kid's own chores, since a kid's phone can read only those. |

Cards describe the days as **Every day**, **Weekdays**, **Weekends**, or the days themselves
("Mon, Wed, Fri").

## The notification

At the reminder's time, its phone reads the chores and posts one notification, or nothing when
nothing is due:

- Title: "3 chores due today" ("1 chore due today").
- Text: the chores by name, alphabetically, up to five, then "and 2 more". Expanded, it lists them all.
- The household's name, for people in more than one.
- Tapping it opens the app.

It counts active chores due today or overdue that belong to the reminder's people, and unassigned
ones when it covers Anyone. A [vacation](vacations.md) day has nothing due, as on the Chores tab.

## How the phone keeps time

- The phone sets an alarm for each of its person's reminders. When one rings, the app reads the
  reminder and the chores from the server, posts the notification, and sets the next alarm. With no
  connection at that moment, it posts as soon as one returns.
- Alarms are set again after the phone restarts or the app updates, whenever someone signs in or
  out, after any change on the Reminders page, and every few hours in the background. That's how a
  reminder a parent sets up reaches the kid's phone without the kid opening the app.
- Android 12+ asks the person to allow alarms to ring on time. Without it, reminders can come a
  little late while the phone sleeps, and the Reminders page offers **Allow**.

## Permission to notify

On Android 13+, the app asks to allow notifications when the person saves a reminder for themself,
from **Turn on** on the Reminders page when they're off, and when the app opens while the person has
a reminder turned on but notifications aren't allowed, which is how a kid's phone gets asked. It
doesn't ask at sign-in otherwise: Android stops showing the prompt after it's declined twice.

## Data

Reminders are stored as [data-model.md](../data-model.md#householdshouseholdidremindersreminderid)
describes.