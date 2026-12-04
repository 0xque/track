# Launcher verification

Use one recorded git commit and its generated APK checksum. The design ZIP is
an interaction/visual reference, not executable Android evidence. Keep reports
explicit about the device, API, dimensions, font scale, animation setting and
whether each scenario actually ran.

## Automated checks

From `android/`:

```bash
./scripts/build-core.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Use only a disposable emulator installation for the instrumentation suite. It
resets this app's test preferences, disables optional Pulse, and creates/removes
uniquely named local tasks. It does not change the default Home app or grant
special access. To opt in explicitly:

```bash
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.trackDisposable=true \
  -Pandroid.testInstrumentationRunnerArguments.evidenceLabel=dark360
```

Alternatively run the same instrumentation package with `adb -s SERIAL shell
am instrument -w -e trackDisposable true -e evidenceLabel dark360
art.querencia.track.test/androidx.test.runner.AndroidJUnitRunner`.
Never omit the serial when another Android device might be connected.

Real UIAutomation screenshots are written under the app's external files at
`smoke/<evidenceLabel>/`. These are emulator or device pixels, not Compose
Preview renders. Preserve the original images and distinguish them from web
catalog screenshots.

## Review matrix

| Scenario | Required observation |
| --- | --- |
| First run, offline and unpaired | Explore leaves Home ownership unchanged. Clock, app drawer and Favorites work. No token error. |
| 360 dp portrait | Reference hierarchy and rounded drawer in the selected theme; no clipped primary action. |
| App Dark / Light / System | Explicit Dark and Light stay consistent across Home, drawer, Settings, menus, confirmation sheets and text selection. System follows Android night mode. Selection persists after activity and process restart; system bars remain legible. |
| Large text (200%) | Lists scroll, clock stays complete, menus/sheets reach every command. |
| Keyboard or TalkBack | Open/close drawer, search, focus and activate app actions, move a Favorite with accessible alternatives. |
| Reduced motion | System animation scale zero gives direct transitions; dragging still follows the pointer. |
| Drawer drag | Slow/fast release, reverse direction, cancellation, wrong-way movement and grid scroll remain distinct. |
| Search | App/task results, task-first Go, no-results, clear keeping focus, cancel, and Back with IME. |
| App menu | Position follows its anchor; Back/outside dismiss; App info/uninstall uses real Android UI. |
| Favorites | Preview then drop commits; cancel returns original order; accessible moves persist. |
| Restart | Force-stop/relaunch retains favorites, hidden apps, selected protected apps and original active deadline. |
| Focus | 15/25/50 applies actual duration. Open once keeps deadline; End stops; next protected launch asks again. |
| Hidden apps | Hide removes from drawer/search; Show restores without losing pin position. |
| Home chooser | Real Android chooser opens; on an approved test device, select Track then restore prior Home app. |
| Paired fixture | HTTPS/token accepted, tasks pull, offline changes persist then upload after reconnect. |

A successful emulator run does not prove OEM gesture navigation, phone-specific
Home settings or TalkBack behavior. List any such unrun cases in the handoff.
Changing a person's phone default launcher requires their explicit approval.

## Disposable HTTPS fixture

`android/scripts/https-fixture.py` implements a small synthetic pull/push contract
with stable operation acknowledgements. It tests the APK's real transport and
Settings flow; it is not the production Track server. Client recovery tests are recorded
separately from the real server migration/API regression tests.

Generate a private CA, a localhost certificate with a localhost SAN, and a random
24+ character token in a private directory outside the repository. Pass paths,
not credential values, to the fixture:

```bash
python3 android/scripts/https-fixture.py \
  --cert /private/test/localhost.crt --key /private/test/localhost.key \
  --token-file /private/test/token --state /private/test/state.json
adb -s EMULATOR_SERIAL reverse tcp:8443 tcp:8443
```

The server binds only to loopback and never logs authorization, keys or bodies.
Install the CA through the emulator's Android certificate Settings UI; do not
bypass a system confirmation. Enter `https://localhost:8443` and the private test
token in the launcher. The **debug-only** network configuration permits
user-installed certificates for `localhost` only, with HTTPS required. All
other domains and all release builds retain Android's system trust defaults.
No CA or private key is committed.

For an offline check, stop the fixture or remove the emulator's port reversal,
add a task, force-stop/relaunch Track, then restore the fixture and request sync.
Check both the local list and fixture state. Do not publish credentials in logs,
UI dumps, screenshots or a pull request.

## Legacy acknowledgement limitation

Server migration 206 records canonical task IDs for new operation acknowledgements
and their retries. It preserves older `api_ops` records whose task ID was never
stored; upgrading cannot recover that missing mapping. If an older server already
committed a create and its acknowledgement was lost, the launcher keeps its local
task and pending edits instead of guessing an ID or creating a duplicate. Those
legacy changes may need manual reconciliation. Do not clear app storage to resolve
this case until the local work has been backed up or reconciled.
