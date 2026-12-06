# Crib Sonar

An experimental Android app that measures a sleeping baby's breathing using only the phone's own speaker and microphones. The phone plays inaudible 18–21 kHz chirps and measures chest movement from the echoes.

> **Not a medical device and not a safety alarm.** It has not been validated against a reference measurement. Do not use it in place of safe-sleep practices or a purpose-built monitor. Nothing goes inside the crib: place the phone outside it, with the charging cable out of the baby's reach.

## How it works

1. **Send.** The speaker plays a repeating linear chirp, 18 → 21 kHz over 2048 samples (43 ms at 48 kHz). At that length an echo from up to about 7.3 m returns before the next chirp, so far-away reflections don't fold back into the near distances.
2. **Receive and sort by distance.** Each recorded 43 ms frame is matched against the transmitted chirp in the 18–21 kHz band. That gives an echo profile over distance, measured relative to the direct speaker-to-microphone path: about 0.36 cm per sample, about 5.7 cm resolution (set by the 3 kHz sweep). Pairs of frames are averaged, giving about 11.7 profiles per second.
3. **Find the chest.** Every 2 s, over the last 30 s: subtract the static echo, then for each distance measure how strong a 15–80 /min rhythm is. The chest is taken to be the distance between 15 and 70 cm with the strongest rhythm.
4. **Measure movement.** Track the echo phase at that distance. One wavelength is about 1.76 cm, so phase resolves sub-millimetre chest movement. Slow drift (about 3 s) is removed and the result lightly smoothed.
5. **Count breaths.** Two independent rates:
   - **breath count:** peaks in the movement waveform, rate = 60 / median gap
   - **30 s rhythm:** the strongest rhythm at the chest distance
6. **Guardrails.**
   - **No breathing signal:** movement σ below 0.01 mm or signal below −80 dB. That separates an empty crib (σ about 0.002 mm) from a sleeping baby (σ ≥ 0.04 mm).
   - **Steady:** a clear rhythm (spectral peak at least 10× the median) that agrees with the breath count within 25%.
   - **Irregular or moving:** anything else. The rate is then shown as approximate or as a range.
7. **Two microphones.** The app records in stereo and analyses each microphone separately. It uses the most trustworthy one, and averages the two when their waveforms correlate (|r| ≥ 0.5). By default only the right speaker channel plays, which on the test phone is the bottom speaker, because with both speakers playing each microphone hears two copies of every echo.

## Status and findings so far (POCO X6 Pro, Android 16)

- **Works:** an empty crib is cleanly told apart from a baby (0 of 9 vs 38 of 38 windows); presence and distance tracking; an adult breath hold shows up within one 4 s window.
- **Open:**
  - **Absolute rate accuracy on the baby is not validated.** Readings mostly fall between about 22 and 33 /min, which is low for a newborn (normal is about 30–60). The windows flagged as steady read lower than the rest, which suggests the rhythm method sometimes locks onto half the true rate.
  - **A hand count (breaths counted by eye over 60 s, compared against the recording) is the next required check.**
- **The two microphones only partly agree** (median waveform correlation about 0.5). Single-speaker playback helped (steady windows 47–61% → 81–94% on a short test), but this hasn't been replicated.

## Build

No Android Studio needed. Requirements: a JDK 17, Android build-tools (`aapt2`, `d8`, `zipalign`, `apksigner`) and `android.jar` (API 34). `build.sh` expects them under `$HOME/tools/` (`jdk/`, `android-14/` for build-tools r34, `android-34/` for the platform); adjust the paths at the top of the script if yours differ.

```bash
./build.sh                      # -> out/cribsonar.apk (generates a local debug keystore on first run)
adb install -r out/cribsonar.apk
```

## Use

- Tap **Start measuring**. The app asks for microphone and notification permission. Recording runs as a foreground service, so it keeps going with the screen off.
- **Watch from another device on the same Wi-Fi:** the app serves a live dashboard at the link shown on screen (`http://<phone-ip>:8080/?k=<code>`). The code is random, generated once per install, and stays the same across sessions.
- **Start remotely over adb:**
  ```bash
  adb shell am start -n dev.cribsonar/.MainActivity --ez autostart true --es speaker right   # speaker: right | left | both
  ```
- The raw recording of each session (16-bit little-endian PCM, 48 kHz, stereo interleaved when two microphones are in use) is saved at:
  `/sdcard/Android/data/dev.cribsonar/files/cribsonar_<timestamp>[_stereo][_spk<side>].pcm`

## Repository layout

| Path | What |
|---|---|
| `src/dev/cribsonar/` | The app: `SonarEngine` (DSP and states), `SonarService` (foreground service), `WebServer` (LAN dashboard), `MainActivity` (UI) |
| `assets/index.html` | Dashboard served by the phone |
| `hosttest/` | Runs the app's own engine on this computer against saved recordings, for calibration and diagnostics |
| `research/phone-recorders/` | Earlier `app_process` recorders run over adb (tone sweep, short and long chirps, metronome cues) |
| `research/host-analysis/` | Earlier analysis tools (distance profiles, breathing extraction, live analysis) |
| `research/scripts/` | adb launch, live mirroring and monitoring scripts used during the experiments |
| `research/dashboard/` | Laptop dashboard and the Claude artifact dashboard used before the app existed |
