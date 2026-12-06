# Verification

## December 6, 2026 integrated final implementation

Arcadio's map-reliability commit `125693d` is integrated on top of the quest
changes and Juela's merged member work. Existing authors and commits are retained.
The final candidate is version 1.0 (version code 3), built using JDK 21,
Gradle 8.9 and Android Gradle Plugin 8.7.3.

- `assembleDebug`, `assembleDebugAndroidTest` and all seven JVM unit tests passed.
- Lint completed with zero errors and 31 non-blocking warnings.
- The complete configured-key Android suite passed: **22 passed, zero failed,
  zero skipped**, in 83 seconds on Pixel_4, Android 12 / API 32.
- APKs were installed using `adb install -r`, followed by direct AndroidJUnitRunner
  instrumentation. The app was not uninstalled or cleared. This emulator had no
  existing FoodQuest database at the beginning of the integration checks.

The suite covers quest creation, editing, deletion/cancellation, rating,
completion/points, draft/search restoration, member validation/persistence,
missing-record loading states, outgoing intents, coordinate validation and
database upgrades from versions 1 and 2 to version 3. Migration tests retain
quests, progress and member contacts in dedicated test databases.

The map workflow saves a manually confirmed Toronto pin, loads embedded and
full-screen tiles, recreates the activity and checks the restored map, then
enables the location layer after permission is granted. Saved snapshots were
visually inspected: road/building tiles rendered, and the restored/full-screen
maps show the quest marker. Location is simulated; physical GPS accuracy is not
established by this check.

Android's native geocoder returned service-unavailable on this emulator even
though Maps SDK tiles rendered. Automatic address resolution is therefore not
claimed as verified. The final implementation provides Set quest location and
map long-press confirmation, persists optional coordinates and reuses them for
maps/directions. Editing the address clears an outdated pin.

Earlier runs were interrupted by Pixel Launcher and System UI not-responding
dialogs. One complete run had 16 passes and six window-focus failures while the
System UI dialog covered FoodQuest. After the observed dialog was closed, the
complete uninterrupted rerun produced the 22-pass result above.

Contact/directions tests inspect intents; no real email/SMS was sent and no call
was placed. External application/account setup and a physical-device check remain
team tasks. API 26 and API 35 devices have not been exercised. The final video,
individual presentation preparation and D2L submission remain outstanding.

The entries below describe earlier milestone builds and their limitations.

## December 2, 2026 final quest-workflow checks

Juela's team-validation changes were brought in from merged commit `d30774c`.
The final quest changes add corrected-field feedback, trimming and first-error
focus/scrolling, saved draft fields and difficulty, search/tag restoration, a
clear-filter action for empty results, and singular/plural quest counts.

An isolated copy used application ID `com.comp3074.foodquest.finalcheck`, JDK 21,
Gradle 8.9 and the Pixel_4 emulator on Android 12 / API 32. It did not copy the
Maps API key or overwrite the existing demonstration application/database.

- `assembleDebug` and `assembleDebugAndroidTest` passed.
- Four unit tests passed.
- Lint passed with zero errors and 15 non-blocking warnings.
- The complete Android suite ran 17 tests: 16 passed, one map-rendering test was
  skipped because the isolated project had no Maps key. Juela's member tests,
  repository/migration tests, outgoing-intent tests and existing quest workflow
  passed alongside the four new final-workflow tests.

The new tests verify:

1. Required-field and points errors clear after correction; every quest draft
   field and selected difficulty survive activity recreation.
2. Editing a completed/rated quest trims the saved text and preserves completion,
   rating and points, including after database reopening.
3. Cancelled deletion retains the record and points. Confirmed deletion removes
   the quest, updates search/tag data and achievement points, and remains deleted
   after reopening. The clear-search action recovers the list from empty results.
4. Search text and a selected custom tag survive activity recreation and the
   ViewModel's asynchronous database reload.

The first Android run had three window-focus failures while an Android System UI
not-responding dialog covered the application. The dialog was confirmed visually
and dismissed. The full uninterrupted rerun produced the results above. Tests
created only temporary records and removed their own records in cleanup.

