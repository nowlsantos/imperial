# Imperial — Aris AI Luxury Concierge (Kotlin Multiplatform)

**Imperial** is a **Kotlin Multiplatform (Android + iOS)** Compose Multiplatform application powering **Aris**, a real-time voice and touch digital concierge built for luxury hotel guest suites (The Peninsula London experience).

It combines a shared Compose Multiplatform UI, bidirectional real-time audio streaming via the **Gemini Live WebSocket API**, metadata-driven hotel directory navigation (`master_tree.json`), interactive multi-zone room controls, media hub remotes, and in-room dining/service ordering—all sharing a single codebase across Android and iOS.

---

## Key Features

- **Real-Time Voice Concierge (Aris)**
  - Bidirectional PCM audio streaming over Ktor WebSockets (`KtorGeminiLiveClient` / `GeminiLiveProtocol` / `GeminiLiveManager`).
  - **16 kHz PCM16 Mono** microphone capture (`AudioCaptureEngine`) and **24 kHz PCM16 Mono** response playback (`AudioPlaybackEngine`).
  - **22 Gemini Function Calling Tools** (`GeminiToolDeclarations`) for hands-free navigation, room control, media playback, housekeeping, valet, spa/dining/Pen Academy bookings, PenChat messaging, theme switching, and standby control.
  - Sequential mic turn-taking, standby mode, and hardware Bluetooth summon support on Android (`KEYCODE_MEDIA_PLAY_PAUSE` / `KEYCODE_HEADSETHOOK`).
- **Luxury Suite Dashboard & Metadata-Driven Navigation**
  - Dynamic hierarchical tree powered by `master_tree.json` (`NodeNavigationEngine` + `NavigationAliasRegistry` + diacritic normalization).
  - Supports `RIBBON_HUB`, `CATEGORY_GRID`, `CHOICE_LIST`, `DETAIL_VIEW`, `SELECTION_VIEW`, `ORDER_SUMMARY`, `ROOM_CONTROLS`, and `MEDIA_HUB` templates.
  - Local London analog/digital clock, 15-minute cached Open-Meteo live weather widget, Peninsula gallery, and top-bar modals (Messages/PenChat, Languages, My Orders, Theme toggle).
- **Multi-Zone Smart Room Controls**
  - Zone switching across **Bedroom**, **Living Room**, and **Sitting Room** (`RoomControlDashboard` & `RoomControlSyncEngine`).
  - Interactive 270° climate thermostat (`°C` / `°F`), rotary fan speed dial (`OFF`–`MAX`), lighting dimmer slider, dual-handle curtain slider, master light switches, and zone mood presets.
- **In-Room Media Hub**
  - Dedicated controllers for **TV**, **Radio**, and **Movies** with channel/station/title selection and playback state tracking.
- **In-Room Dining & Concierge Ordering**
  - Multi-group radio, checkbox, and counter configurators with required-field validation, itemized order summary, and active order tracking/cancellation.

---

## Architecture & Tech Stack

| Layer | Technology / Details |
| :--- | :--- |
| **Targets** | Android (`minSdk 29`, `compileSdk 37`, `targetSdk 37`) & iOS (`iosArm64`, `iosSimulatorArm64`) |
| **Language** | Kotlin `2.4.21` |
| **Build System** | Gradle `9.8.1`, Android Gradle Plugin `9.5.3` (`com.android.kotlin.multiplatform.library`) |
| **UI** | Compose Multiplatform `1.12.2`, Material 3 `1.9.0`, Compose Resources (`com.nowlsantos.imperial.resources.Res`) |
| **State Management** | Strict MVVM + Unidirectional Data Flow (`ConciergeViewModel`, `ConciergeUiState`, `ConciergeUiEvent`, `GeminiLiveActionCoordinator`) |
| **DI** | Koin `4.2.2` (`AppModule.kt` + `expect`/`actual` `platformModule()`) |
| **Networking & JSON** | Ktor Client `3.5.2` (`OkHttp` on Android, `Darwin` on iOS), `kotlinx-serialization-json` `1.11.0`, `kotlinx-coroutines` `1.11.0` |
| **Native Audio** | Android `AudioRecord` (with AEC/NS) & `AudioTrack`; iOS `AVAudioEngine`, `AVAudioConverter`, & `AVAudioPlayerNode` |

---

## Project Structure

