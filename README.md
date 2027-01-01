# SweepHearts

A shared chore schedule and shopping list for a household. Everyone in the household sees the same
lists, live, on their own Android phone.

How the app works is described in [docs/](docs/README.md).

## Prerequisites

- Android Studio (or the Android SDK command-line tools) with SDK platform 37 installed.
- JDK 25 installed locally (e.g. `winget install EclipseAdoptium.Temurin.25.JDK`).
  `gradle/gradle-daemon-jvm.properties` requires Java 25 for the Gradle daemon; Gradle can download
  it, but that fails behind networks that inspect TLS traffic.
- A Firebase project you can configure (see below).
- An Android phone with USB debugging, or an emulator with Google Play services (needed for Google
  sign-in).

## Firebase setup

One-time, in the [Firebase console](https://console.firebase.google.com/):

1. Create a project, or open an existing one.
2. **Add an Android app** with package name `com.thelaststudioonearth.sweephearts`.
3. Add your debug key's SHA-1 fingerprint to that app (required for Google sign-in). Get it with
   `./gradlew signingReport` (look for the `debug` variant). Every developer and signing key needs
   its own entry.
4. Download `google-services.json` into `app/`. It is gitignored; never commit it.
5. **Authentication -> Sign-in method:** enable **Google**.
6. **Firestore Database:** create the database in production mode, in a region near your users.
7. Deploy the security rules (see [Deploying Firestore rules](#deploying-firestore-rules)).

The project stays on the free Spark plan; nothing in setup needs billing
([ADR 0003](docs/adr/0003-stay-on-the-free-spark-plan.md)).

## Build and run

```sh
./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # unit tests
./gradlew installDebug         # install on a connected phone or running emulator
./gradlew assembleBeta         # optimized APK for trying on a phone (debug-signed)
```

The debug build is noticeably slower on a phone, because nothing in it is optimized. Use the beta
build to judge how the app feels.

On Windows, use `gradlew.bat`.

## Firestore security rules

The rules are in `firestore.rules`, and their tests in `firestore-tests/` run against the Firestore
emulator using the demo project `demo-sweephearts`, so they never touch real data.

```sh
npm install          # once
npm run test:rules   # starts the emulator, runs the tests, stops it
```

- The Firebase emulators need Java 25 as `JAVA_HOME` (or first on `PATH`).
- The Firestore emulator listens on port 8180, not Firebase's default 8080, because Windows' own
  HTTP service often holds 8080. Ports are set in `firebase.json`.
- `.npmrc` makes Node trust the operating system's certificates, so the emulator download works on
  networks that inspect TLS traffic.

## UI tests

End-to-end tests drive the real app on an Android emulator, against the Firebase Auth and Firestore
emulators for the demo project, so they never touch real data.

```sh
npm run test:ui   # starts the Firebase emulators, runs connectedDebugAndroidTest, stops them
```

- Start an Android emulator first (any recent image with Google APIs). If more than one device is
  connected, set `ANDROID_SERIAL` to the one to use, or the tests run on all of them.
- Same prerequisites as the rules tests: `npm install` once, and Java 25 as `JAVA_HOME`.
- The app reaches the emulators at `10.0.2.2` (the host machine, as seen from the Android emulator).
  Only debug builds allow that plain-HTTP connection; see `app/src/debug/`.
- Results: `app/build/reports/androidTests/connected/debug/index.html`.

## CI

GitHub Actions (`.github/workflows/ci.yml`) runs on every pull request and every push to `main`,
in three parallel jobs: the debug build and unit tests, the Firestore rules tests, and the UI tests
on an Android emulator (API 35) against the Firebase emulators. It builds with
`.github/ci/google-services.json`, a config for the demo project, so it needs no secrets.

When a job fails, its test reports and emulator logs are attached to the run as artifacts (the
run's **Summary** page in the Actions tab).

## Releasing a build

Builds are published only as releases in the private
[sweephearts-builds](https://github.com/sarahdamico/sweephearts-builds) repo, never in this one: an
APK is linked to the live Firebase project.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` in the pull request being released.
2. Merge to `main`, and wait for CI to pass.
3. On an up-to-date `main`, run `./gradlew assembleBeta`. Build on a computer whose debug key is
   registered in Firebase; another key breaks Google sign-in and won't install over the last build.
4. Check that the builds repo is still private:
   `gh repo view sarahdamico/sweephearts-builds --json visibility`.
5. Create the release there with `gh release create --repo sarahdamico/sweephearts-builds`, matching
   the latest one:
   - Tag: `build-YYYY-MM-DD-beta-N`, where N goes up by one each time.
   - File: `app/build/outputs/apk/beta/app-beta.apk`, renamed to `SweepHearts.apk`.
   - Notes: the version and `main` commit, what's new, and whether the Firestore rules or
     `google-services.json` changed since the last build. If the rules changed,
     [deploy them](#deploying-firestore-rules) before anyone installs it.

## Deploying Firestore rules

With the Firebase CLI logged in (`npx firebase login`):

```sh
npm run deploy:firestore
```

This deploys `firestore.rules` and `firestore.indexes.json` to the project in `.firebaserc`.

If `firebase login` is blocked on your network, deploy by hand instead: Firebase console ->
Firestore Database -> **Rules** tab, replace the contents with `firestore.rules`, and click
**Publish**.

