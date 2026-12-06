# SÉVYA — Open Jarvis Integration Research

Date: 2026-12-06

## Selected reference

Primary implementation reference: [tokenarc/open-jarvis](https://github.com/tokenarc/open-jarvis)

- Android-native Kotlin application.
- MIT License (see `THIRD_PARTY_NOTICES.md` and `licenses/OPEN_JARVIS_MIT`).
- Its documented architecture includes an LLM provider abstraction, agent/task planning, Android Accessibility Service, screen text extraction/OCR, voice STT/TTS, local task memory, app routing, action validation, confirmation for risky actions, skills and automation.
- Its README marks these features as live, but that status is maintainer-reported. The repository's test report is dated 2024-04-25, so it is not independent proof that every feature works on current Android versions.

Secondary reference: [judejulius/jarvis](https://github.com/judejulius/jarvis), MIT License. Useful design/implementation reference for offline wake-word and streaming speech, Kokoro voice, routines, phone actions and memory. Its build downloads a sherpa-onnx Android AAR and verifies its SHA-256; that dependency/build path needs separate validation before reuse.

Also reviewed: [moonoops/Droy](https://github.com/moonoops/Droy), AGPL-3.0. It contains companion chat, memory, phone tasks, voice and extensions. It is not selected as the base because its AGPL obligations are materially different and the project has a large external runtime (DeepSeek Harness). Reuse would require a deliberate licensing and architecture decision.

## SÉVYA-specific direction

Keep SÉVYA's identity and repository:
- App name: SÉVYA
- Assistant identity: Priyanshu's assistant
- Preserve the premium cyan visual direction and female holographic avatar as the product UI.
- Keep a text-command interface as a first-class path; voice must not be the only way to use the assistant.
- Hindi, English and Hinglish are required.
- Prefer free/open provider options; never hardcode API keys.

## Integration plan

1. **Build foundation:** align Android Gradle Plugin/Kotlin/Compose versions and dependency repositories; establish a reproducible debug build before importing modules.
2. **AI brain:** adapt the LLM provider interface and configurable provider settings; secure credentials using Android encrypted storage. Add connection testing and explicit model/provider status.
3. **Agent core:** port/adapt task planning, JSON/action validation, prompt sanitization, cancellation and task serialization. Keep ordinary Q&A separate from device-control actions.
4. **Phone control:** add Accessibility Service and screen reader with clear opt-in setup. Ask before sensitive actions (messages, calls, purchases, deleting, sending).
5. **Vision:** add OCR/screenshot capability only behind user-granted permission and clear on-screen indication; do not silently capture the screen.
6. **Voice:** retain a reliable text fallback; improve STT/TTS and evaluate offline speech separately for device storage/RAM/battery.
7. **Memory:** local, inspectable, deletable conversation/task memory with sensitive-data filtering; no silent upload of contacts, notifications or screen content.
8. **Verification:** compile, unit tests, lint/resource checks, then build APK. Verify on-device flows and permissions before calling a feature complete.

## Current SÉVYA baseline inspected

The current main branch is a small native Kotlin Activity app. It has basic speech recognition/TTS and hard-coded command routing (calls/SMS, web search, weather, time, battery), plus a text composer. It does not yet contain an LLM-backed general conversation engine, an agent planner, an Accessibility Service for arbitrary app control, or a persistent semantic memory system.

## Important compatibility checks before porting

- The reference Open Jarvis app uses Kotlin 1.9.20, Compose compiler 1.5.5, AGP-era dependencies and KSP/Room. SÉVYA currently uses Kotlin 2.0.21 and AGP 8.7.3. These versions cannot simply be mixed; align plugin/compiler versions deliberately.
- Reference package names and application label must be changed to SÉVYA without losing third-party copyright/license notices.
- Some README feature claims and old test results are not substitutes for fresh builds and device tests.
- Android Accessibility and overlay permissions are powerful and must be opt-in. SMS/call flows need user confirmation and should not be auto-sent based only on model output.
- Local LLMs may be too large for the user's phone/storage/battery; cloud providers may have free tiers but limits and terms can change.

## Decision

Use Open Jarvis as the primary architecture/code reference, not as an unreviewed blind copy. Adapt modules incrementally and keep SÉVYA's existing project identity. No third-party code is considered integrated merely because this research document exists.


## Hindi OCR implementation update (2026-12-06)

The Android app now bundles both ML Kit Latin and Devanagari text-recognition models. Gallery-image OCR and explicitly requested screen-capture OCR run both recognizers and keep whichever results succeed, allowing mixed Hindi/English text extraction. This remains subject to device/emulator verification; OCR accuracy depends on image quality and script layout.
