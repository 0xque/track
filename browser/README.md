# Track Pulse

Pulse is a desktop Chrome and Firefox extension for noticing browser habits and protecting Track focus sessions. Build from the repository root with Node 22+:

```sh
npm --prefix browser test
node browser/build.mjs
```

- Chrome 120+: open `chrome://extensions`, enable Developer mode, and **Load unpacked** from `browser/dist/chromium`.
- Firefox 128+: select **This Firefox → Load Temporary Add-on** at `about:debugging` and choose `browser/dist/firefox/manifest.json`. The temporary developer load disappears on restart; it is not a signed store release.

## Browser activity, on this browser only

Select **Open browser activity** in the toolbar popup and enable local observation. Tab access is optional and required only for local site recording or optional coarse sync categories. Pulse measures time in the selected tab of a focused normal window while the OS reports activity. It does not read page content or collect incognito data. It keeps normalized hostnames (not addresses, paths, queries or titles) and timestamped intervals, with a profile-session tab label. Tabs from different browser sessions do not merge. Short or uncertain windows can be missed; the result is not proof of attention. A timely browser transition can end an interval; delayed samples, idle/lock transitions and long gaps are conservatively discarded.

The **Sites**, **Tabs** and **Visits** views show Today, 7 days or 30 days. Exclusions discard matching local rows and prevent future observations/imports for those domains. Change or disable collection without deleting existing data. Export or erase local data explicitly. Older data is pruned after 30 days when the browser is running, with up to 2,000 observed intervals and 3,000 imported visits; the UI reports capacity truncation. No cloud sync is necessary.

**Import browsing visits** is separate, explicit and bounded. Pick a range and approve the gesture-scoped history permission. Pulse records only hostname and timestamp, deduplicates overlaps by local visit identifier, then releases the history permission. Existing browser history is not modified. Firefox may expose synced profile visits; Chromium excludes visits explicitly marked as non-local. No duration is inferred from a visit. Large histories may import only a bounded subset, which Pulse labels.

## Study Mode protection

In the popup, enter domains and choose a local timer, or connect to your Track HTTPS origin and use **Follow my Track focus timer** with a token that includes `focus:read`. Give access only to the domains you chose. Automatic mode follows an unpaused Track **Lock-In** focus phase (not a separate Android-only timer). Breaks, pauses, expiry, revoked permissions and connection loss release protection; the next poll may take around 30 seconds or longer if the browser is suspended. Restart requires opting back in. Stop immediately from the toolbar popup.

By default the browser blocks new matching main-page requests for exact hostnames and subdomains. If you explicitly enable **Also move already-open matches aside**, finished ordinary matching tabs are navigated to the local Study Mode page, which can discard unsaved changes. Tabs are not closed, and no original URL is persisted in that page. Use Back after protection ends. Browser session rules, cached navigations and poll/expiry delays do not provide an OS-wide or tamper-proof lock.

## Optional Track sync and provenance

Pair with a dedicated token. Only after enabling coarse sync with `activity:write` does Pulse send aggregate active intervals (optional category), never hostnames, tab labels, addresses, or history. Your site/time ledger is stored separately and stays even when you disconnect. To remove sync access permanently, also revoke the token in Track Settings. Disconnect only clears the unsent sync queue; it cannot erase records already sent to Track.

The browser build reuses the actual vendored Querencia CSS tokens and baseline Button, Field, Check, Surface, Stat, Status, Segmented, Empty and Dialog primitive styles with their native HTML counterparts. See the bundled `QUERENCIA-NOTICE.md` and `QUERENCIA-LICENSE`; there are no remote CSS or JavaScript dependencies.