```text
imperial/
├── composeApp/                                 # Shared KMP UI, domain, speech, & platform actuals
│   └── src/
│       ├── commonMain/
│       │   ├── composeResources/
│       │   │   ├── drawable/                   # 296 bundled drawables & icons
│       │   │   ├── files/master_tree.json      # Shared concierge navigation & service tree
│       │   │   ├── font/                       # SF Pro typography (.otf)
│       │   │   └── values/strings.xml          # Shared localized strings
│       │   └── kotlin/com/nowlsantos/
│       │       ├── common/Models.kt            # @Serializable DTOs & UI template constants
│       │       └── imperial/
│       │           ├── ConciergeApp.kt         # Shared root Composable entry point
│       │           ├── data/remote/            # KtorGeminiTextClient
│       │           ├── di/                     # initKoin(), appModule, expect platformModule()
│       │           ├── domain/                 # ActionIntentProcessor, NodeNavigationEngine, BrainConnectionWatchdog, ToolCallDispatcher
│       │           ├── hardware/               # expect AudioCaptureEngine & AudioPlaybackEngine
│       │           ├── platform/               # expect PlatformPrimitives & PlatformShadow
│       │           ├── presentation/           # ConciergeViewModel, ConciergeUiState, ConciergeUiEvent, GeminiLiveActionCoordinator
│       │           ├── repository/             # ConciergeRepository
│       │           ├── speech/                 # GeminiLiveManager, GeminiLiveProtocol, KtorGeminiLiveClient, Aris prompt & tools
│       │           ├── ui/                     # ConciergeScreen, Room/Media/Selection/Modal components, Theme/Type/Color
│       │           └── utils/                  # Logger, IconUtils, ImageLoader, OrderUtils, NavigationAliasRegistry
│       ├── androidMain/kotlin/com/nowlsantos/imperial/
│       ├── iosMain/kotlin/com/nowlsantos/imperial/
│       │   └── MainViewController.kt           # iOS UIViewController bridge (initKoin + ConciergeApp)
│       ├── commonTest/kotlin/com/nowlsantos/imperial/
│       └── androidHostTest/kotlin/com/nowlsantos/imperial/
├── androidApp/                                 # Android application module
│   └── src/main/
│       ├── AndroidManifest.xml                 # RECORD_AUDIO, INTERNET, landscape activity
│       ├── assets/master_tree.json             # Must stay synced with composeResources/files/master_tree.json
│       ├── res/                                # Launcher icons, splash screen & Theme.Imperial
│       └── kotlin/com/nowlsantos/imperial/
│           ├── ImperialApplication.kt
│           └── MainActivity.kt                 # Edge-to-edge immersive mode, stationary charging wake lock, audio permission
├── iosApp/                                     # Xcode iOS wrapper
│   └── iosApp/
│       ├── ContentView.swift
│       ├── iOSApp.swift
│       └── Info.plist                          # NSMicrophoneUsageDescription, landscape orientations
├── gradle/libs.versions.toml                   # Centralized dependency catalog
└── AGENTS.md                                   # AI & engineering standards constitution
```

---

## Getting Started

### 1. Prerequisites
- **Android Studio** (supporting AGP `9.5.3` / Kotlin `2.4.21`) and **JDK 17+**
- **Android SDK** with API Level 37 installed (`minSdk 29`)
- **macOS + Xcode** (required only for compiling and running the iOS app / `iosSimulatorArm64Test`)

### 2. Configure Gemini API Key
Add your Gemini API key to `local.properties` at the project root (excluded from Git via `.gitignore`):

```properties
GEMINI_API_KEY=your_gemini_api_key_here
```

At build time, the `generateAppConfig` Gradle task in `composeApp/build.gradle.kts` generates `com.nowlsantos.imperial.AppConfig.GEMINI_API_KEY` into `commonMain`.

### 3. Build & Run

#### Android (Windows / macOS / Linux)
```powershell
# Assemble debug APK
.\gradlew.bat :androidApp:assembleDebug

# Verify shared commonMain metadata compilation
.\gradlew.bat :composeApp:compileCommonMainKotlinMetadata
```

Or select the **`androidApp`** run configuration in Android Studio and deploy to a device or emulator.

#### iOS (macOS only)
Open `iosApp/iosApp.xcodeproj` in Xcode on macOS (or launch the `iosApp` configuration from Android Studio on macOS) and run on an iOS simulator or physical device.

---

## Testing

```powershell
# Run all shared commonTest and MockK-backed androidHostTest unit tests
.\gradlew.bat :composeApp:testAndroidHostTest
```

On macOS, you can also run iOS simulator tests:
```bash
./gradlew :composeApp:iosSimulatorArm64Test
```

Test suites currently cover:
- `TreeSearchTest` — `NodeNavigationEngine` fuzzy search, diacritics, and alias resolution
- `GeminiLiveProtocolTest` — WebSocket setup payloads, tool responses, and server event parsing
- `GeminiToolHandlersTest` — ViewModel/Coordinator handling for navigation, room control, media, dining orders, and standby
- `GeminiLiveManagerTest` — WebSocket session lifecycle, state transitions, and tool dispatch round-trips
- `IconUtilsTest`, `PeninsulaDashboardHubTest`, `ConciergeScreenStateTest` — Resource mapping and UI state logic

---

## Important Conventions

- **Keep `master_tree.json` in sync:** Whenever updating service menus or directory nodes, keep both `composeApp/src/commonMain/composeResources/files/master_tree.json` and `androidApp/src/main/assets/master_tree.json` identical.
- **No platform imports in `commonMain`:** Keep `composeApp/src/commonMain` free of `android.*`, `java.*`, and Apple `platform.*` imports; place platform behavior behind `expect`/`actual` contracts in `platform/` or `hardware/`.
- See [AGENTS.md](AGENTS.md) for the full set of engineering rules and architectural invariants.
