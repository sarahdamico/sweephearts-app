# SweepHearts docs

| Page | What it covers |
|---|---|
| [features/app-shell.md](features/app-shell.md) | Bottom tabs, household switcher in the top bar, and what the app does when it can't connect |
| [testing.md](testing.md) | Test layers (unit, security rules, end-to-end UI), harness rules, and what each change must include |
| [data-model.md](data-model.md) | Firestore collections, fields, and what the security rules enforce |
| [features/chore-maker.md](features/chore-maker.md) | Chore Maker: room groups, create/edit form, schedules, chore details and history, deleting chores and rooms |
| [features/chores.md](features/chores.md) | The Chores tab: filters, layout, swipe actions (backdate / push / skip / due now), next due date, history rules |
| [features/reminders.md](features/reminders.md) | Chore reminders: notifications at chosen times about chosen people's chores, set up for yourself or your kids, scheduled on each phone |
| [features/welcome-tour.md](features/welcome-tour.md) | The welcome tour: a guided overlay for parents and kids on first launch, replayable from Settings |
| [features/history.md](features/history.md) | The History tab: a week dashboard of counts, done by day, who did what, and each day's activity |
| [features/settings.md](features/settings.md) | The Settings tab: your name, household entry point, sign out, delete account |
| [features/shopping.md](features/shopping.md) | The Shopping tab: store lists, store chips, manual ordering, duplicates, shopping trips and the one-shopper lock |
| [features/vacations.md](features/vacations.md) | Vacations: per-chore vacation rules, setting up a vacation, how chores move, vacation days |
| [features/clean-sweep.md](features/clean-sweep.md) | The Clean Sweep: year-end review unlocked Dec 24, stats, and one-tap schedule suggestions |
| [features/kids-mode.md](features/kids-mode.md) | Kids mode: kid and parent roles, the kid's app, paid chores reviewed by parents, and wallets |
| [features/households-and-pairing.md](features/households-and-pairing.md) | Sign-in, name, starting/joining/switching/leaving households, invites, account deletion |
| [adr/0001-online-only-no-local-data.md](adr/0001-online-only-no-local-data.md) | Why the app keeps no local copy of data |
| [adr/0002-google-sign-in-and-households.md](adr/0002-google-sign-in-and-households.md) | Why Google sign-in, and how household membership works |
| [adr/0003-stay-on-the-free-spark-plan.md](adr/0003-stay-on-the-free-spark-plan.md) | Why the project has no billing, and what that rules out |

Ideas for later, not yet specified:

- Instant push alerts, such as a parent hearing the moment a kid sends a chore for review (needs Cloud Functions on the Blaze plan).
