# AGENTS.md

Android app for skiing and snowboarding. It tracks runs, lifts, airtime and powder days.
The folder is named `slopes`, but the app needs its own name. "Slopes" is an existing app.

## Product decisions (settled)

- Target: Google Play Store. Plan for a privacy policy, the background-location declaration, and release signing.
- Stack: Kotlin + Jetpack Compose, Material 3, minSdk 26. Native only.
- Sport: one app with a ski/snowboard toggle per day. Board adds stance and switch fields.
- Run detection: automatic. The user presses Start in the morning and Stop at night.
  GPS + barometer split the day into runs and lifts. A slow climb is a lift.
  Recording runs in a foreground service with a location notification.
- Airtime: accelerometer free fall (near 0 g) for at least 0.2 s counts as a jump.
  The barometer checks the height when the phone has one. Store airtime, estimated height and location.
- Powder: (a) new snow in the last 24/48 h from Open-Meteo (no key);
  (b) the user tags a day or a run as powder; (c) sensor powder detection, marked experimental.
- Map: osmdroid with OSM tiles + OpenSnowMap piste overlay. No Google Maps.
- Piste names: match runs to OSM `piste:type=downhill` ways fetched from Overpass.
  Cache them per resort, so matching works offline.
- Data: tracks stay on the device in Room. GPX export.
- Backend: Firebase. Auth uses Google Sign-In + email/password.
  Firestore holds profiles, friends, summaries and live positions. Raw tracks are never uploaded.
- Social v1: share a day-summary image, friends, leaderboards (friends + per resort), live friend location.
- Live location: opt-in per day, only for chosen friends, off on Stop, positions deleted after 24 h.
- Per-resort leaderboards need anti-cheat: reject car speeds, mock locations and impossible vertical.

- App name: **Balise**, the French word for the colored pole that marks a piste's edge.
- Visual direction: a piste-marker system. The colors are data: green (easy) / blue / red / black piste colors.
  Off-piste has no color, because there are no poles: show it with a dashed outline. Never use orange for difficulty.
  Style: depth, not flat. White rounded cards (20 px radius, soft shadow) on a cold sky-tint ground (#EAF1F7).
  The Live hero card takes the current piste color. Material Symbols Rounded icons go everywhere, nav bar included.
  Fonts: Barlow Condensed for numbers, Manrope for text.
- Onboarding has 4 steps: welcome → sign in (Google / email; can be skipped) → sport, stance, units → permissions.
  The permissions are background location, notifications, and the battery-optimization exemption.
  Panels are flat and sign-like, with high contrast for sun glare and glove-sized tap targets.
  There is no home resort, so the look stays region-neutral.
- No barometer: snap GPS altitude to a cached DEM (Open-Meteo elevation API).
  Jump height then comes from airtime only. Show a small "no barometer" note.
- Anti-cheat for per-resort boards: reject mock location, speed above ~130 km/h and position teleports,
  and runs that do not match a piste of that resort. No server-side check (that needs the Blaze plan).

## Workflow

1. Design first: HTML mockups of the main screens, reviewed by the user.
2. Then build in Kotlin.

## Skills

Project skills live in `.claude/skills/`. `.agents/skills` links to the same folder, for agents that read that path.
Claude Code loads them on its own.

**Rule for every agent:** before you start a task, find its row in this table.
Read that skill's `SKILL.md` and follow it, even if the user did not name the skill.

| Task | Skill |
|------|-------|
| Stress-test a plan or open decisions with the user | `grilling` |
| Any open creative choice: names, UI look, copy, icons | `antialgorithm` |
| Compose state, remember, effects, Flow collection | `compose-state-and-effects` |
| Reusable composable APIs | `compose-component-design` |
| Coroutines, StateFlow, scopes, cancellation | `kotlin-concurrency-and-flow` |
| Compose recomposition and jank | `jetpack-compose-performance` |
| Insets, status and navigation bars | `edge-to-edge` |
| Location, sensor and notification permissions, exported components | `android-permissions-security` |
| Unit, Robolectric and Compose UI tests | `testing-setup` |
| Adding Firebase, the CLI, `google-services.json` | `firebase-basics` |
| Sign-in | `firebase-auth-basics` |
| Firestore data model and queries | `firebase-firestore` |
| Firestore security rules | `firestore-rules-creation` |
| Check rendered UI for visual defects: overflow, wrapping, spacing, dead controls | `frontend-visual-qa` |
| Build, install and run the app, emulators, screenshots, Compose previews | `android-cli` |

Design mockups: `design/build.py` generates `design/mockups/*.dc.html`.
`design/mockups/support.js` is a local preview runtime; never publish it to the canvas.
To render every screen and state to PNG with fault checks: `node design/qa/shoot.mjs <out-dir>`.
It needs Playwright and `/usr/bin/chromium`.
Canvas: https://claude.ai/artifact/75tqZxc8ixwyZ6WU9kiWJk

Sources (Apache-2.0): `android/skills` @3b5552a, `chrisbanes/skills` @4283d59, `firebase/agent-skills` @0127caa.
To update a skill, copy its new version from upstream. Read the diff before committing it.

## Conventions

- Detection logic (runs, jumps, piste matching) lives in plain Kotlin classes with unit tests, with no Android types.
- Sensor thresholds sit in one config object. Every threshold gets a comment that says where its value comes from.
- Never commit `google-services.json` keys for other people's projects, or any signing keystores.
