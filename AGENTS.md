# SweepHearts

Android app (Kotlin, Jetpack Compose) where a household shares chores and a shopping list, backed by
Firebase Auth and Cloud Firestore. How the app should behave is specified in [docs/](docs/README.md);
read the relevant feature page before changing behavior.

## Hard rules

- **Disable writes offline.** Every control that changes data sets `enabled` from `LocalCanWrite`.
- **Online-only.** No local copy of app data: no Firestore disk persistence, Room, DataStore, or
  SharedPreferences for app data. The sign-in session is the only state kept on the phone. When
  offline, show it and block writes. See [ADR 0001](docs/adr/0001-online-only-no-local-data.md).
- **Household data lives under `households/{householdId}`.** Never add a top-level collection for
  household data. Any change to a collection or field updates [docs/data-model.md](docs/data-model.md)
  and `firestore.rules` in the same change.
- **No roles.** Every household member can do everything. Don't add owner or admin checks.
- **No migrations or backwards compatibility.** The app has no users yet. Delete old code and
  collections instead of shimming them.
- **No billing-only Firebase features.** The project is on the free Spark plan: no TTL policies,
  Cloud Functions, or anything else that needs billing. See
  [ADR 0003](docs/adr/0003-stay-on-the-free-spark-plan.md).
- **Never commit `app/google-services.json`** (gitignored). Each developer downloads their own; see
  [README.md](README.md).
- **Treat this repo as public.** Code, commits, issues, and PRs hold no secrets and no personal or work
  email addresses. Commit with your GitHub no-reply address.
- **Never publish a build in this repo.** APKs are linked to the live Firebase project. Releases go
  only to the private `sarahdamico/sweephearts-builds` repo, after the change is merged to `main`.
  Follow [Releasing a build](README.md#releasing-a-build).

## Testing

Test strategy and harness rules: [docs/testing.md](docs/testing.md).

- Every behavior change ships with tests: unit tests for logic, and end-to-end UI tests
  (`app/src/androidTest/<feature>/`) for user flows. An issue's **Tests** section lists the required
  scenarios; it isn't done until they pass.
- UI tests run the real app against the Firebase emulators. Never point a test at a real Firebase
  project, and never mock the app's own repositories in a UI test.
- Code reads dates and times only from the injected clock, never `LocalDate.now()` or
  `System.currentTimeMillis()` directly, so tests can control "today".
- A bug fix starts with a failing test that reproduces it.

## Build and test

Run from the repo root (`gradlew.bat` on Windows):

- `./gradlew assembleDebug`: build the debug APK.
- `./gradlew testDebugUnitTest`: JVM unit tests.
- `./gradlew installDebug`: install on the connected device or running emulator.
- `./gradlew assembleBeta`: the release build signed with the debug key, for phone testing.
  `BuildConfig.DEBUG` is false in it, so debug-only UI is hidden.
- `npm run test:rules`: Firestore security rules tests on the emulator. Needs `npm install` once,
  and Java 25 as `JAVA_HOME`. Any change to `firestore.rules` needs an allowed and a denied case here.
- `npm run test:ui`: end-to-end UI tests on a running Android emulator, against the Firebase
  emulators. Same prerequisites; set `ANDROID_SERIAL` when more than one device is connected.
- CI (`.github/workflows/ci.yml`) runs all of the above on every PR. It copies the demo
  `.github/ci/google-services.json` into `app/`; code that reads a new value from that file needs
  it added there too.

## Workflow

- The code and its GitHub issues live in `sarahdamico/sweephearts-app`. It was moved from
  `thelastmikeonearth/SweepHearts`, now a private archive: never push there, and never push a branch
  from before the move here. Issue and PR numbers in commits from before the move refer to the archive.
  One issue per branch, named `issue-<number>-<short-slug>`; the PR body says `Closes #<number>`.
- A feature's behavior is written into `docs/features/<feature>.md` before its tickets are cut. A PR
  that changes behavior updates that page in the same PR.
