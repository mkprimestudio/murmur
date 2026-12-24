# Murmur

Trim a WAV file down to the part you want, on the phone, without uploading it anywhere. Open the file, drag the two ends of the waveform, save.

**[العربية ↓](#العربية)**

![Murmur trim screen](docs/screenshot-1.png)

## What it does

- Reads PCM WAV files: 8, 16, 24 and 32-bit, 32-bit float, and the WAVE_FORMAT_EXTENSIBLE wrapper around them.
- Draws the waveform, with the part you are keeping in colour and the rest faded out.
- One range slider for both ends, with start and end times and the kept length spelled out.
- Saves a 16-bit WAV — the format every player opens — and nothing else is written to the file.
- No `INTERNET` permission, no account, no analytics.

## Install

1. Download `murmur-1.1.0.apk` from the [latest release](https://github.com/mkprimestudio/murmur/releases/latest).
2. Open it on the phone (Android 7.0 / API 24 or newer) and allow installing from this source when Android asks.
3. Pick a WAV, move the ends, save.

The APK is signed with the MK Prime Studio release key, so it installs over the previous version.

## Build from source

```bash
git clone https://github.com/mkprimestudio/murmur.git
cd murmur
gradle assembleDebug   # Gradle 8.7 + JDK 17
```

Kotlin + Jetpack Compose (Material 3). The WAV reader and writer are plain Java in `app/src/main/java/app/murmur/WavFile.java`, covered by JVM tests (`gradle test`).

## Changelog

See [CHANGELOG.md](CHANGELOG.md).

## License

MIT © Mohamed Kamal

---

## العربية

# Murmur — قص ملفات WAV

قصّ ملف WAV على الجزء اللي عايزه، على الموبايل، من غير ما ترفعه لأي مكان. افتح الملف، حرّك طرفي الموجة، واحفظ.

**المميزات**

- بيقرا ملفات WAV من نوع PCM: 8 و16 و24 و32 بت، و32 بت float، وملفات WAVE_FORMAT_EXTENSIBLE.
- بيرسم الموجة كلها، والجزء اللي هتحتفظ بيه بلون والباقي باهت.
- سلايدر واحد بيحرّك الطرفين، وتحته وقت البداية والنهاية وطول المقطع بكلام واضح.
- بيحفظ WAV 16 بت — الصيغة اللي كل مشغّل بيفتحها.
- مفيش صلاحية `INTERNET`، ولا حساب، ولا تحليلات.

**التثبيت**

1. نزّل `murmur-1.1.0.apk` من [آخر إصدار](https://github.com/mkprimestudio/murmur/releases/latest).
2. افتحه على أندرويد 7.0 (API 24) أو أحدث، واسمح بالتثبيت من المصدر.
3. اختار ملف WAV، حرّك الأطراف، واحفظ.

**البناء من المصدر:** `gradle assembleDebug` (Gradle 8.7 + JDK 17). قارئ وكاتب الـWAV في `WavFile.java` ومغطى باختبارات.

**الترخيص:** MIT © محمد كمال
