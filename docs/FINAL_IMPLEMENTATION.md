# Food Quest final implementation

Team P23: Almas Sultana (101568934), Arcadio Vega (101569135), and Juela Topi
(101087887). Instructor: Przemyslaw Pawluk. Application version: 1.0.

The final source integrates the existing quest-workflow changes, Juela's merged
member-validation work, and Arcadio's `arcadio/map-reliability` commit. Commit
authors and their existing history are retained.

## Field-game requirements

The following mapping uses the field-game option in the course specification and
the accepted Food Quest design. Verification outcomes are recorded separately in
[VERIFICATION.md](VERIFICATION.md); implementation alone is not proof that a
device or external application has been checked.

| Requirement | Implementation | Verification |
| --- | --- | --- |
| Add, view, edit and remove points of interest | Quest form, list and details; Room repository/DAO | Repository and quest workflow tests |
| Store name, address, task and extensible tags | Quest entity and form; normalized comma-separated tags; optional coordinates | Persistence, migration, editing and search tests |
| Rate points of interest | Detail rating selector; saved rating | Quest workflow and repository tests |
| List, search names/tags, select details | Recycled quest list, text search and tag filter | Quest rules and final workflow tests |
| Map a destination and open directions | Google Maps SDK, shared address lookup and external directions intent | Configured-map test and outgoing-intent tests |
| Full-screen quest map | Full-screen map dialog with address footer and retry | Configured-map snapshots and screen inspection |
| Share point information from details | Encoded email recipient/subject/body intent | Outgoing-intent tests; account setup needed in mail application |
| Add, view, edit and contact members | Team list/form; shared UI/repository validation; email/SMS/dialer actions | Member UI, repository and outgoing-intent tests |
| About with team members | About screen with registered names and IDs, instructor and version | Source and emulator screen inspection |
| Splash screen and logo | Splash screen with vector logo and Explore action | Emulator launch inspection |
| Food Quest progress and achievements | Saved completion; points derived from completed quests; badge progress | Completion, edit and deletion tests |
| Reliability and shared styling | Off-main-thread database/geocoding work, view-scoped observers, retry/cancellation and XML styles | Build, lint, unit and Android checks |

## Architecture and recovery

`MainActivity` hosts screen Fragments. `QuestViewModel` coordinates database work
on an IO dispatcher and publishes saved lists. `QuestRepository` validates data;
Room generates the `QuestDao` implementation. Database version 3 retains the
student-ID correction and adds nullable latitude/longitude columns with an
additive migration from version 2. Existing records are not reset or destructively
migrated.

The map screens share `AndroidAddressLookup` and `AddressLookupController`.
Lookup distinguishes coordinates, no match and service failure. Retry is disabled
while a request runs. Closing the screen cancels delivery to the removed UI.
The embedded map creates its container before child Fragment restoration and
waits for saved quest data, preventing an unavailable state caused solely by an
unfinished Room load. Full-screen footer padding keeps map attribution visible.

Android's geocoding provider can be unavailable even when map tiles work. In
that case, use **Set quest location**, enter coordinates, or zoom and long-press
the map to choose a point. Confirm it with **Save location**. The pin is stored
in Room and is used by the embedded map, full-screen map and directions. Changing
the address in the quest form clears the old pin so it cannot silently refer to
the previous address. Automatic successful lookups are also saved for reuse.
No additional geocoding service or paid API is introduced.

For the example address `200 King Street East, Toronto, ON`, the demonstration
pin can use latitude `43.6517` and longitude `-79.3705`. These are example quest
coordinates, not a measurement of the user's GPS location.

Quest drafts retain fields and difficulty, corrected field errors clear, and
the list offers a clear-filter action after an empty search. Editing a completed
quest retains its rating and completion. Confirmed deletion removes the record
and its derived points; cancellation leaves both unchanged.

## Contact behavior and test limits

The accepted proposal describes Android email and directions intents. The app
uses installed mail, SMS, dialer and mapping applications. It does not send a
message, place a call or provide its own messaging server. The specification's
phrase "without leaving the application" must not be presented as a claim that
these external composers are built into Food Quest. Use the actual handoff
behavior in the demonstration and confirm the interpretation with the instructor
if this wording is questioned.

Map tiles and address lookup need a valid, restricted local Maps SDK key and
network access. The key belongs in ignored `local.properties`, not GitHub,
screenshots or the video. Emulator location is simulated. It does not establish
physical GPS accuracy, and intent-construction tests do not establish that an
external account, composer, carrier or navigation workflow is configured.

## Final submission steps

1. Use the merged `master` version and the latest verification record. On the
   device used in the demonstration, check map tiles, marker, full-screen map,
   permissions, retry, directions, and the configured email/SMS/dialer handlers.
   Cancel any test composer or dialer rather than sending a real message/call.
2. Record a new short final video: Splash, add/search/detail, edit/rate/complete,
   achievements, restart persistence, delete/cancel, maps and directions, email
   sharing, team add/edit/contact, and About. Show only checks actually performed.
   The earlier functional-prototype video predates these final changes.
3. Each member should review the full screen-to-ViewModel-to-repository-to-Room
   flow and the map/contact workflows, not just their own files. The presentation
   includes individual questions about the entire system.
4. Submit the existing repository link and the new final video through D2L.
   Confirm the exact deadline and video/link format on the assignment page.
   This guide is repository documentation, not an extra required upload.
