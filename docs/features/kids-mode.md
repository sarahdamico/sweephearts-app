# Kids mode

**Status:** Being built. Roles, kid invites, the kid's app layout, the role-aware rules, paid
chores, and the kid's To do list are built; reviews and wallets come next. Decisions marked *(proposed)* were made while
writing the spec and can still change.

## Overview

A household can include kids. A kid gets a much simpler app: a checklist of the chores they need to
do, a wallet, and messages from their parents. Each kid chore is worth a dollar amount. When a kid
finishes one, they send it to the parents (with an optional comment), who approve or deny it. An
approved chore counts as done and its amount goes into the kid's wallet; a denied one is as if nothing
happened.

## Roles

- Every member is either a **parent** or a **kid**. Today's members are all parents, and parents
  keep everything they can do now (everyone is still an admin among parents).
- The role is set when someone joins and never changes: a kid stays a kid.
- A kid can't edit chores, see the Shopping tab or Chore Maker, or change their wallet.
- Kids sign in with their own Google account, like everyone else.

## Adding a kid

When a parent taps **Add to household**, the invite dialog asks whether the new member is an adult or
a kid. The invite records that choice, and whoever joins with it gets that role. Everything else about
invites (QR code, typed code, 10-minute expiry) stays as it is.

## The kid view

A kid sees their own bottom bar instead of the parents' four tabs *(proposed)*: **To do** and
**Wallet**, with the round **Messages** button (a letter icon) in the center, matching the parents'
layout below. A red dot on the button means there's a message they haven't seen. The top bar has
the household switcher, since a kid can belong to more than one household, and a gear for Settings.

### To do

- Every chore assigned to this kid that is due today or overdue, as one checklist, alphabetical. It
  doesn't say which are overdue or when anything is due. Each row shows the chore's name and its
  amount, such as "Feed the cat  $1.00".
- Checking a chore opens **I did it**: an optional comment, then **Send to my parents**.
- A sent chore stays on the list, greyed out, labelled **Pending**, and moves to the bottom until a
  parent reviews it. It can't be sent again while it's pending *(proposed)*.
- On a vacation day the list shows "On vacation: Beach trip, back Jul 14" instead, as the parents'
  Chores tab does *(proposed)*.
- A kid can't backdate, skip, push, or make anything due now.

### Wallet

The current balance, and the list of what changed it: approved chores, and parents' additions and
subtractions, newest first.

### Messages

Each decision on something the kid sent: **Approved** (with the amount added) or **Denied**, the
chore, and the parent's comment if there is one, newest first. Opening Messages marks them all seen
and clears the red dot. A denied chore is already back on To do as it was.

### Settings for a kid

Kids keep the parts of Settings that are about them: change their name, sign out, leave the
household, and delete their account. These work exactly as they do for parents, except that a kid
leaves from Settings itself, since kids don't get the household page.

## The parent view

### Assigning chores to a kid

In the [Chore Maker form](chore-maker.md#create-and-edit-form), **Assigned to** lists kids alongside
adults. Choosing a kid shows an **Amount** field (dollars and cents, required, more than zero). The
amount is what each approved completion pays. A kid only ever sees chores assigned to them
specifically; Anyone chores and chores assigned to other people never appear in their view.

Kid chores appear on parents' [Chores tab](chores.md) like any other chore, labelled with the kid's
name and amount, and parents keep every swipe action on them. A parent checking off or backdating a
kid's chore completes it directly: it doesn't go through review and pays nothing.

### The Messages button

When the household has at least one kid, the parents' bottom bar gets a round **Messages** button with
a letter icon in its center, between **Chore Maker** and **Shopping**. Households without kids keep
today's four tabs. A red dot on the button means at least one chore is waiting for review.

The Messages page lists what kids sent, waiting ones first, then decided ones, newest first. Each shows
the kid, the chore, its amount, the kid's comment, and the day it was done. On a waiting one:

- **Approve**, with an optional comment: the chore is completed as done on the day the kid sent it, its
  next due date is worked out as usual, and its amount is added to the kid's wallet. The chore's
  history records the completion with the kid as the person who did it.
- **Deny**, with an optional comment: nothing about the chore changes. It stays due, and the kid sees
  the denial and the comment.

Any one parent's decision settles it for everyone. There are no push notifications (see
[ADR 0003](../adr/0003-stay-on-the-free-spark-plan.md)), so the red dots show what's new when someone
opens the app.

If a parent completes, skips, or otherwise moves a chore while the kid's send is still pending, the
send is closed as **Done by a parent**, pays nothing, and the kid sees that in Messages *(proposed)*.

### Wallets

Each kid has a separate wallet in each household they belong to, holding dollars and cents. Parents
see every kid's balance on the household page, and can **Add** or **Subtract** an amount, for example
a bonus, or paying out. As the parent types the amount, the new balance shows underneath in smaller
text ("New balance: $12.50"). A balance can't go below zero *(proposed)*. Every change is kept as a
wallet entry: what changed it, the amount, who, and when.

## Proposed data

Not part of [data-model.md](../data-model.md) until each piece is built. Roles, invites, and chore
amounts already are.

- `households/{id}/submissions/{submissionId}`: `choreId`, `kidUid`, `doneOn`, `sentAt`, `comment`,
  `status` (`pending`, `approved`, `denied`, `doneByParent`), and the deciding parent's uid, name,
  comment, and time. Kept for 18 months like chore history.
- `households/{id}/wallets/{kidUid}`: `balanceCents` and `messagesSeenAt`, with an `entries`
  subcollection of `{type: approved | added | subtracted, deltaCents, balanceAfterCents, byUid, at,
  submissionId?}`.

Approving writes the submission, the chore, its history entry, the wallet, and a wallet entry in one
batch, so the money and the completion can't get out of step. Adding or subtracting writes the wallet
and its entry together in a transaction, so two parents changing it at once can't lose an update.

## Security rules

Today every member can read and write everything under a household. Kids mode needs role-aware rules:

- Kids can read the chores assigned to them, their own submissions, their own wallet and its entries,
  and the household's name and members. Nothing else, including other kids' chores and wallets.
- Kids can create a submission only for a chore assigned to them, only as `pending`, and can't edit it
  afterwards, except to mark their messages seen on their own wallet.
- Only parents can decide submissions, change wallet balances, or create, edit, or delete chores.
- Roles can't change after joining, and only parents can create invites.

Every one of these needs an emulator test in `firestore-tests/`, like the existing rules.

## Other features

- [Vacations](vacations.md) move kid chores like any others.
- [The Clean Sweep](clean-sweep.md) counts kid chores like any others.
- When a kid leaves or deletes their account, their wallet and its entries are deleted with them,
  and the chores assigned to them become unassigned.
- When the last parent leaves, the household is deleted with everything in it, even if kids are still
  in it. Each kid's app notices the household is gone and takes it off their list, so they land on
  another household or on start-or-join.
