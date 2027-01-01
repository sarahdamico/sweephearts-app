# Shopping tab

**Status:** Built.

## Overview

The household's shopping lists, one per store. People add items whenever they think of them. When
someone goes shopping, they start a shopping trip, check items off as they go, and finish the trip,
which clears what they bought and records what it cost. Only one person can be on a trip at a time.

## Stores

- Each item belongs to a store, or to **Any store** (for things you can buy anywhere).
- Stores are managed only on this tab: **Add store** at the bottom of the store dropdown, and
  **Rename** / **Delete** in each store heading's menu. Store names are 1–40 characters.
- Deleting a store (after a confirmation) moves its items to the end of Any store.

## List layout

- A store dropdown at the top, in the same pill style as the [Chores tab](chores.md#filters)
  dropdowns: **All stores**, then each store in alphabetical order, then **Add store**. Default: All
  stores.
- **All stores** shows every store as a group, alphabetical, with **Any store** last.
- Choosing a store shows that store's group and the Any store group.
- Items are cards. Within a group, they're in the order the household arranged them (see
  [Ordering](#ordering)).

## Adding items

- **Add item** at the top opens a dialog with the item's name and a store dropdown. The store starts
  as the one the list is filtered to, or Any store for All stores.
- New items go to the bottom of their store's group.
- **Duplicates:** if the same name (ignoring case and surrounding spaces) is already on that store's
  list and not checked off, don't add it; scroll to and briefly highlight the existing item instead.

## Ordering

Items are ordered by hand. Each item has a drag handle; dragging reorders it within its store's
group. Moving an item to a different store (via Edit) puts it at the bottom of that store.

## Editing and deleting

Each item can be renamed, moved to another store, or deleted. Deleting a single item doesn't need a
confirmation.

## Shopping trips

| | Not shopping | Shopping (you) | Someone else is shopping |
|---|---|---|---|
| Screen | The list | Shopping mode, full screen | The list |
| Checking off | No | Tap an item's card | No |
| Add items | Yes | Yes, from the **+** at the top | Yes. Appears live on the shopper's list |
| Edit, delete, reorder, manage stores | Yes | No | No |
| Main button | **Start shopping** | **Finish shopping trip** | Banner: "Sarah is shopping", with **Take over** |

- **Start shopping** covers the whole list and switches to **shopping mode**, which takes the whole
  screen with no tabs: "Happy shopping!" with progress like "5 of 12 in the cart" and a bar, every
  item by store as a big card to tap into the cart, and **Finish shopping trip** at the bottom.
  When everything is in, it says "Everything's in the cart!"
- Checked items stay in place, crossed out, so the order doesn't jump around. Tapping again unchecks.
- **Finish shopping trip**, or Back, says how many checked items come off the list and asks for the
  trip's **Total cost**, up to $10,000.00. It can be left blank when nobody knows it. **Finish**
  deletes every checked item, ends the trip, records it (see [Finished trips](#finished-trips)), and
  returns to the tabs as they were; **Keep shopping** stays in shopping mode. The dialog stays open,
  with the amount kept, until the trip is saved.
- With nothing checked, **Finish shopping trip** and Back cancel the trip instead: it ends right away,
  without asking anything, and isn't recorded.
- **Take over** is for a trip someone forgot to finish, or one whose phone died. After a confirmation
  ("Sarah is shopping. Take over Sarah's trip?"), you become the shopper and the checked items stay
  checked.
- The trip is stored in Firestore, so closing or restarting the app mid-trip opens straight into
  shopping mode with the same checks.

## Finished trips

Each finished trip is kept for 18 months: what was bought and for which store, the total cost, the
day, who shopped, and when the trip started and finished. They feed the **Groceries** section of
[The Clean Sweep](clean-sweep.md#groceries), and aren't listed or editable anywhere in the app.

- A trip with nothing checked isn't a shopping trip, so nothing is kept.
- After a **Take over**, the trip is recorded as the new shopper's and timed from the take-over.

## Online-only behavior

Offline, every control on this tab is disabled, including checking off in shopping mode, and the app-wide
"can't connect" state shows (see [ADR 0001](../adr/0001-online-only-no-local-data.md)).

## Data

Stores, items, the active trip, and finished trips are defined in [data-model.md](../data-model.md).
