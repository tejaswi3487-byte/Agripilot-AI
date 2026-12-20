# CREDITS

## Team

- **Tejaswi** — Database design and data.
- **Asha Jyothi** — Frontend and UI design.
- **Hashini** — Backend and AI integration.
- **Himathanaya** — Testing and documentation.

## Data and content

- **PlantVillage dataset** — 38 crop disease classes used for `labels.txt` and `diseases.json`.
  Mohanty, Hughes, Salathé (2016). License: CC BY-SA 3.0.
  No PlantVillage images are bundled in the APK.
- **Disease names, symptom lines, advisory text** (`diseases.json`, `advisories.json`) — written for this project, based on the starter format in the hackathon plan. Chemical lines say "confirm dose with KVK"; verify all agronomy content with a KVK/ICAR officer before real use.
- **Crop and government scheme notes** (`knowledge.json`) — short general notes written for this project. Scheme rules, amounts and eligibility change; users are told to ask their CSC, bank or agriculture office.
- **App logo / launcher icon** — own vector drawing (green leaf), no third-party art.
- **Fonts** — system fonts only (Roboto + Noto fallback on the phone). No font files are bundled.

## Software libraries

| Library | Use | License |
|---|---|---|
| Kotlin | Language | Apache 2.0 |
| Jetpack Compose (BOM 2024.09.03), Material 3, material-icons-extended | UI | Apache 2.0 |
| AndroidX Activity, Navigation, Lifecycle | App structure | Apache 2.0 |
| AndroidX DataStore Preferences 1.1.1 | Settings storage | Apache 2.0 |
| AndroidX Room 2.6.1 (with KSP) | Local database | Apache 2.0 |
| AndroidX CameraX 1.3.4 (core, camera2, lifecycle, view) | Camera preview and capture | Apache 2.0 |
| AndroidX ExifInterface 1.3.7 | Photo rotation | Apache 2.0 |
| LiteRT 1.4.1 (com.google.ai.edge.litert) | On-device inference | Apache 2.0 |
| Kotlin Coroutines | Background work | Apache 2.0 |
| Android SDK (PdfDocument, TextToSpeech, FileProvider, AlertDialog, Photo Picker) | System features | Android SDK license |

No Firebase, no Google Play Services, no cloud API, and no network library are used.
No large language model (GGUF) is bundled. The `LlamaEngine` class is a skeleton only.

## Build tools

- Android Gradle Plugin 8.7.3 — Apache 2.0
- Gradle 8.13 — Apache 2.0
- KSP 2.0.21-1.0.28 — Apache 2.0
- JDK 21 — GPL v2 with Classpath Exception

## Disclaimer

Smart AgroCare AI gives advisory information only. For chemical names, doses and waiting periods, ask a KVK / ICAR agriculture officer or an agriculture extension officer.