Arcadio's map-reliability changes are still pending. This run does not establish
real map rendering, physical GPS accuracy or successful external application
workflows. After his changes are integrated, repeat the configured-map and device
checks, record a new final demonstration, and submit the repository/video links.

The older entries below are historical milestone results.

## Student ID correction

Almas Sultana's registered ID was corrected to `101568934` in the README, About
screen, seeded team record and introduction slides. Database version 2 applies
a targeted data migration to existing version 1 installations without deleting
quests or contact information.

The debug build, unit tests and lint passed after the correction. All four
repository instrumentation tests passed, including the new migration test that
checks the corrected ID, retained email and retained quest. These tests used
`foodquest-test.db`; the app was updated with `adb install -r` to retain existing
application data. Map and UI workflow tests were not rerun for this text/data fix.

## November 8, 2026 Maps setup verification

The locally saved Maps key was detected without printing its value. The debug
app rebuilt successfully, unit tests passed, and lint passed. All seven emulator
tests then passed, including the new map workflow (eleven tests total).

The live map test verified:

- Google map tiles loaded and a quest marker appeared at the geocoded address
  `200 King Street East, Toronto, ON`.
- The full-screen map loaded tiles at the same quest location and closed normally.
- Both map views produced nonblank SDK snapshots, which were visually inspected.
- With location permissions granted in the emulator, the Show my location action
  enabled the map's location layer.

This verifies map rendering, geocoding and permission-enabled location display
configuration. It does not verify real GPS accuracy on a physical phone or that
external mail/SMS/directions applications complete their workflows.

The first map run was interrupted by an Android System UI not-responding dialog.
After clearing that emulator dialog, the map and regression tests passed; the
location-layer check was then added and the complete suite passed again.

`local.properties` remains ignored by Git. The key is not included in tracked
source files. The repository changes are still local; publishing, the team video
and D2L submission remain pending.

## November 8, 2026 initial recheck (before Maps setup)

Both commands completed successfully using JDK 21 and the Pixel 4 API 32 emulator:

```powershell
./gradlew.bat assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest
./gradlew.bat connectedDebugAndroidTest
```

Four unit tests and six emulator tests passed. Lint reported zero errors and
17 non-blocking warnings. The two additional emulator tests check that email
retains its recipient, subject and multiline body, and that SMS, dialer and
directions requests retain their destinations. They capture outgoing intents;
they do not send messages, place calls, or prove that an external composer works.

The email URI construction was corrected: appending query parameters with a
hierarchical URI builder could discard the opaque mailto recipient.

The Maps API key is still absent from local.properties. Embedded maps, GPS,
geocoding and external applications remain unverified. These checks, the team
video, publishing the repository changes, and the D2L submission are still pending.

## October 31, 2026 checks

Environment: Windows, JDK 21, Gradle 8.9, Android Gradle Plugin 8.7.3,
Pixel 4 emulator running Android 12 / API 32.

Command completed successfully:

```powershell
./gradlew.bat assembleDebug testDebugUnitTest lintDebug connectedDebugAndroidTest
```

- Debug APK built successfully.
- Four unit tests passed: name/tag filtering, difficulty search, tag normalization,
  and points calculation.
- Three on-device repository tests passed: quest CRUD/rating/completion across
  database reopening, team edits across reopening, and invalid point rejection.
- One on-device UI workflow test passed: add a quest, retain form fields through
  activity recreation, save, search, open details, rate, complete, and verify the
  saved record through a reopened database.
- Lint passed with zero errors. Non-blocking warnings remain, including pinned
  dependency versions, KAPT usage and untranslated strings.
- The UI test exposed a disabled-completion-button bug after rating. The button
  now observes busy state, and the full test suite passed after the fix.

Earlier emulator attempts failed because of a frozen System UI snapshot and an
installation attempted before Android storage finished starting. The successful
run used a cold-booted emulator after its boot completed.

Not verified: embedded/full-screen Google Maps rendering, real GPS location,
geocoding with a valid configured key, or the external email/SMS/phone/directions
applications. These require team setup and device checks. API 26 and API 35
devices have not been tested. Do not describe these checks as completed in a video.

Changes are local and have not been committed or pushed by this verification step.
