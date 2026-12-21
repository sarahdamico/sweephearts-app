# App shell: navigation and connection state

**Status:** Specified, not yet built. The current `MainActivity` has the four bottom tabs but no top
bar and no connection handling.

## Overview

What surrounds every screen once you're signed in and in a household: the tabs, the top bar, and how
the app behaves when it can't reach Firebase.

## Navigation

- Bottom navigation with four tabs, in order: **Chores** (opens by default), **Chore Maker**,
  **Shopping**, **Settings**.
- A top bar shows the current household's name. Tapping it opens a quick switcher listing your
  households; picking one makes it current (same as switching from the household page).

## Connection state

The app has no offline mode ([ADR 0001](../adr/0001-online-only-no-local-data.md)), so it must always
make clear whether what you see is live.

| Situation | What the user sees |
|---|---|
| Launch with no connection | Full screen: "Can't connect to SweepHearts", a short hint to check Wi-Fi or data, and **Retry**. Nothing else loads. |
| Connection drops while using the app | A red banner under the top bar: "Not connected — changes are paused". Every control that changes data is disabled. What's on screen stays visible, marked by the banner as possibly out of date. |
| Connection returns | The banner disappears and controls re-enable on their own; no restart needed. |
| A single write fails | An error message (snackbar) saying the change wasn't saved. The screen shows the data as it actually is. |

Treat the app as disconnected when Android reports no network, or when Firestore snapshots are being
served from cache instead of the server.
