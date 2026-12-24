# Testing checklist

This project was built without access to a physical Quest headset. Every
item below needs to actually be run on-device and reported; none of it is
claimed as done just because the code was written and reviewed.

## Part 1 — Core soundboard (local functionality)

Run these in order on the real headset, after installing the debug APK
(see README → Installing the APK):

- [ ] Import one `.mp3` file via the top-bar Import button → a button with
      the file's name appears.
- [ ] Import one `.wav` file the same way → a button appears.
- [ ] Import a non-audio file (e.g. a renamed `.txt`) → a clear
      "not a readable MP3 or WAV file" message appears, no button is
      created, and the app doesn't crash.
- [ ] Press a sound button → it plays through the headset speakers and the
      button shows its "Playing" state.
- [ ] Press the same button again while it's playing → it restarts from
      the beginning rather than stacking a second copy.
- [ ] With the overlap toggle ON (Settings), start two different sounds at
      once → both audibly play together.
- [ ] With the overlap toggle OFF, start sound A then sound B → A stops
      when B starts.
- [ ] Press **Stop all** while multiple sounds are playing → all stop
      immediately and no button shows "Playing" afterward.
- [ ] Long-press (or tap the corner icon on) a sound → options dialog opens;
      rename it → the button's label updates and the name persists.
- [ ] Try renaming two different sounds to the same name → the second
      rename is rejected with an error instead of silently duplicating.
- [ ] Adjust a sound's own volume slider in its options dialog while it is
      mid-playback → the volume audibly changes live.
- [ ] Adjust the master volume slider in Settings while a sound plays →
      the volume audibly changes live.
- [ ] Delete a sound → its button disappears and a second launch of the
      app doesn't show it again.
- [ ] Type into the search field → only matching buttons remain visible;
      clearing the field restores the full grid.
- [ ] Use the Sort button to try all four sort orders → the grid order
      changes correctly for each.
- [ ] **Restart the app** (force-stop or just relaunch) → every previously
      imported sound, its name, and its volume are still there.
- [ ] **Restart the headset** → same check as above, after a full reboot.
- [ ] Speak into the microphone (e.g. in a voice recorder app or any voice
      chat) while a Coolio Board sound is playing → your own speech is
      still audible/recorded normally; the sound doesn't block or mute it.

## Part 2 — Shared voice-chat playback (report separately, see below)

This is the part that genuinely cannot be verified without a second human
in the loop. Do not mark this as "working" based on local playback alone —
hearing the sound yourself through your own headset is not evidence that
anyone else heard it.

1. Join a voice chat with a second player in a specific game or app.
2. In Coolio Board, enable the experimental Root Audio Bridge if you intend
   to test that path (Settings → Shared audio — requires your headset to
   already be rooted by your own chosen tool; see `docs/ROOT.md`).
3. Settings → **Run two-player shared-audio test**. Play the test tone.
4. Ask the other player, by voice, whether they heard a two-tone chirp.
   Don't lead the question.
5. Answer honestly in the dialog (**"They heard it"** / **"They did not
   hear it"**) and name the game/app you tested.

### Report template

Fill this in and attach it to wherever this project tracks test results
(issue, PR description, etc.) — copy one block per test run:

```
Game/app tested:
Headset model: (Quest 2 / Quest 3 / Quest 3S)
Horizon OS version:
Root manager in use (if any):
Root Audio Bridge: enabled / not enabled
Permission grant result shown by the app: Granted / Refused (platform) / Not available
Remote-submix probe: present / absent (shown in Settings detail text)
Local playback: PASS / FAIL
Second player actually heard the sound: YES / NO
Notes:
```

A "YES" here means exactly one specific game, on one specific headset and
OS version, with one specific root setup — it is not evidence the feature
works generally, and the app's own UI says as much next to the result.

## What "done" looks like for this feature

Shared audio should be considered **unverified** until at least one of
these report blocks exists with "Second player actually heard the sound:
YES." Until then, every claim in this repository about shared audio is a
description of the mechanism that was built and what it's expected to do
— not a confirmation that it does it.
