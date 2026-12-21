# Testing

**Status:** The harness is in `app/src/androidTest/.../harness/`; start a UI test from
`SweepHeartsTestRule`, whose doc comment shows the pattern.

## Overview

The scheduling, vacation, history, and year-review logic is intricate, and every screen depends on
shared, live data. Each behavior is pinned down by automated tests at the lowest layer that can prove
it, plus end-to-end UI tests that drive the real app the way a person would.

## Layers

| Layer | What it proves | Tooling | Location |
|---|---|---|---|
| **Unit** | Pure logic: next-due dates, vacation collapsing, history restore, Clean Sweep rules, invite codes, validation, ViewModel state given fake repositories. | JUnit on the JVM | `app/src/test/` |
| **Security rules** | Who may read and write what in Firestore. | `@firebase/rules-unit-testing` against the Firestore emulator | `firestore-tests/` (or as set up by the rules issue) |
| **End-to-end UI** | Whole user flows in the real app: tapping, swiping, typing, what appears on screen, and what lands in Firestore. | Compose UI testing (`androidx.compose.ui.test`) on an Android emulator, with the app pointed at the Firebase Auth and Firestore emulators | `app/src/androidTest/`, one folder per feature (`onboarding/`, `households/`, `chores/`, `choremaker/`, `shopping/`, `vacations/`, `cleansweep/`, `shell/`) |

## End-to-end harness rules

- **Real app, fake backend.** Tests launch `MainActivity` and use the app's real repositories, pointed
  at the Firebase emulators. Nothing in the app's code is mocked in these tests.
- **Demo project only.** Tests use the Firebase project ID `demo-sweephearts`. The emulators accept
  `demo-` projects without credentials, and such a project can't reach real Firebase services, so a
  misconfigured test can't touch real data.
- **Every test starts clean.** The Firestore and Auth emulators are cleared before each test, and the
  test seeds exactly the data it needs through a shared seeding helper.
- **Controlled clock.** The app reads "today" and "now" from an injected clock. Tests set it, so date
  rules (overdue, week cycles, vacations, Dec 24) are tested deterministically.
- **Test sign-in.** Tests sign in as named fake Google users through the Auth emulator, which accepts
  unsigned Google ID tokens. Credential Manager's UI is bypassed by a sign-in provider swapped in for
  tests only; release builds contain no test sign-in path.
- **Other household members** are simulated by writing to the emulator as that user, so multi-person
  flows (joining, the shopping lock, assignment labels) are tested on one device.
- **Assert both screen and data.** A flow test checks what the user sees and, where it matters, the
  resulting Firestore documents (e.g. the history entry a swipe action wrote).
- **Stable selectors.** UI tests find elements by test tags or visible text from the spec, never by
  position. Bottom tabs are found with `onTab(label)`: a tab's icon description is folded into the
  tab, so matching on content description finds nothing.
- **Offline is tested** by cutting the app's connection to the emulator, and checking the
  "can't connect" states and disabled controls.
- **CI's emulator has a small screen** (the default device), while a local Pixel 7 emulator has a
  large one. Code that passes locally can still hide a button below the fold on CI.
- **Tap buttons the way a person can see them.** After typing, the keyboard stays open and can cover
  a button, so a plain `performClick()` lands on the keyboard. Use `performScrollTo().performClick()`
  for buttons below a text field, and keep screens with text fields scrollable. Right after typing in
  a form that makes room for the keyboard, use `press()` instead of `performClick()`: the form moves
  while the keyboard slides in, and a touch during the move can miss.
- **Scroll lists to their rows.** A lazy list only creates the rows on screen, so on CI's small
  screen a row further down doesn't exist yet. Find list rows with `waitForInList(matcher)`, and
  check their order with `assertInListOrder(...)` rather than comparing positions on screen.
- **Wait for data, don't sleep.** Compose treats the app as idle while Firestore is on the network,
  so before checking anything that appears after a server answer, call `waitFor(matcher)`. Never use
  `Thread.sleep` to wait for the UI.
- **Diagnose failures from artifacts.** Add `FailureDiagnostics(compose)` as the innermost rule
  (`@get:Rule(order = 2)`): on failure it logs the semantics tree and saves a screenshot.

## Expectations per change

- Logic changes come with unit tests that cover the spec's examples and edge cases.
- A feature issue isn't done until the UI tests listed in its **Tests** section pass.
- A bug fix starts with a failing test that reproduces it.
