# App shell: navigation and connection state

**Status:** Built. Until the older screens are rewritten, a stopgap layer blocks touches on the
content area while offline (see [Connection state](#connection-state)).

## Overview

What surrounds every screen once you're signed in and in a household: the tabs, the top bar, and how
the app behaves when it can't reach Firebase.

## Navigation

- Bottom navigation with four tabs, in order: **Chores** (opens by default), **Chore Maker**,
  **Shopping**, **Settings**.
- A bar above the screens shows the current household's name. When you belong to more than one,
  tapping it opens a menu of the others; picking one makes it current (same as switching from the
  household page).

## Connection state

The app has no offline mode ([ADR 0001](../adr/0001-online-only-no-local-data.md)), so it must always
make clear whether what you see is live.

| Situation | What the user sees |
|---|---|
| Launch with no connection | Full screen: "Can't connect to SweepHearts", a short hint to check Wi-Fi or data, and **Retry**. Nothing else loads. |
| Connection drops while using the app | A red banner at the top: "Not connected. Changes are paused." Every control that changes data is disabled. What's on screen stays visible, marked by the banner as possibly out of date. |
| Connection returns | The banner disappears and controls re-enable on their own; no restart needed. |
| A single write fails | An error message saying the change wasn't saved: inline on the screen that made the change, or the dismissible error banner at the top. The screen shows the data as it actually is. |

Treat the app as disconnected when Android reports no network, or when Firestore snapshots are being
served from cache instead of the server. While signed in but not yet confirmed by the server, wait up
to 10 seconds before calling the app offline.

Screens disable their write controls with `LocalCanWrite`. Screens that don't yet do that are covered
by a layer that swallows touches while offline; it goes once every screen uses `LocalCanWrite`.
