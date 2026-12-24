# Changelog

## v1.1.0 — 2026-12-24

- Rebuilt the UI in Jetpack Compose, in the MK Prime Studio family look (paper background, clay accent).
- Waveform now shows the whole file, with the part you are keeping drawn in the accent and the rest faded.
- One range slider moves both ends, with the start and end times under it and "Keeping x of y" in words.
- Save writes a 16-bit WAV, the format every player opens.
- 7 JVM tests cover reading, slicing and writing WAV; a Robolectric test renders the screen for the screenshots below.

## v1.0.0 — 2026-12-17

- First release: open a WAV, drag the start and end, save the trimmed file. No internet permission.
