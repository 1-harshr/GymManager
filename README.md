<p align="center">
  <img src="docs/icon.png" width="96" alt="My Gym app icon: a white dumbbell on clay">
</p>

<h1 align="center">My Gym</h1>

**My Gym runs a gym's front desk from a phone.** Owners and their staff keep members, plans and payments in one
place, see at a glance who has expired or still owes money, check members in as they arrive, and send WhatsApp
reminders and receipts without retyping anything. It runs on Android, iOS and the web, all working from the same
gym online.

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.harsh.gymmanager">
    <img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" height="80" alt="Get it on Google Play">
  </a>
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="200" alt="Home: this month's collections, members by status, who's here today and recent payments">
  <img src="docs/screenshots/members.png" width="200" alt="Members: search and filter by status, with what each member owes">
  <img src="docs/screenshots/member.png" width="200" alt="A member's page: their membership, dues, check-in and history">
  <img src="docs/screenshots/plans.png" width="200" alt="Plans: what the gym sells and for how much">
</p>

## What it does

### See what needs attention
Home opens on this month's collections and how they compare with last month by the same date. Below that are
counts of active, expiring and expired members, the total still owed, who's in today and the latest payments.

### Members
Each member has a profile with a photo, contact details, notes and their full history of memberships and
payments. You can search by name or phone, filter by status (active, expiring, expired, owing, no plan) and
switch between a list and a grid. A whole member list can be brought in from a CSV file, each member with
their current plan, end date and what they still owe, so they come in already active, expiring, expired or owing.

A new gym's owner is walked through this before Home first opens: tick and price the usual plans, then import
members or start without them. Both steps can be skipped.

### Plans, memberships and payments
Set up what the gym sells (a monthly plan, three months, a one-day trial) and sell or renew a membership in a few
taps. Payments can be recorded in part, so you always know what's still due. Long-press members to renew,
archive or delete several at once.

### Attendance
Staff check members in from the "Here today" screen or from a member's page, once per member a day. Each member's
page shows a 12-week heatmap of the days they came. Members with a running plan who haven't come in for two weeks
appear under **Gone quiet**, with a "we miss you" message ready to send.

### WhatsApp
Welcome messages, payment receipts, renewal reminders and "we miss you" messages are written for you, in English
or Hindi. You can send them yourself through WhatsApp, or connect the gym's WhatsApp Business number (through
WhatsApp's Cloud API or a Make.com scenario) so they go out automatically. The app lists the message templates
WhatsApp needs to approve. See [docs/whatsapp-make-setup.md](docs/whatsapp-make-setup.md).

### A team, not just an owner
The owner invites staff with a code shared over WhatsApp. Staff do the daily work: members, renewals, payments
and check-ins. What the gym takes in, the forecast and deleting records stay with the owner.

### And also
- **A morning update:** whose membership ends today, dues, and this month's collection
- **An alerts inbox** for expiries, payments and other things worth knowing
- **Insights:** a short brief on how the month is going, a forecast, and who to chase first
- **Siri and Android App Functions:** ask for the gym's summary, check a member, list who's expiring or owing,
  or record a payment
- **Hindi and English**, with light and dark themes
- **Demo mode** with a sample gym, for trying the app or showing it to someone

### On the web
The same gym in a browser, laid out for a desk screen with a sidebar and tables, and still usable on a phone.
See [web/README.md](web/README.md) for what the web doesn't do and how to run it.

<p align="center">
  <img src="docs/screenshots/web-home.png" width="820" alt="The web dashboard: collections against last month, members by status, today's brief and what the month is on track for">
</p>
<p align="center">
  <img src="docs/screenshots/web-members.png" width="405" alt="Members on the web: a sortable table with status, end date and dues, filtered by status">
  <img src="docs/screenshots/web-member.png" width="405" alt="A member's page on the web: dues, details and actions beside their membership history">
</p>

## Try a test build (Android)

Test builds of the Android app go out through Firebase App Distribution before they reach Play.
[Join the testers](https://appdistribution.firebase.dev/i/a6da8cd979ce4c0a) with your email, accept the invitation
that arrives, and install from the Firebase App Tester app it points you to. New builds then show up there, with
a note on what changed. Test builds use the staging backend, so treat what you enter as test data.

## How it's built

- **Kotlin Multiplatform** shares the business rules across Android and iOS, and **Compose Multiplatform** shares
  the UI. On iOS 26 the tab bar and floating buttons are native Liquid Glass.
- **Supabase** is the backend: Postgres with row-level security keeping each gym's data to itself, Auth (phone
  code and Google), Realtime so every device sees changes as they happen, and Storage for photos and logos.
