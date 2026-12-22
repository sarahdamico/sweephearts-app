# Kids mode

**Status:** Proposed, not built. This page is a draft design; the open questions at the end need
answers before it becomes issues.

## Overview

A household can include kids. A kid gets a much simpler app: a checklist of the chores they need to
do and a wallet. Each kid chore is worth a dollar amount. When a kid finishes one, they can add
photos and a comment and send it to the parents, who approve or deny it. An approved chore counts as
done and its amount goes into the kid's wallet; a denied one is as if nothing happened.

## Roles

- Every member is either a **parent** or a **kid**. Today's members are all parents, and parents
  keep everything they can do now (everyone is still an admin among parents).
- A kid's role is set when they join (see [Adding a kid](#adding-a-kid)). Parents can see who is a kid
  on the [household page](households-and-pairing.md).
- A kid can't change their own role, edit chores, see the Shopping tab, or change their wallet.

## Adding a kid

When a parent taps **Add to household**, the invite dialog asks whether the new member is an adult or
a kid. The invite records that choice, and whoever joins with it gets that role. Everything else about
invites (QR code, typed code, 10-minute expiry) stays as it is.

## The kid view

A kid sees one screen instead of the four tabs:

- **To do**: every chore assigned to them that is due today or overdue, as one alphabetical
  checklist. It doesn't say which are overdue or when anything is due. Each row shows the chore's
  name and its amount, such as "Feed the cat  $1.00".
- Tapping a chore's checkbox opens **I did it**: add photos (how many is an open question) and an optional comment, then **Send to my parents**. The chore then shows as **Waiting for a parent**
  until someone reviews it.
- **Wallet**: the current balance, and a list of what changed it (approved chores, and parents'
  adjustments).
- **Reviews**: each approval or denial, with the parent's comment. A denied chore goes back on the
  To do list as it was.

A kid can't backdate, skip, push, or make anything due now, and sees no other household data.

## The parent view

### Assigning chores to a kid

In the [Chore Maker form](chore-maker.md#create-and-edit-form), **Assigned to** lists kids alongside
adults. Choosing a kid shows an **Amount** field (dollars and cents, required, more than zero). The
amount is what each completion pays.

Kid chores appear on parents' [Chores tab](chores.md) like any other chore, labelled with the kid's
name and amount, and parents keep every swipe action on them. A parent checking off or backdating a
kid's chore completes it directly: it doesn't go through review and pays nothing (see the open
questions).

### Reviewing

When a kid sends a chore, a **Reviews** list (reached from a badge on the Chores tab) shows it to
every parent: the chore, the kid, the photos, the comment, and when it was sent.

- **Approve** (with an optional comment): the chore is completed as if done on the day the kid sent
  it, its next due date is worked out as usual, and its amount is added to the kid's wallet. One
  history entry records the completion with the kid as the person who did it.
- **Deny** (with an optional comment): nothing changes. The chore stays due, and the kid sees the
  denial and the comment.

Any one parent's decision settles it. There are no push notifications (see
[ADR 0003](../adr/0003-stay-on-the-free-spark-plan.md)), so parents see waiting reviews when they
open the app, and kids see the outcome the same way.

### Wallets

Each kid's wallet is a balance in dollars and cents. Parents can see every kid's wallet on the
household page and **Set balance** to a new amount, for example to 0 after paying out. Every change
is kept as a wallet entry: what changed it, the amount, who, and when.

## Proposed data

Not part of [data-model.md](../data-model.md) until the design is settled.

- `households/{id}.members.{uid}.role`: `parent` or `kid`. A missing role means parent, so existing
  households need no migration.
- `invites/{code}.role`: the role the joiner gets.
- `chores/{choreId}.rewardCents`: number, set only when `assignedTo` is a kid. Money is stored in whole
  cents to avoid rounding.
