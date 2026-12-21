# Shopping tab

**Status:** Specified, not yet built. The current `ShoppingScreen` has store groups and an add box,
but checking is always on, checked items never go away, items are unordered, and stores can also be
managed from Settings.

## Overview

The household's shopping lists, one per store. People add items whenever they think of them. When
someone goes shopping, they start a shopping trip, check items off as they go, and finish the trip,
which clears what they bought. Only one person can be on a trip at a time.

## Stores

- Each item belongs to a store, or to **Any store** (for things you can buy anywhere).
- Stores are managed only on this tab: a **New store** button, and **Rename** / **Delete** in each
  store heading's menu. Store names are 1–40 characters.
- Deleting a store (after a confirmation) moves its items to the end of Any store.

## List layout

- Store filter chips at the top, in the same style as the [Chores tab](chores.md#filters) filter
  chips: **All**, then one chip per store in alphabetical order. Default: All.
- **All** shows every store as a collapsible group, alphabetical, with **Any store** last.
- A store chip shows that store's group and the Any store group.
- Within a group, items are in the order the household arranged them (see [Ordering](#ordering)).

## Adding items

- An input box at the top, with a store picker next to it. The picker defaults to the selected store
  chip, or Any store when the chip is All.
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
| Checkboxes | Hidden | Shown; tap to check off | Hidden; checked items show crossed out |
| Add items | Yes | Yes | Yes. Appears live on the shopper's list |
| Edit, delete, reorder, manage stores | Yes | Yes | No |
| Main button | **Start shopping** | **Finish shopping trip (N checked)** | Banner: "Sarah is shopping", with **Take over** |

- **Start shopping** covers the whole list. The store chips keep working during a trip.
- Checked items stay in place, crossed out, so the order doesn't jump around. Tapping again unchecks.
- **Finish shopping trip** asks "Remove N checked items?" then deletes every checked item and ends
  the trip.
- **Take over** is for a trip someone forgot to finish, or one whose phone died. After a confirmation
  ("Sarah is shopping. Take over Sarah's trip?"), you become the shopper and the checked items stay
  checked.
- The trip is stored in Firestore, so closing or restarting the app mid-trip comes back to the same
  trip with the same checks.

## Online-only behavior

Offline, every control on this tab is disabled, including checkboxes during a trip, and the app-wide
"can't connect" state shows (see [ADR 0001](../adr/0001-online-only-no-local-data.md)).

## Data

Stores, items, and the active trip are defined in [data-model.md](../data-model.md).