- **Room** holds demo mode's sample gym on the device.
- **React, Vite and Tailwind** for the web client, against the same Supabase project.

## Developer guide

### Repository layout

| Folder | What's in it |
| --- | --- |
| `androidApp/` | Android entry point, App Functions and platform setup |
| `iosApp/` | Xcode project, Siri intents, Sign in with Apple and the on-device model |
| `sharedLogic/` | Domain models and rules, use cases, view models, and the Supabase and Room data layers |
| `sharedUI/` | Compose screens, components, navigation, theme and strings (English and Hindi) |
| `gym-templates/` | The gym's WhatsApp message templates: names, wording and variables |
| `whatsapp-cloud/` | A standalone client for the WhatsApp Business Cloud API |
| `supabase/` | Database migrations, row-level security, seed data and SQL tests |
| `web/` | The web client |
| `docs/` | Setup guides and screenshots |

### Prerequisites

- Android Studio with Kotlin Multiplatform support, and Xcode on macOS for iOS
- A JDK matching the Gradle setup (the Gradle wrapper is included, so use `./gradlew`)
- The [Supabase CLI](https://supabase.com/docs/guides/cli) and Docker, to run the backend locally
- Node.js, for the web client

### Choose a backend

The Android app has two backends, picked by build variant: `local` talks to Supabase on your Mac, and
`remote` talks to the hosted project. Each comes in debug and release, so the variants are `localDebug`,
`remoteDebug`, `localRelease` and `remoteRelease`; pick one in Android Studio's Build Variants panel. iOS uses
the hosted project when one is configured, and local Supabase otherwise.

To use local Supabase, start it, and apply the migrations and seed data, with:

```bash
supabase start
supabase db reset
```

The hosted project, for the `remote` variants, goes in `local.properties`:

```properties
supabase.url=https://<project-ref>.supabase.co
supabase.publishableKey=<publishable key>
```

Google sign-in appears once `google.webClientId` and `google.iosClientId` are set there too.

To apply new migrations to the linked hosted project, run `supabase db push --remote`. Without `--remote`, the
CLI pushes to local.

The hosted database is backed up every night by a GitHub Actions workflow, encrypted, and kept for 30 days;
see [docs/backups.md](docs/backups.md) for setting it up and restoring.

### Build and run

```bash
./gradlew :androidApp:installRemoteDebug   # build and install on a device or emulator, against the hosted project
./gradlew :androidApp:installLocalDebug    # the same, against local Supabase
```

For iOS, open `iosApp` in Xcode, pick a simulator or device, and run. For the web, see
[web/README.md](web/README.md).

### Release builds (Android)

The version lives in `androidApp/build.gradle.kts` as `appVersion` (major.minor.patch); Play's versionCode is
worked out from it (0.1.0 → 100100, 1.2.3 → 110203; the offset keeps codes above a 1.0.1 uploaded by mistake), so bump `appVersion` before each upload. Release builds are shrunk with R8,
so try one on a device before uploading.

To sign, point `local.properties` at the upload key (keystore files are gitignored; keep a backup elsewhere):

```properties
release.storeFile=keys/upload.jks
release.storePassword=…
release.keyAlias=upload
release.keyPassword=…
```

```bash
./gradlew :androidApp:bundleRemoteRelease   # androidApp/build/outputs/bundle/remoteRelease/androidApp-remote-release.aab
```

### Test builds (Android)

To send a build to testers, run **Android to testers** from the Actions tab
([`.github/workflows/android-app-distribution.yml`](.github/workflows/android-app-distribution.yml)). It builds
the signed `remoteRelease` APK and uploads it to Firebase App Distribution (project `gymmanager-513918`) for the
`testers` group and any emails you add. Its release notes list the commit subjects since the last tester build,
after an optional intro you type when starting it. It runs only when started by hand; the secrets and variables it needs are
listed at the top of the file. Testers join through the invite link above.

The privacy policy and terms are `web/public/privacy.html`, published with the web app at
https://1-harshr.github.io/GymManager/privacy.html.

### Tests

```bash
./gradlew :sharedUI:testAndroidHostTest :sharedLogic:testAndroidHostTest   # shared logic and UI, on the JVM
./gradlew :sharedLogic:iosSimulatorArm64Test                               # the same on the iOS simulator
supabase test db                                                           # database rules and security
cd web && npm test                                                         # the web's rules
```

## Status

My Gym is in active development against a staging backend. Production waits for launch.
