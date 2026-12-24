# Coolio Board 3.0

A standalone soundboard for Meta Quest 3, Quest 3S, and (where the OS
supports it) Quest 2. Import your own MP3/WAV clips, build a grid of
buttons, and play them with one press — entirely on-headset, no PC,
companion app, Shizuku, subscription, or credits required.

> **Read this before relying on "shared" playback.** Coolio Board's headline
> feature — getting *other players* to hear a sound through game voice chat —
> runs into a real platform wall on stock Android/Horizon OS. The app is
> built to be honest about that wall rather than paper over it. See
> [**docs/SHARED_AUDIO.md**](docs/SHARED_AUDIO.md) before you assume this
> works like a Discord soundboard.

---

## What's actually verified vs. what still needs your headset

This project was built and reviewed in an environment with **no physical
Quest headset and no Android SDK/emulator**, so the following distinction
matters:

| Claim | Status |
|---|---|
| Project compiles via Gradle/AGP as configured | **Verified by the CI workflow** (`.github/workflows/android-build.yml`) on every push — check the Actions tab for the actual build log and APK artifact. Not run locally in this environment (see [Build notes](#build-notes)). |
| Import MP3/WAV, create buttons, play/stop/rename/delete/search/sort, persistence after restart | **Implemented and manually code-reviewed.** Needs a real headset pass to confirm on-device (see `docs/TESTING.md` for the exact checklist to run and report against). |
| Local playback (you hear it through your own headset) | **Implemented.** Always available, no special permissions. |
| Shared playback (another player hears it through game voice chat) | **Not verified on hardware, and not guaranteed to work on most devices even with root.** The app never silently claims this is active — it requires you to run an in-app two-player test and confirm it yourself. See `docs/SHARED_AUDIO.md`. |
| Root support for SukiSU Nova / other root managers | Coolio Board **uses** root if you've already obtained it yourself through a root manager of your choice. It does **not** root your device and contains **no exploit code** — see `docs/ROOT.md` for exactly why and what that means for this feature. |

---

## Features

- Import `.mp3` and `.wav` files with the headset's own file picker (no PC).
- One button per imported sound, auto-named from the file.
- One press to play; pressing a playing sound's button replays it from the start.
- Stop All, per-sound volume, master volume, and an overlap on/off toggle.
- Rename, delete, search, and sort (name A–Z/Z–A, newest/oldest) your library.
- Imported audio is copied into app-private storage, so it survives app and
  device restarts.
- Clear status chip: **Local only**, **Unverified — run test**, **Shared
  unavailable** (with a reason), or **Shared voice chat** (only after you've
  confirmed it with a second player).
- Dark UI with white text and light-blue accents, large focusable buttons
  sized for the Quest controller's ray pointer.

## Project layout

```
app/src/main/java/com/coolioboard/app/
  model/      Sound, SoundFormat, SortMode — plain data, no Android deps
  library/    SoundLibraryRepository (JSON-backed storage) + SoundFileImporter (SAF import/validation)
  playback/   PlaybackEngine (MediaPlayer pool, volume, overlap, routing)
  audio/      SharedAudioManager, AudioRouteState, TestTonePlayer — shared-audio capability detection & the verification workflow
  root/       RootManager, RootAuditEntry — isolated, opt-in, logged, reversible root usage
  settings/   SettingsRepository — persisted user preferences
  ui/         MainActivity, SoundAdapter, SettingsDialog, SoundOptionsDialog, SharedAudioTestDialog
```

Each of import / storage / playback / shared-audio is its own package with
no circular dependencies, per the brief.

## Installing the APK

1. Push every commit (or run the workflow manually from the **Actions** tab
   — "Android Debug Build" → "Run workflow"). It builds `app-debug.apk` and
   uploads it as the `coolio-board-debug-apk` artifact.
2. Download that artifact and unzip it to get the `.apk`.
3. On the headset, enable **Developer Mode** in the Meta Horizon app
   (Settings → your headset → Developer Mode), which requires a Meta
   developer account tied to the headset.
4. Install with one of:
   - `adb install app-debug.apk` over USB or Wi-Fi ADB, or
   - A sideloading tool (e.g. SideQuest) pointed at the APK, or
   - Any on-headset file manager/browser download followed by "Install"
     (requires "install unknown apps" permission for that app).
5. Launch **Coolio Board** from the Unknown Sources / App Library section of
   the headset's app list.

No PC is required for anything *after* this one-time install — importing
sounds, renaming, deleting, and changing settings are all done entirely on
the headset using its own file picker.

## Standalone usage

- **Top bar:** Import sound, Stop all, a status chip, and Settings.
- **Import:** tap *Import sound*, pick one or more MP3/WAV files in the
  system picker. Unsupported or unreadable files are reported individually
  instead of failing silently.
- **Play:** point and press a sound button. Press it again while it's
  playing to restart it from the beginning.
- **Sound options:** long-press a button, or tap its small corner icon, to
  rename, delete, replay, or set that sound's own volume.
- **Settings:** master volume, the overlap toggle, shared-audio mode, and
  the root bridge controls described below.

## Shared audio, in one paragraph

By default Coolio Board only plays locally, and says so. Flipping Settings →
Shared audio to "Experimental: Root Audio Bridge" does nothing by itself; it
only has an effect once you've separately rooted the headset (your own
choice of tool) and explicitly tapped "Enable" through the in-app consent
dialog, which attempts exactly one logged, reversible permission grant. Even
then, the status chip stays at "Unverified" until you run Settings → "Run
two-player shared-audio test" and personally confirm a second player heard
it. Full detail, including exactly which Android/Horizon OS restrictions are
in the way, is in **[docs/SHARED_AUDIO.md](docs/SHARED_AUDIO.md)**.

## Root support, in one paragraph

Coolio Board does not root your headset, does not bundle or invoke any
exploit (including CVE-based kernel exploits like the ones used to get
SukiSU Nova onto a Quest 3/3S), and never will. If you've rooted your
headset yourself, the app's isolated `root` package can optionally run one
narrow, user-consented, fully logged command to attempt a permission grant,
and a single button reverses it. Full detail, including why most devices
refuse that grant even as root, is in **[docs/ROOT.md](docs/ROOT.md)**.

## Compatibility

| Headset | Horizon OS | Status |
|---|---|---|
| Quest 3 / Quest 3S | Any current version (Android 14-based) | Local playback: expected to work. Shared playback: experimental, unverified — see above. |
| Quest 2 | Current firmware (also Android 14-based as of late 2026) | Same as above. `minSdk = 29` is set specifically so older Quest 2 firmware (down to Android 10) is also covered, but only current-firmware Quest 2 was considered when writing this. |
| Quest Pro | Not targeted, but architecturally identical to Quest 3 — likely works, untested. |

## Troubleshooting

- **A sound doesn't play / "Playback error" toast:** the file may use a
  codec the device's `MediaExtractor` can't decode (e.g. an exotic WAV PCM
  format). Re-export the file as standard 16-bit PCM WAV or standard MP3 and
  re-import it.
- **Imported file doesn't show a button:** check for an "unsupported" or
  "unreadable" toast at import time — Coolio Board reports these instead of
  silently dropping the file.
- **Status chip stuck on "Shared unavailable":** tap the chip to open
  Settings; the detail text under "Shared audio" names the exact reason
  (no root found / platform refused the permission / no remote-submix path
  on this device).
- **Root Audio Bridge won't enable:** this is expected on most devices —
  `CAPTURE_AUDIO_OUTPUT` is a signature-level Android permission that `pm
  grant` typically refuses even as root. See docs/ROOT.md.

## Rollback / undo instructions

- **Disable shared audio:** Settings → Shared audio → Local only. Takes
  effect immediately, no root needed to turn it back off.
- **Fully undo the root bridge:** Settings → "Disable & undo changes". This
  replays every logged root command in reverse (e.g. `pm revoke ...`) and
  clears Coolio Board's own record of having enabled it.
- **Remove all imported audio/settings:** uninstall the app, or clear its
  storage from the headset's app settings — both remove `filesDir` entirely,
  which is where every imported sound and all preferences live.
- **Remove the app:** uninstall normally from the App Library; Coolio Board
  has no system-level footprint outside what the root bridge explicitly
  logs (and that section is only ever touched if you opted in).

## Build notes

This repository was authored and reviewed in a sandboxed environment with
**no Android SDK, no Gradle distribution download access, and no physical
Quest hardware**. Concretely:

- Every Gradle/manifest/resource/Kotlin file here was hand-written and
  manually cross-checked (symbol names, API availability for `minSdk 29`,
  resource references, binding field names) rather than compiled locally.
- The **GitHub Actions workflow is the real build**: it runs on a full
  Ubuntu runner with Android SDK + Gradle network access and will surface
  any compile error as a failed check. Treat a green "Android Debug Build"
  run as the actual compilation proof, and a red one as something to open
  an issue/PR against with the log attached.
- If you have Android Studio locally: open the project root, let it sync,
  and `Run ▶` or `./gradlew assembleDebug` as usual.

## License

No license file is included; add one appropriate to how you intend to
distribute this (e.g. MIT/Apache-2.0) before publishing.
