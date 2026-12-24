# Shared audio: what's actually possible, and what isn't

This document exists because the easy version of this feature — "press a
button, everyone in the game hears it" — is not something a sideloaded
Android app can honestly promise on stock Horizon OS. Read this before
filing a bug that shared audio "doesn't work": for most headsets, that is
the expected, documented outcome, not a defect.

## The platform wall

To make another app's outgoing voice-chat audio include a sound Coolio
Board plays, something has to inject that audio into the **microphone
capture path** that the game reads from. Android deliberately makes this
hard for third-party apps:

- `android.permission.CAPTURE_AUDIO_OUTPUT` and
  `android.permission.MODIFY_AUDIO_ROUTING` are **signature|privileged**
  permissions. They are only grantable to apps signed with the platform key
  or explicitly whitelisted as privileged system apps — never to an
  ordinary sideloaded APK, no matter what the user taps "Allow" on.
- There is no public, non-root Android or Horizon OS API that lets one app
  present itself as a virtual microphone to another app.
- Android's `AudioPlaybackCapture` API (`MediaProjection` + `AudioRecord`
  with `addMatchingUsage`) runs in the *opposite* direction: it lets an app
  capture *another* app's playback, not inject audio into another app's mic
  input. It's irrelevant here.

**Conclusion for a non-rooted headset: there is no viable method, and
Coolio Board does not claim one exists.** The status chip shows "Local
only" and, where the user has opted into the experimental mode without
root, "Shared unavailable" with the specific reason.

## What root changes, and what it doesn't

Android's AOSP audio HAL includes a standard virtual device called
**remote submix** (`AudioDeviceInfo.TYPE_REMOTE_SUBMIX`): one app can play
audio to a submix *output*, and the same or another app holding
`CAPTURE_AUDIO_OUTPUT` can read it back from a submix *input* via
`MediaRecorder.AudioSource.REMOTE_SUBMIX`. This is a real, working Android
mechanism — but it is still not the same thing as "the game's microphone
input."

Coolio Board's Root Audio Bridge (see `docs/ROOT.md` for the root-usage
rules) does exactly two real things, both genuinely implemented and
checked at runtime, not simulated:

1. Asks an already-present root manager to run
   `pm grant <package> android.permission.CAPTURE_AUDIO_OUTPUT`.
2. Probes `AudioManager.getDevices()` for a remote-submix output *and*
   input on this specific device.

If both succeed, Coolio Board can play sounds **to** the remote-submix
output. What it explicitly does **not** do, and will not invent:

- It does not force the target game's own `AudioRecord`/voice-chat session
  to read from remote-submix instead of the physical microphone. Making
  *every* app's microphone input come from remote-submix system-wide would
  require rewriting the device's `audio_policy_configuration.xml` (or
  equivalent HAL routing) and restarting `audioserver` — a systemwide,
  hard-to-cleanly-undo change that would also break microphone input for
  every other app on the headset while active. That is a much bigger,
  riskier action than "request permission, explain the change, allow
  undo," so this project does not implement it.
  system-wide.
- It does not hook, patch, or inject into the target game's process. Doing
  that to a specific third-party title would mean reverse-engineering and
  modifying someone else's running binary, which is both unverifiable in
  general and out of scope for what this app will do to other people's
  software.
- It does not claim success based on the permission grant or the submix
  probe alone. Both of those only mean the *mechanism* exists on this
  device — not that any particular game is listening to it.

In short: **most devices will show "Shared unavailable: platform refused
the permission" even with root**, because `pm grant` commonly refuses
signature permissions outright. On a device/ROM where the grant *does*
succeed and remote submix is present, Coolio Board can wire itself up to
that virtual device — but whether the specific game you're using actually
happens to read its microphone input from that same device is something
only a real two-player test can answer, which is exactly what the in-app
test is for.

## The verification workflow (why there's a "test" button at all)

Because this is genuinely unverifiable in general, Coolio Board never
flips its own status to "Shared voice chat" automatically. Settings → Root
& shared audio → **Run two-player shared-audio test**:

1. Plays a short synthesized two-tone chirp through whatever device is
   currently wired up (local speaker if not bridged, remote-submix if
   bridged) — see `TestTonePlayer`.
2. Asks you to have *another person* in your voice chat confirm, out loud,
   whether they heard it.
3. Only if you tap **"They heard it"** (and name the game/app you tested)
   does the app store that as a self-reported, per-game verification and
   switch the status chip to "Shared voice chat" — with the game name and
   date shown, and explicit wording that this is a self-report, not a
   platform guarantee.
4. Tapping **"They did not hear it"** keeps the bridge in the "Unverified"
   state and points back to this document.

This project's own build/review process could not run this test: there is
no physical Quest headset or second player available in the environment
that produced this code. **Nobody should treat the shared-audio feature as
confirmed working until a real person runs this test on real hardware and
the result is reported** (see `docs/TESTING.md` for the report template).

## If you want to go further

Two directions exist beyond what's implemented here, both deliberately left
undone rather than faked:

- **System-wide audio policy rewrite** (editing
  `audio_policy_configuration.xml` / vendor audio HAL config to remap the
  default microphone source to remote-submix, requires remount + reboot):
  possible in principle on some rooted Horizon OS builds, but device/ROM
  specific, breaks mic input for other apps while active, and is not
  something this project implements. If you pursue this yourself, do it on
  a headset you're prepared to factory-reset.
- **Per-game hook** (a Zygisk/LSPosed-style module that intercepts the
  specific game's own audio calls): would need to target one game's
  specific binary/engine, is fragile across game updates, and crosses into
  modifying another company's software without their involvement — this
  project does not pursue it.
