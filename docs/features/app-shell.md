# App shell: navigation and connection state

**Status:** Built.

## Overview

What surrounds every screen once you're signed in and in a household: the tabs, the top bar, and how
the app behaves when it can't reach Firebase.

## Navigation

- Bottom navigation, in order: **Chores** (opens by default), **Kids** (only when the household has
  kids; see [kids-mode.md](kids-mode.md)), **[History](history.md)**, **Shopping**, **Settings**. Tab pages have no titles,
  because the selected tab shows where you are.
- The [Chore Maker](chore-maker.md) opens from Settings.
- Each tab remembers the page you were on. Tapping the tab that's already showing goes back to its
  first page.
- A bar above the screens shows the current household's name. When you belong to more than one,
  tapping it opens a menu of the others; picking one makes it current (same as switching from the
  household page).

## Connection state

The app has no offline mode ([ADR 0001](../adr/0001-online-only-no-local-data.md)), so it must always
make clear whether what you see is live.

| Situation | What the user sees |
|---|---|
| Launching | The app icon, breathing gently, over "Getting your home ready..." while the first attempt to reach Firebase runs. |
| Launch with no connection | When there is no network, or the first attempt fails: full screen "Can't connect to SweepHearts", a short hint to check Wi-Fi or data, and **Retry**. Nothing else loads. |
| Connection drops while using the app | A red banner at the top: "Not connected. Changes are paused." Every control that changes data is disabled. What's on screen stays visible, marked by the banner as possibly out of date. |
| Connection returns | The banner disappears and controls re-enable on their own; no restart needed. |
| A single write fails | An error message saying the change wasn't saved: inline on the screen that made the change, or the dismissible error banner at the top. The screen shows the data as it actually is. |

Treat the app as disconnected when Android reports no network, or when Firestore snapshots are being
served from cache after the server has answered once. Firestore answers from the phone's cache
before the server replies, so until the server first answers, the app keeps loading for up to 10
seconds before calling itself offline.

Screens disable their write controls with `LocalCanWrite`.

## Pull to refresh

Pulling down on the Chores and Shopping tabs, the parent's Kids pages (Messages, Wallets), and a
kid's To do, Messages, and Wallet refreshes them. Their data already updates live, so a refresh
restarts the page's listeners, which read everything again from the server, and retries the
connection, which brings things back after a dropped one. The spinner stops when fresh data
arrives, or after 10 seconds. Offline the spinner doesn't start, and the "Not connected" banner
stays. The [History tab](history.md#loading) reloads its week the same way.
