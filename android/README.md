# Track Launcher

The native Android Home app for Track. Kotlin/Jetpack Compose renders a flat
monochrome Home with a live clock, Today tasks and Favorites; a rounded gesture
drawer holds installed apps and task search. The local Rust/UniFFI core stores tasks
and an offline outbox in SQLite. Home, the drawer and Favorites work without
an account or server.

The approved Notch icon is shared with
[`docs/assets/track-launcher-notch.svg`](docs/assets/track-launcher-notch.svg).
Inter is bundled with its original Open Font License; see [NOTICE.md](NOTICE.md)
and Settings → About type. Clock and countdown digits are tabular.

## Build an exact revision

Use JDK 21, Android SDK API 37 (some package indexes call it `android-37.0`),
NDK `27.2.12479018`, Rust and `cargo-ndk`:

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo install cargo-ndk --locked
export ANDROID_HOME="$HOME/Android/Sdk"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018"
export JAVA_HOME=/path/to/jdk21
cd android
./scripts/build-core.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
sha256sum app/build/outputs/apk/debug/app-debug.apk
git rev-parse HEAD
```

`build-core.sh` runs Rust tests, compiles real ARM64/ARMv7/x86_64 libraries and
regenerates Kotlin bindings. The debug APK runs on phones and x86_64 emulators.
Release packaging keeps the two ARM ABIs. The existing Android CI runs the same
core, JVM-test and debug-assembly path. No workflow publishes the APK.

`assembleRelease` still uses the local debug signing key for personal sideloads;
it is not a store-release signing setup. Install only on a chosen test device:

```bash
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
```

Record the commit and APK SHA-256 together. A build or a mockup does not establish
phone behavior; [verification instructions](docs/launcher-verification.md)
separate emulator, physical-phone and server checks.

## First run and Home ownership

**Explore first** opens Track without changing Android's default Home app.
**Set up Track**, or Settings → Default Home app, opens Android's own chooser.
Android requires the user to select the launcher. To return to your previous
launcher, open the same chooser and select it. Track never sets the Home role
silently.

Settings → Appearance selects Dark, Light or System for the entire launcher.
Dark is the default; Light uses paper surfaces and dark text throughout, and
System follows Android. The selection is saved across restarts. Home, the drawer,
Settings, app menus and confirmation sheets share one palette, including text
selection and focus indicators. System animation scaling is honored. Each primary action
has a minimum 48 dp target, and the lists scroll at large text sizes.

## Apps, Favorites and focus

Swipe up from the handle or activate **Open app drawer**. Pull its header down,
activate **Close drawer**, or use Back to return. Search includes local tasks
before matching apps; Go opens the first task or app. **Clear search** preserves
input focus; **Cancel search** closes the drawer. Opening a task does not complete
it until the explicit command is selected.

Long-press an app, or use Menu / Shift+F10 on a focused item, for Favorites,
focus protection, hiding, Android App info, and Android's uninstall flow.
Favorites preview their order during a grip drag, save on drop, and roll back
on cancellation. **Move up / Move down** are available in the menu and as
accessibility actions. Hidden apps remain installed; Settings → Hidden apps →
**Show** restores them to search and to their prior Favorite position.

Focus protection is a local, voluntary launcher session. Select apps and a
15, 25 or 50 minute duration in Settings. Protected launches ask before opening;
**Open once anyway** keeps the timer running. Only launches through Track are
protected—Android notifications, links and other launchers are outside this
policy. App selection and the original monotonic deadline survive process
restart. A phone reboot ends the timer while retaining the selection. This local
session does not claim to be the web lock-in timer or an uploaded focus log.

## Optional pairing

In Settings → Pair Track, supply your own bare HTTPS server origin and token.
On that server, `TRACK_API_TOKEN` must be configured (at least 24 characters).
The token is encrypted using a key in Android Keystore. **Use Track offline**
removes the connection credentials and keeps local tasks. Unpaired automatic
sync makes no HTTP request and shows a neutral local state.

Pairing validates a complete authenticated snapshot before saving credentials
or sending the outbox. The cache remains bound to the first verified origin,
including after disconnect, so queued work cannot leak to a different server.
Offline task IDs are reconciled with server acknowledgements, including retries
after a lost response. These existing repairs are reused from PR #80 with its
required server acknowledgement migration; the old UI and LocalFocus timer are
not copied. Update the Track server with the matching migration before using
those recovery guarantees. Use a disposable known-good server for review; do not
assume the public Track site is healthy.

## Optional Pulse activity tracking

Pulse stays behind its own Settings section. Use a separate scoped
`activity:write` token, grant usage access through Android, and explicitly enable
collection. Only closed observed activity intervals are uploaded; app/package
names and content are never included. WorkManager keeps a bounded offline queue
and stable retry IDs. No pre-enablement history is collected. Android can delay
jobs, deny permission or omit events; missing time is unknown. Disabling clears
local credentials and unsent data. Server records and token revocation remain
separate. An in-flight request may finish before cancellation.

## Layout and license

- `core/`: SQLite state, outbox, Home calculations and Rust tests.
- `app/`: native Home, drawer, Settings, Android integrations and tests.
- `scripts/`: native build and disposable HTTPS fixture.
- `docs/`: interaction notes, review instructions and Notch SVG master.

MIT; preserve the repository [LICENSE](../LICENSE) and bundled font notice.
Reusable Compose examples are developed separately in
[0xque/design](https://github.com/0xque/design), without Track data or sync code.
