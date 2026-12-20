# Smart AgroCare AI

An offline Android app for farmers. Take a photo of a crop leaf, see the disease name, and get advice in Hindi or English. The app needs no internet.

Package: `com.smartagrocare.ai` · minSdk 26 (Android 8.0) · targetSdk 35 · version 1.0

## What the app does

1. **Language picker** (first launch): 11 Indian languages, each in its own script. Hindi is first. The choice is saved.
2. **Scan tab**: camera preview with a leaf guide frame, torch button, gallery button, big capture button. Add soil data (pH, N, P, K, moisture) with the "मिट्टी डेटा जोड़ें" button.
3. **Result screen**: photo, top 3 matches with confidence, disease name in the chosen language and in English, confidence badge (Good / Medium / Low), soil chips. Every scan is saved.
4. **Advisory tab**: four sections — समस्या / Problem, तुरंत उपाय / Immediate action, रोकथाम / Prevention, चेतावनी / Warning. Soil values are used in the text. Listen button (Android TextToSpeech, English fallback). Question chips. Saved in Room.
5. **जानकारी (Knowledge)**: search crops, diseases and government schemes in Hindi or English, with category chips and expandable detail cards. Works without any AI model.
6. **History tab**: saved scans with thumbnail, date, confidence. Tap a scan for the detail screen.
7. **Scan detail**: photo, advisory, soil data, timestamp, truncated SHA-256 hash with copy button, PDF export, share PDF, delete with confirm.
8. **Settings**: language (11), font size S/M/L/XL (applies at once), model tier (Auto/Light/Full), storage info, toggles (pest detection, TTS autoplay, save location, demo mode), About.

## Offline and permissions

The manifest has **no INTERNET permission**. The app makes no network calls.

| Permission | Why |
|---|---|
| CAMERA | Take the leaf photo |
| BLUETOOTH_SCAN, BLUETOOTH_CONNECT | Reserved for future soil sensor (not used yet) |
| ACCESS_FINE_LOCATION (maxSdk 30) | Reserved for future Bluetooth sensor (not used yet) |
| POST_NOTIFICATIONS | Reserved for future reminders (not used yet) |

## AI model (optional)

The app runs in **demo mode** when no model file is in `app/src/main/assets/mobilenetv3_int8.tflite`.

- Model file: `app/src/main/assets/mobilenetv3_int8.tflite` (int8, 3–6 MB, PlantVillage, 38 classes).
- Labels: `app/src/main/assets/labels.txt` (same order as the model).
- Name mapping: `app/src/main/assets/diseases.json` (label → crop, disease, Hindi names).
- Input: any size; the app center-crops, resizes to the model input size, and sends RGB float values in [0,1].
- LiteRT runs on the CPU with 2 threads. No LLM is bundled; the template advisory is the offline fallback.

Demo mode uses `StubDetector`, shows a "डेमो मोड" chip, and is safe to demo.

## Build

Tools used on this PC: JDK 21, Gradle 8.13, Android SDK platform 35, build-tools 35.0.0. (The plan asked for AGP 9.x, compileSdk 36, JDK 17; this build uses AGP 8.7.3 + compileSdk 35 so it can run on this PC.)

```bash
cd smart-agrocare-ai
export JAVA_HOME="$(cygpath -w "$HOME/tools/jdk21")"
export ANDROID_HOME="$(cygpath -w "$HOME/android-sdk")"

# Debug APK (emulator + phone: arm64-v8a, x86_64)
"$HOME/tools/gradle-8.13/bin/gradle" --no-daemon assembleDebug

# Release APK  •  installed and tested on the emulator (arm64 + x86_64)
"$HOME/tools/gradle-8.13/bin/gradle" --no-daemon assembleRelease

# Release APK for phones only (arm64-v8a)  •  submission file
"$HOME/tools/gradle-8.13/bin/gradle" --no-daemon assembleRelease -ParmOnly=true
```

| APK | Path | Size |
|---|---|---|
| Phone release (arm64-v8a only) | `app/build/outputs/apk/release/app-release.apk` (also `SmartAgroCareAI-v1.0-release-arm64.apk`) | about 6.5 MB |
| Emulator test release | `SmartAgroCareAI-v1.0-release-universal.apk` | about 12.6 MB |
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | about 20 MB |

The release APK is signed with the Android debug keystore. Use your own keystore before publishing to Play Store.

Install on a phone: copy `SmartAgroCareAI-v1.0-release-arm64.apk` to the phone, open it, allow "Install unknown apps", and install.

Check the APK:

```bash
"$HOME/android-sdk/build-tools/35.0.0/aapt.exe" dump permissions app/build/outputs/apk/release/app-release.apk
# No android.permission.INTERNET
"$HOME/android-sdk/build-tools/35.0.0/aapt.exe" dump badging app/build/outputs/apk/release/app-release.apk | grep native-code
# native-code: 'arm64-v8a'
```

## Project layout

```
smart-agrocare-ai/
├── app/src/main/java/com/smartagrocare/ai/
│   ├── MainActivity.kt            app entry, language + font scale
│   ├── data/AppPrefs.kt           DataStore settings
│   ├── data/ScanRepository.kt     Room + photo, thumbnail, SHA-256
│   ├── data/db/                   entities, DAOs, AppDatabase
│   ├── engine/Detector.kt         Litert + Stub detector, DiseaseLibrary
│   ├── engine/ImagePreprocessor.kt EXIF rotate, center-crop, resize, float buffer
│   ├── engine/AdvisoryEngine.kt   four-section advisory, question chips
│   ├── engine/KnowledgeBase.kt    offline search (crops, diseases, schemes)
│   ├── engine/PdfExporter.kt      PDF report
│   ├── engine/SensorClients.kt    BLE/USB sensor interfaces (stubs)
│   └── ui/                        screens (Scan, Result, Advisory, Knowledge,
│                                  History, Detail, Settings), theme, TTS
├── app/src/main/assets/           labels.txt, diseases.json, advisories.json, knowledge.json
├── app/src/main/res/              strings.xml (English), values-hi/strings.xml (Hindi)
├── docs/screens/                  emulator screenshots (modules 1–8 + final pass)
├── SmartAgroCareAI-v1.0-release-arm64.apk
├── SmartAgroCareAI-v1.0-release-universal.apk
├── README.md
└── CREDITS.md
```

## Final pass results (emulator: Android 11 / API 30, 320x640)

| Check | Result |
|---|---|
| `assembleDebug` | Pass |
| `assembleRelease` with R8 | Pass |
| Release APK installed and ran on the emulator | Pass |
| Release APK arm64-v8a only (`-ParmOnly=true`) | Pass (6.5 MB) |
| No INTERNET permission in release APK | Pass |
| Airplane mode ON → scan → result → advisory → history | Pass |
| Dark mode: scan, settings, history | Readable |
| Font size XL | No clipped text (bottom tab labels fixed) |
| SHA-256, PDF export, share sheet, delete with confirm | Pass |
| Language switch + restart keeps language | Pass |
| Room data survives restart | Pass |

## Known limits

- No real `.tflite` model was in the build, so detection ran in demo mode only. `TfLiteDetector` was compiled but not run with a model.
- The emulator image has no text-to-speech voice. The Listen button is disabled there and shows a message. TTS code was not heard on a real phone.
- Toggles "Pest detection" and "Save location" save the setting, but no pest model or GPS saving is built yet.
- The medicine content and doses must be checked by a KVK/ICAR agriculture officer before real use. The advisory is for information only.
- Not tested: API 26 emulator (minSdk proof), rotating the screen, release APK on a real phone, list of last 3 languages in the language dialog (needs scroll).
