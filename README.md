# TrailLog

A small offline-first Android app for reporting trail conditions: fallen trees, loose handrails, slippery boardwalks. Rangers often have no signal, so every action works offline and syncs later.

It is a deliberately small, AI-assisted engineering sample. The interesting part is what happens when two people edit the same report, or when the connection drops halfway through an upload. All data is synthetic, and there is no server or API key to set up.

**Stack:** Kotlin, Jetpack Compose (Material 3), MVVM, Hilt, Room, Coroutines and Flow, WorkManager, JUnit, Robolectric

## Architecture

```mermaid
flowchart TB
    subgraph app[":app (Android)"]
        UI["ReportsScreen<br/>Compose, stateless"]
        VM["ReportsViewModel<br/>StateFlow of UI state"]
        ROOM[("Room")]
        WM["SyncWorker<br/>WorkManager"]
    end
    subgraph core[":core (plain Kotlin)"]
        REPO["ReportRepository"]
        ENGINE["SyncEngine<br/>push, resolve conflicts, pull"]
        API["TrailApi<br/>in-memory fake server"]
    end
    UI -- "actions" --> VM
    VM -- "state" --> UI
    VM --> REPO
    REPO -- "read and write" --> ROOM
    REPO -- "request sync" --> WM
    WM --> REPO
    REPO --> ENGINE
    ENGINE <--> ROOM
    ENGINE <--> API
```

- **The UI reads only from Room.** Network responses go into the database, and the screen updates because it observes the database.
- **`:core` has no Android dependency.** The compiler enforces that, and its tests run on a plain JVM without an emulator.
- **`TrailApi` is the seam for a real backend.** Swap one Hilt binding in `AppModule` for a Retrofit implementation.

## Offline behaviour

| Situation | What happens |
| --- | --- |
| Add or resolve a report with no signal | It is saved to Room at once and marked "Waiting" |
| Connection returns | WorkManager uploads waiting rows, then downloads the server's state |
| You edit a row while it is uploading | The upload is acknowledged, but the row stays "Waiting" because its revision has moved on |
| The server saves an upload but the reply is lost | The retry finds its own edit already there and accepts it. No duplicate, because ids are created on the device |
| Two people edit the same report | The server rejects the stale version. The latest edit wins, and a tie goes to the server |
| The app is closed before syncing | Waiting rows are in Room, and WorkManager runs the job later |

### Try it

1. Open the menu (top right) and choose **Go offline**.
2. Add a report. It appears immediately as "Waiting".
3. Choose **Go online**. The report changes to "Synced".

To see a conflict, go offline, choose **Simulate a teammate's edit**, tick the top report, then go online.

"Go offline" switches off the fake server, not your phone's network. The fake server keeps its data in memory, so it resets when the app process ends.

## Run it

You need Android Studio Ladybug (2024.2) or newer, or JDK 17+ with Android SDK 35.

```bash
./gradlew :app:installDebug
```

## Tests

```bash
./gradlew :core:test                 # sync rules and repository, plain JVM
./gradlew :app:testDebugUnitTest     # ViewModel, and Room queries through Robolectric
./gradlew :app:lintDebug
```

| Suite | Covers |
| --- | --- |
| `SyncEngineTest` | First download, offline create, conflicts in both directions, edit during upload, lost response |
| `ReportRepositoryTest` | Local-first writes, validation, sync requests |
| `ReportDaoTest` | The SQL that prevents lost edits |
| `ReportsViewModelTest` | Loading, pending count, one-time messages |

[GitHub Actions](.github/workflows/ci.yml) runs all of these plus lint and a debug build on every push to `main` and every pull request.

## Decisions and trade-offs

| Decision | Why | Cost |
| --- | --- | --- |
| A `pending` flag on the row instead of a separate outbox table | One table and simple queries. Only the final state matters here | No record of each individual change |
| Latest edit wins | Easy to explain and needs no conflict screen | Relies on device clocks, and the losing edit is dropped |
| Download everything on each sync | Correct and simple for a small list | Would need a "changes since" cursor for thousands of rows |
| `ExistingWorkPolicy.REPLACE` | An edit made during a sync always gets scheduled | May cancel a running sync, which is safe because every step can be repeated |
| Two modules | Keeps the sync rules free of Android | A little more Gradle setup |

A second consecutive conflict leaves the edit pending. The worker retries with exponential backoff, with a bounded retry budget; an edit, manual refresh or app start triggers a fresh sync if the budget runs out.

**Left out on purpose:** sign-in, deleting reports (it needs tombstones to sync correctly), photos, and handling for uploads the server permanently rejects.
