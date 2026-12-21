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
2. **Add an Android app** with package name `com.thelaststudioonearth.sweephearts`. (Until the
   package rename lands, the code still builds as `com.thelaststudioonearth.sweetheartz`.)
3. Add your debug key's SHA-1 fingerprint to that app (required for Google sign-in). Get it with
   `./gradlew signingReport` (look for the `debug` variant). Every developer and signing key needs
   its own entry.
4. Download `google-services.json` into `app/`. It is gitignored; never commit it.
5. **Authentication → Sign-in method:** enable **Google**.
6. **Firestore Database:** create the database in production mode, in a region near your users.
7. **Firestore → TTL policies:** add two policies on field `expiresAt`, one for collection group
   `invites` and one for collection group `history`.
8. Deploy the security rules once `firestore.rules` exists (instructions will be added with it).

## Build and run

```sh
./gradlew assembleDebug        # build
./gradlew testDebugUnitTest    # unit tests
./gradlew installDebug         # install on a connected phone or running emulator
```

On Windows, use `gradlew.bat`.
