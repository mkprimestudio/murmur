# Murmur

**Cut a WAV file down on your phone, without sending it anywhere.**

![Murmur](screenshot.png)

Murmur opens a `.wav` recording, shows its waveform, and saves only the part you keep. Voice memos, screen recordings, samples — trimmed on the device, in memory, with no upload, no account and no `INTERNET` permission.

## Who it is for

- You recorded something on the phone and only need the useful thirty seconds of it.
- A meeting, a note to self, a riff, a sound effect — and you want the cut without installing a full audio suite.
- You would rather not hand the recording to a website that "processes audio in the cloud".

## Install

1. Download `murmur-1.0.0.apk` from the [Releases page](../../releases).
2. Open it on the phone and allow installing from that source when Android asks.
3. Install, open, tap **Open** and pick a `.wav`.

Requires Android 7.0 (API 24) or newer. Signed APK, so later versions install over this one.

## What it does

- **Reads** WAV files: PCM 8/16/24/32-bit, 32-bit float, mono or multi-channel, including `WAVE_FORMAT_EXTENSIBLE` headers and files with extra chunks (`LIST` and friends) before the audio data.
- **Shows** the waveform as a min/max envelope, with the kept range highlighted and the dropped range greyed out.
- **Trims** with a start and end handle, snapped to the exact frame; **Keep all** resets the selection.
- **Saves** the cut as 16-bit PCM WAV at the original sample rate and channel count, through the system save dialog.
- **Limits, on purpose:** files up to 32 MB, because the whole file is held in memory.

## Privacy

- No `INTERNET` permission in the manifest.
- No analytics, no crash reporting, no third-party libraries.
- `android:allowBackup="false"`.
- The audio is read through the system file picker, trimmed in memory, and written only to the file you choose.

## Not in 1.0.0 (honestly)

- **WAV only.** MP3, M4A/AAC, OGG and FLAC are not decoded yet — Murmur tells you so instead of failing silently. (Voice memos recorded as `.m4a` need converting first.)
- No playback preview of the selection.
- No fade in/out, no gain, no normalisation, no multi-cut editing.
- No waveform zoom: the whole file is always in view.

## Build it yourself

Requirements: JDK 17, Android SDK with `build-tools;34.0.0` and `platforms;android-34`.

```bash
./build.sh                                                                 # unsigned
KS=/path/to/key.jks ALIAS=alias KS_PASS_FILE=/path/to/password ./build.sh  # signed
```

No Gradle, no AndroidX, no dependency downloads: `aapt2` → `javac` → `d8` → `zipalign` → `apksigner`.

### Tests

The WAV reader, slicer and writer are plain Java (`src/app/murmur/WavFile.java`), tested on a desktop JVM — 28 checks covering headers, 8/16/24-bit and float samples, clipping, interleaving, slicing edges, round trips, extra chunks, and rejecting what is not a WAV:

```bash
javac -d out src/app/murmur/WavFile.java tests/WavFileTest.java
java -cp out WavFileTest
```

The screen is tested with Robolectric, which starts the real activity, loads a synthetic clip and renders the view tree with Android's graphics stack:

```bash
cd uitest && gradle test
```

## What was and was not tested

- **Tested:** 28 JVM checks on the audio pipeline; Robolectric starts the activity, loads a clip and renders the screen (the screenshot above is that render, not a mockup).
- **Checked statically:** manifest (`app.murmur`, versionCode 1, minSdk 24, targetSdk 34, no permissions), launcher activity, signature (v2 + v3 via `apksigner verify`).
- **Not tested:** opening and saving real files on a physical device — the build machine has no emulator. If a file misbehaves, open an issue with the file's format details.

## License

MIT — see [LICENSE](LICENSE).