- `households/{id}/submissions/{submissionId}`: `choreId`, `kidUid`, `sentAt`, `comment`, the photos
  (see [Photos](#photos)), `status` (`waiting`, `approved`, `denied`), and the reviewer's uid, name,
  comment, and time. Kept for 18 months like chore history.
- `households/{id}/wallets/{kidUid}`: `balanceCents`, with an `entries` subcollection of `{type:
  approved | adjusted, deltaCents, balanceAfterCents, byUid, at, submissionId?}`.

Approving writes the submission, the chore, its history entry, the wallet, and a wallet entry in one
batch, so the money and the completion can't get out of step.

## Security rules

Today every member can read and write everything under a household. Kids mode needs role-aware rules:

- Kids can read the chores assigned to them, their own submissions, wallet, and wallet entries, and
  the household's name. Nothing else, including other kids' wallets.
- Kids can create a submission only for a chore assigned to them, only as `waiting`, and can't edit it
  afterwards.
- Only parents can review submissions, write wallets, set roles, or edit chores.
- A kid can't promote themselves: `role` changes and invites with a role come only from parents.

Every one of these needs an emulator test in `firestore-tests/`, like the existing rules.

## Photos

Cloud Storage for Firebase now requires the Blaze plan, even for the default bucket, so photos can't
be stored there while the project stays on the free Spark plan
([Firebase FAQ](https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024)).
The options:

1. **Store small photos in Firestore.** The app shrinks each photo (for example to 1280 px on the long
   side, JPEG, around 200-300 KB) and saves it as its own document under the submission. A Firestore
   document holds up to 1 MiB. This stays on Spark: the free tier's 1 GiB of storage fits a few
   thousand such photos, and the daily cleanup would delete them with the submission after 18
   months.
2. **Move to Blaze for Cloud Storage.** Full-size photos and a simpler upload, with Storage's no-cost
   usage still applying and a budget alert set. This needs a billing account and a new ADR
   superseding [ADR 0003](../adr/0003-stay-on-the-free-spark-plan.md).
3. **No photos.** A comment only.

The draft recommends option 1.

## Open questions

1. **Photos:** store small photos in Firestore (stays free), move to Blaze for Cloud Storage, or skip
   photos? And how many photos per submission?
2. **How kids sign in:** the app only has Google sign-in. Do your kids have their own Google accounts
   (for under-13s, through Family Link), or should a kid use a parent's phone, with some way to switch
   into the kid's view?
3. **Which chores a kid sees:** only chores assigned to them, or also "Anyone" chores? Can one chore be
   assigned to several kids (say, each pays $1)?
4. **Parents finishing a kid's chore:** if a parent checks off or backdates a kid's chore, should it pay
   the kid, ask, or pay nothing?
5. **While waiting for review:** does the chore stay on the kid's list as "Waiting for a parent", and
   can the kid send it again or take it back? If the chore comes due again before anyone reviews it,
   what happens?
6. **Completion date:** is an approved chore done on the day the kid sent it (the draft) or the day the
   parent approved it?
7. **Wallet:** is "set to a new number" the only adjustment, or do you also want "add" and "subtract"
   (for example, a $5 bonus)? Can a wallet go negative? Is it always US dollars?
8. **Kids in more than one household:** for example two homes. Should a kid have a separate wallet in
   each household, and can they switch between them?
9. **Changing roles:** can a parent turn a kid into an adult later (or the other way), and what happens
   to the wallet?
10. **What kids can do in Settings:** change their name, sign out, leave the household, delete their
    account? Or should only parents remove a kid?
11. **Seeing other kids:** should siblings see each other's chores or wallets (no, in the draft)?
12. **The Clean Sweep and vacations:** should kid chores count in The Clean Sweep, and follow vacation
    rules like any other chore (yes, in the draft)?
13. **Privacy:** the app would store photos taken by kids. Is that okay for your household's use, and
    should photos be visible to every parent, or only to the parent who reviews?
