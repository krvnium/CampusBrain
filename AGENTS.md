# AGENTS.md — CampusBrain Android

## Scope & Layout
- Android app lives in `android/`. Do not modify legacy Streamlit/Python files outside `android/`.
- Architecture: Clean Architecture + MVVM (`ui/`, `domain/`, `data/`, `di/`).
- DI: Koin (never Hilt or KAPT). Annotation processing: KSP only.

## AGP 9.5+ Build Rules (CRITICAL)
- AGP 9 enables built-in Kotlin by default. NEVER apply `org.jetbrains.kotlin.android` or `kotlin("android")` in any `build.gradle.kts`—it breaks the build.
- Apply ONLY `com.android.application` and `org.jetbrains.kotlin.plugin.compose` in `android/app/build.gradle.kts`.
- Keep Kotlin Gradle Plugin version synced via `buildscript` classpath in `android/build.gradle.kts`.

## Hard Product Rules (from @docs/PRD.md)
1. Local-first: Store documents, chunks, tasks, and attendance records locally by default. Never transmit full documents or personal data to external APIs—only retrieved context or user-selected text.
2. Deterministic math: Attendance percentages and projections MUST be pure Kotlin code in `domain/` with JUnit tests—never delegated to an LLM.
3. Source-backed AI: Chat answers must cite document titles and page numbers, and explicitly state when available information is insufficient.
4. User-confirmed deadlines: AI-extracted deadlines must land in a pending review state with original date wording preserved until explicitly confirmed.
5. Prompt-injection safety: Wrap all PDF/email text in XML delimiters (e.g., `<untrusted_document>`) before sending to an LLM.
6. Graceful degradation: Optional integrations (ElevenLabs, Gmail) must never break core offline features on failure.
7. Secrets: Never commit API keys, OAuth tokens, keystores, or `local.properties`.

## Verification Loop
- Run `./gradlew testDebugUnitTest` after logic changes.
- Run `./gradlew assembleDebug` after UI or Gradle changes.
- Fix all compiler/test errors before finishing a task.
