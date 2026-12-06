# Food Quest

COMP3074 project for Team P23. A standalone Android game for
discovering food places through quests, ratings and points.
Version 1.0 integrates the quest, member-validation and map-reliability work.

## Team

- Almas Sultana - 101568934
- Arcadio Vega - 101569135
- Juela Topi - 101087887

Instructor: Przemyslaw Pawluk.

## Run

1. Open this folder in Android Studio.
2. Set the Gradle JDK to 17 or 21; sync the project.
3. Run the app on an Android 8.0+ device or emulator.
4. Add a quest with a complete address. New installations start with an empty
   quest list and the three registered team members.

Google Maps needs your own API key. Add `MAPS_API_KEY=your_key` to the ignored
`local.properties` file, then rebuild. See [setup and verification](docs/FUNCTIONAL_PROTOTYPE.md).
Without a key the app can open external directions, but does not display a map.

## Structure

- `MainActivity`: activity layout and Fragment navigation.
- `ui/`: individual screens and lifecycle-aware QuestViewModel.
- `data/`: Room entities, DAO, database, tag converters and repository.
- `domain/QuestRules`: searching, tags and points.
- `res/layout/` and `res/values/styles.xml`: shared layouts and styling.

Quest and team records are stored locally in Room / SQLite. Database operations
run off the UI thread. There is no backend or multi-device synchronization.

## Features

- Add, view, edit and delete quests; validate required fields and point values.
- Search names, difficulty and tags; use cuisine names as tags.
- Rate quests, mark them complete, and track points and badges.
- Persist quests, ratings, completion and team contact details across restarts.
- Open an embedded or full-screen Google map after key configuration.
- Retry failed address lookups and keep quest maps usable when location access
  is denied. Map containers are retained correctly during screen restoration.
- Save a quest pin manually when address lookup is unavailable; reuse the pin
  in embedded/full-screen maps and directions. Changing the address clears it.
- Open Google Maps directions and email/SMS/dialer applications.
- Splash logo and About screen with registered team names and IDs.
- Retain quest drafts and difficulty across activity recreation, with field-level
  validation and recovery from empty search results.

Contact actions use installed applications. They do not send messages or place
calls automatically. Embedded/full-screen maps and the permission-enabled location
layer were verified on API 32 with the team's locally configured key. Real GPS
accuracy and external application workflows still need physical-device checks.

## Checks

```powershell
./gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
```

On a booted test emulator, install the APKs with `adb install -r` and run
`adb shell am instrument -w -r com.comp3074.foodquest.test/androidx.test.runner.AndroidJUnitRunner`.
The APKs are in `app/build/outputs/apk/debug/` and
`app/build/outputs/apk/androidTest/debug/`. The `-r` update preserves application
data. Use a dedicated test device and back up any important demo records.
`connectedDebugAndroidTest` is also available on a disposable emulator; Gradle's
device-test installer can uninstall the application after the run.

The instrumentation suite uses separate databases for repository tests. UI
tests create temporary quests and remove their own records during cleanup.
The map test requires a configured key and network access; it is skipped when no
key is configured. It adds and removes its own temporary quest.
See [recorded verification results](docs/VERIFICATION.md) for the checks performed
and the features that still need device testing.

## Submission

The final submission requires the repository link and a new video demonstrating
the integrated application's full functionality. The earlier functional-prototype
video does not demonstrate the final quest and member improvements.

All three implementation streams are integrated: quest validation and progress,
team-member validation and draft restoration, and map lookup recovery and
location-permission feedback. See [final implementation and submission checks](docs/FINAL_IMPLEMENTATION.md)
for the requirement mapping, current verification and remaining recording/device
steps. Read the latest dated entry in [verification](docs/VERIFICATION.md) before
describing a check as completed.

See [functional prototype notes](docs/FUNCTIONAL_PROTOTYPE.md) for the architecture,
requirements, setup, remaining limitations and manual verification steps.

Every member must make real contributions and commits and understand the entire
system. Describe only workflows your team has tested in the submission video.

## References

- [Android ViewModel](https://developer.android.com/topic/libraries/architecture/viewmodel)
- [Room persistence](https://developer.android.com/training/data-storage/room)
- [Google Maps SDK setup](https://developers.google.com/maps/documentation/android-sdk/start)

