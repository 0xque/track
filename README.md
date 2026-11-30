# Track

I wanted one place to see what I had to do today, plan what to study next, and actually lock in. So I built Track: a self-hosted dashboard and an Android home screen that syncs with it.

## Description

I use the web app when I need the full picture: tasks, habits, exam prep, focus sessions, and the rest of my plans. On my phone I mostly want the next task and the apps I reach for, so the launcher keeps those on Home and puts the rest in a searchable drawer. It caches a copy on the device and can queue supported changes offline.

The web app runs on Next.js and SQLite. The launcher uses Kotlin and Compose for the interface and Rust for its local store and sync queue. This is built for one person running it on their own server.

### Screenshots

![Track's Lock in screen with a focus timer, session presets, and a sample daily schedule](docs/track-lock-in.webp)

*Lock in, running locally with sample data.*

## Getting started

### Dependencies

- **Web:** Node.js 22.5+ and pnpm.
- **Android:** an Android 8.0+ phone on ARM, JDK 21, Android SDK platform 37, NDK `27.2.12479018`, Rust, and `cargo-ndk`. See the [Android build notes](android/README.md) for the exact commands.

### Installing

```bash
git clone https://github.com/0xque/track.git
cd track/web
cp .env.example .env.local
pnpm install
```

Set `TRACK_PASSWORD` in `.env.local`. If you want phone sync, also set a separate `TRACK_API_TOKEN` of at least 24 characters. Keep both out of Git.

### Running Track

```bash
pnpm dev
```

Open [localhost:3000](http://localhost:3000) and sign in with the password you set. For a real server, follow the [web setup guide](web/README.md) and use HTTPS.

To try the launcher, [build and sideload it](android/README.md#build). Open Track's Settings, enter your server's HTTPS address and sync token, then tap **Save and sync**. Use **Choose default home app** when you're ready. You can switch back to your old launcher from the same picker.

## Help

- **Can't sign in?** Check `TRACK_PASSWORD` and restart the web server after editing it. If you're behind a proxy, check `TRACK_PUBLIC_URL`.
- **Phone not syncing?** Check the HTTPS address and make sure the launcher has the sync token, not your dashboard password.
- **Moving servers?** Back up the SQLite database in `web/data/` first, or the location you set in `TRACK_DB`.

## License

The combined [web app](web/) is [AGPL-3.0](web/LICENSE) and includes [Querencia UI](web/src/vendor/querencia). The standalone Android launcher and the original MIT material retain the [MIT license and notice](LICENSE). Third-party notices still apply.
