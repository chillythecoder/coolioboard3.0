# Root support: what Coolio Board does and does not do

## The one-sentence version

Coolio Board **uses** root if your headset is already rooted by a tool you
chose and installed yourself; it never obtains, bundles, downloads, or runs
anything that roots the device for you.

## Why this project doesn't integrate a rooting tool

During development, a specific exploit/root project was suggested for this
purpose (a CVE-based kernel privilege-escalation exploit for Quest 3/3S that
installs SukiSU Nova). That kind of tool was deliberately **not** fetched,
vendored, built against, or referenced as executable code anywhere in this
repository, for a simple reason: it's an unpatched-vulnerability exploit
against a locked-down consumer device, and shipping or wiring up exploit
code isn't something this project does, regardless of the end goal being a
legitimate one (rooting a device you own).

This is a line about the *mechanism*, not about whether rooting your own
headset is acceptable — it generally is, and plenty of legitimate Android
apps are "root-aware" in the sense described below. If you want your
headset rooted, that's a decision and a process entirely between you and
whichever root manager you choose (Magisk, APatch, KernelSU, SukiSU Nova,
etc., installed and updated by you, at your own risk, understanding it can
trip Meta's own integrity checks, void warranty expectations, or in the
worst case brick the device). Coolio Board starts only *after* that's
already done.

## What the `root` package actually contains

Everything root-related lives in `app/src/main/java/com/coolioboard/app/root/`,
isolated from the rest of the app:

- **`RootManager.isRootAvailable()`** — checks for an existing `su` binary
  (`which su`, plus a few common install paths). Read-only, changes
  nothing.
- **`RootManager.enableAudioBridge()`** — only called after the user
  explicitly taps "Allow" on an in-app dialog that states the exact command
  about to run. It runs exactly one thing through `su -c`:

  ```
  pm grant <applicationId> android.permission.CAPTURE_AUDIO_OUTPUT
  ```

  The attempt — command, success/failure, and raw output — is appended to
  a local, human-readable audit log (`filesDir/root_audit_log.json`). The
  app then re-checks `checkSelfPermission` itself rather than trusting the
  command's exit code, so it can't report success that didn't actually
  happen.
- **`RootManager.disableAndUndo()`** — replays the audit log in reverse
  (currently: `pm revoke <applicationId> android.permission.CAPTURE_AUDIO_OUTPUT`)
  and then deletes the log. Available any time from Settings → "Disable &
  undo changes," with no root required to turn the feature back *off* —
  only the settings flag needs to flip for Coolio Board to stop using the
  permission.

That's the entire root surface. No system partition is remounted, no file
outside Coolio Board's own app-private storage is written, and no other
app or system service is modified.

## Why this usually reports "Refused" even with real root

`CAPTURE_AUDIO_OUTPUT` is declared `protectionLevel="signature|privileged"`
in AOSP. The `pm grant` shell command is explicitly restricted to runtime
("dangerous") permissions — Android's package manager rejects grant
requests for signature-level permissions regardless of the caller's UID,
including root, with an error like `Permission ... is not a changeable
permission type`. Root lets you *run* the `pm grant` command; it does not
by itself change what that command is allowed to do.

The only way to actually hold this permission as a non-platform app is to
be installed as a privileged system app with a matching entry in the
device's `privapp-permissions` allowlist XML — which requires remounting
`/system` read-write, pushing the APK there, and rebooting. That's a much
larger, harder-to-cleanly-reverse change than "grant one permission," so
this project does not automate it. If you want to pursue that path
yourself, understand you're taking on a manual, device/ROM-specific system
modification, separate from anything this app does for you.

## Compatibility notes on SukiSU Nova / root tooling in general

This project did not verify SukiSU Nova's (or any specific kernel exploit's)
compatibility with a particular Quest 3/3S/2 firmware version, because
doing so would have meant evaluating and effectively endorsing exploit
tooling as part of building this app — which, as above, this project
doesn't do. If you're evaluating root tools for your headset yourself:
check the tool's own compatibility notes against your exact Horizon OS
build number, understand that Meta ships OTA updates that can patch the
underlying vulnerability (and may detect root and restrict functionality
or access), and keep a recovery plan in case something goes wrong. None of
that evaluation work was a prerequisite for anything Coolio Board itself
does, since Coolio Board only ever checks for `su` after the fact.

## Rollback summary

| Action | How |
|---|---|
| Turn shared-audio attempt off (keep root) | Settings → Shared audio → Local only |
| Fully undo the one permission-grant attempt | Settings → "Disable & undo changes" |
| Remove all trace from this app | Uninstall Coolio Board, or clear its app storage |
| Un-root the headset itself | Outside this app's scope — use your root manager's own uninstall/restore path |
