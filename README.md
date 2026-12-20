# Sahaya (V1 — Sprint 1)

100% offline-first, senior-friendly Kotlin + Jetpack Compose Android app implementing the **Widget → Confirmation Card → Call** flow.

## V1 Guardrails
- No cloud APIs, Gemini SDK, Retrofit/OkHttp, or `INTERNET` permission
- No Accessibility Services, `SYSTEM_ALERT_WINDOW`, or always-on wake word
- High-contrast theme (`#0F3D3E` dark teal background, `#F4F7F7` light tiles, `56dp+` buttons, `20sp+` text)

## Project Configuration
- **Package / Namespace:** `com.example.sahaya`
- **Gradle / AGP:** Gradle `9.1.0`, AGP `9.0.0` (built-in Kotlin)
- **Kotlin / Compose Compiler:** `2.2.10` (`org.jetbrains.kotlin.plugin.compose`)
- **KSP:** `2.3.6` (compatible with AGP 9.0 built-in Kotlin)
- **Jetpack Compose BOM:** `2025.12.00` (Material 3)
- **Room:** `2.8.5` (`room-runtime`, `room-ktx`, `room-compiler`)
- **Jetpack Glance:** `1.1.1` (`glance-appwidget`, `glance-material3`)
- **DataStore Preferences:** `1.2.0`
- **SDK / Java:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, Java `17`

## Sprint 1 Architecture
- **Data Layer (`com.example.sahaya.data`):** `TrustedContact` entity, `TrustedContactDao`, `SahayaDatabase` singleton, `NicknamesCodec`, and `SahayaPreferences` (DataStore Preferences for language & safe-dial mode).
- **Calling (`com.example.sahaya.calling`):** `CallExecutor` defaults to `Intent.ACTION_DIAL` and uses `Intent.ACTION_CALL` only when explicitly enabled and `CALL_PHONE` permission is granted.
- **Confirmation Card (`com.example.sahaya.ui.confirm`):** `CallPromptBuilder` (EN/KN/HI) and lock-screen-capable `ConfirmationActivity` with offline Android `TextToSpeech` auto-read, prominent Read Aloud button, and huge `YES — CALL` / `CANCEL` buttons.
- **Home Screen Widget (`com.example.sahaya.widget`):** `SahayaGlanceWidget`, `SahayaGlanceWidgetReceiver`, and `res/xml/sahaya_widget_info.xml` with Speak placeholder, SOS button, and up to 4 trusted contact tiles routed to `ConfirmationActivity` using unique `data` URIs.
- **Caregiver Setup (`MainActivity.kt`):** Add, edit, delete, and test `TrustedContact` entries, pick EN/KN/HI prompt language, toggle Direct Call vs Safe Dial, and immediately refresh the widget via `SahayaGlanceWidget().updateAll(context)`.

## Build & Run
1. Open `/Users/sanjay/.gemini/antigravity/scratch/Sahaya` in Android Studio (JDK 17+, Android SDK 36).
2. Let Gradle sync, or generate the Gradle wrapper scripts locally:
   ```bash
   gradle wrapper --gradle-version 9.1.0
   ```
3. Build and run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
