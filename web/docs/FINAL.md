# Track Overview review

Base `8ae776ed2dc37a8385e0fe989fd65cb26f0cb94d`, the checked-out Track main from the #88 merge. The review branch is `design/today-overview`.

## Changes

- `src/app/page.tsx` now renders Today, the configured local date and a primary link to `/lock-in#session`. The link shows Resume focus when there is an active Lock-In session. The existing Lock-In route still starts, pauses, resumes, saves and discards sessions. The legacy timer with Stop & save and Discard remains in its saved widget and on Focus.
- `src/app/_overview/` holds the scoped styling, agenda and capture form. The capture form uses the same authenticated `createRowAction("tasks", …)`. The priorities list keeps the existing three ranked tasks, adds up to six distinct open tasks due today or earlier, and keeps each row’s priority, status and due label. All tasks links to Plans. The agenda picks up actual calendar events including recurrence, plus today’s study and focus logs. The Now marker uses the request time and appears only between timed entries.
- `src/lib/queries.ts` supports an explicit end date for the two seven-day reads and a study-and-focus-only timeline query. Calls without those options retain their previous query behavior. The readouts show the next exam, study minutes and accuracy, and focus minutes and sessions from SQLite.
- `src/components/track/widget-board.tsx` puts the existing secondary content and controls in Details. All widget IDs and presets are retained. Details uses the `track.home.layout` order and hidden IDs. The new Today sections are always present. Customize offers the existing presets, drag ordering and keyboard controls for every widget, including hidden widgets. Each widget’s contents mount when its disclosure opens. The server still builds the existing widget data and actions for the request.
- The Overview uses the existing Querencia Button, TextField, Status, Empty, Stat, Segmented and tokens. See [DESIGN.md](DESIGN.md) for the registry, source files and fallback decision. Track’s source packaging and license notices remain in effect.

## Verification

| Check | Result |
| --- | --- |
| TypeScript and ESLint | `tsc --noEmit` and `eslint src --max-warnings 0` exited 0. |
| Disposable SQLite tests | Four checks passed. They cover empty reads, task deduplication with status and due retention, real calendar events and logs with a conditional Now marker, and seven-day totals that exclude future rows. |
| Serial web test suite | 127 test files passed and two failed. The loopback tests in `src/lib/devices/check.test.ts` and `tools/study-nanny/sync.test.mjs` hit `listen EPERM: operation not permitted 127.0.0.1`. |
| Corresponding source | The existing packager ran from the clean review commit. The archive contains the change, both Track licenses and the Querencia LICENSE and UPSTREAM-NOTICE. |
| Production compilation | Next.js 16.4.6, `next build --webpack`, stopped at `Could not parse output from TypeScript's --showConfig`. Direct TypeScript configuration output parsed, while Next’s subprocess returned exit 0 with an empty stdout in this sandbox. |
| Actual browser and screenshots | The app failed to bind `127.0.0.1:3147` with `listen EPERM`. Chromium independently stopped at `sandbox_host_linux.cc:41`, `shutdown: Operation not permitted`. No screenshots were captured. Sign-in, the action flows, keyboard behavior, reduced-motion behavior and the 390px overflow check remain unverified in a browser. |
| Track #83 | `a61e643` was absent from the local Track checkouts checked. GitHub DNS failed in the shell, and the web fetch returned a cache miss. The earlier patch could not be reviewed. |

## Local commit

The managed sandbox mounts the checkout’s `.git` read-only. The review commit was created in a private copy under this checkout and exported to `web/data/overview-review/track-today-overview.bundle`. The main worktree contains the same file changes. Inspect or import the commit with `git fetch web/data/overview-review/track-today-overview.bundle refs/heads/design/today-overview`. Fetching leaves the current branch and working files in place.

## Run the browser review

Use a Node version supported by Track and the Playwright Chromium installation. Work from `web/` and keep the server and Playwright runs serial across revisions. The fixture tool creates `data/overview-review/fixture.sqlite` exclusively from Track’s migrations plus explicit test records. It refuses to overwrite an existing file. Stop the server before replacing this disposable fixture for the empty scenario. Serve baseline and review at the same loopback address and point both at the same absolute fixture path. Run the capture script from the review checkout’s `web/` directory so all images are collected together.

```bash
export TRACK_TZ=UTC TRACK_TIMEZONE=UTC
export TRACK_PASSWORD="$(node -p 'crypto.randomUUID()')"
export TRACK_SESSION_SECRET="$(node -p 'crypto.randomBytes(32).toString("hex")')"
export TRACK_DB="$(node --import tsx tools/overview-review/fixture.ts populated)"
export NEXT_TELEMETRY_DISABLED=1 CIRCLE_NODE_TOTAL=2 RAYON_NUM_THREADS=2
node node_modules/next/dist/bin/next dev --hostname 127.0.0.1 --port 3147
```

In a separate shell with the same disposable password, run `node tools/overview-review/browser.mjs before populated` for baseline and `node tools/overview-review/browser.mjs after populated` for review. Use `fixture.ts empty` when creating the empty fixture and use `empty` instead of `populated` for both capture commands. The script writes full-page PNGs at 1440px and 390px in both themes. Use `PLAYWRIGHT_MODULE` to point to a local Playwright installation if needed. On the populated review fixture, run `node tools/overview-review/browser.mjs after interactions` after the screenshots. The interaction run mutates the disposable fixture and includes real sign-in, capture persistence, focus start/pause/resume, lazy widget rendering and layout preference persistence.
