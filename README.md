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
7. TTL policies (automatic deletion of expired invites, old history, and deleted chores) are declared in
   `firestore.indexes.json` and deployed with the rules in step 8.
8. Deploy the security rules and TTL policies (see [Deploying Firestore rules](#deploying-firestore-rules)).

## Build and run

```sh
./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # unit tests
./gradlew installDebug         # install on a connected phone or running emulator
```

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

## Deploying Firestore rules

With the Firebase CLI logged in (`npx firebase login`):

```sh
npm run deploy:firestore
```

This deploys `firestore.rules` and the TTL policies in `firestore.indexes.json` to the project in
`.firebaserc`.

If `firebase login` is blocked on your network, deploy by hand instead:

1. **Rules:** Firebase console -> Firestore Database -> **Rules** tab. Replace the contents with
   `firestore.rules` and click **Publish**.
2. **TTL policies:** Google Cloud console (console.cloud.google.com, same project) -> Firestore ->
   **Time-to-live**. Create a policy for each of the collection groups `invites`, `history`, and
   `chores`, with timestamp field `expiresAt`.

