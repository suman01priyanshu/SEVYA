# SÉVYA

SÉVYA is an Android personal assistant prototype with a cyan holographic interface, text and voice input, Gemini-powered conversation, on-device utilities, and an explicitly approved accessibility-action workflow.

## Current capabilities

- Text chat and Android speech input.
- Android text-to-speech using voices installed on the device.
- Gemini API integration; the API key is encrypted with Android Keystore and stored locally.
- Conversation history stored locally on the device.
- Screen text reading through the optional Accessibility Service.
- OCR and document text extraction.
- Live date/time and network activity display.
- Weather conditions and a short forecast through Open-Meteo.
- Optional app launching and a restricted set of accessibility actions after user approval.

## Voice commands

These run on the phone itself, without the cloud AI, in Hindi, English or Hinglish:

| Say | What happens |
| --- | --- |
| "10 minute ka timer lagao" | Starts a timer in the clock app |
| "kal subah 6 baje alarm lagao" | Sets an alarm; "6 baje uthana" always means the morning |
| "10 minute baad yaad dilana ki chai band karni hai" | Timer with a note |
| "Rahul ko whatsapp karo hello" | Opens the WhatsApp chat with the message typed; you press send |
| "torch on karo" / "torch band karo" | Torch |
| "volume 40 percent kar do", "awaaz kam karo", "mute karo" | Volume |

These also work when the phone writes your Hindi speech in Devanagari ("अलार्म लगाओ", "राहुल को व्हाट्सएप करो ..."); a message you dictate is sent exactly as you said it.

Anything else goes to Gemini. Gemini streams its answer into the chat as it is written, knows the date, battery and weather, and can call the same actions itself ("aaj shaam 7 baje ka alarm laga do").

## Interface

The UI is built with Jetpack Compose (neon cyan theme). Home shows the live clock and network speed, a weather card with the next three days, the avatar with a greeting bubble, Tap to Talk / Type Here, eight Quick Actions (Image OCR, Read PDF, Documents, Screen Read, Phone Control, Calls & SMS, Reminders, More) and the latest Recent Activity. Chat shows message bubbles with time, an inline weather card, an attach button, a text box and a microphone bar whose waveform follows your voice.

<p>
  <img src="docs/screenshots/home.png" width="240" alt="Home screen">
  <img src="docs/screenshots/home-actions.png" width="240" alt="Home screen, Quick Actions">
  <img src="docs/screenshots/chat.png" width="240" alt="Chat screen">
</p>

The avatar and orb pictures in `app/src/main/res/drawable-nodpi/` are placeholders cropped from the design concept; replace them with your own artwork at a higher resolution when you have it.

Reminders use the phone's clock app (timer or alarm). CI renders the Home and Chat screens on an emulator and publishes the screenshots to the `ci-screenshots` branch; a debug build started with `--es sevya_demo 1` shows sample data for this.

## Requirements

- Android 8.0 (API 26) or newer.
- Internet access for Gemini and weather.
- A Gemini API key for cloud AI features.
- Optional microphone, notification access, and Accessibility permissions for the corresponding features.

## Build

The repository uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, Java 17, and compile SDK 35.

From the repository root:

```bash
gradle --no-daemon assembleDebug
```

The debug APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions builds the debug APK and runs an Android-emulator smoke test on the `sevya-jarvis-foundation` branch.

## First launch

1. Install and open SÉVYA.
2. Open AI Setup and enter your own Gemini API key to enable cloud chat and AI task planning.
3. Grant microphone permission only if you want voice input.
4. Enable SÉVYA in Android Accessibility settings only if you want screen reading or supported device actions.
5. Configure notification access only if you want notification-reading features.

Permissions are optional and feature-specific. Android and individual apps restrict what an accessibility service can do; SÉVYA cannot guarantee unrestricted control of every app or bypass Android security prompts.

## Safety boundaries

- AI-generated device plans are shown for approval before execution.
- The executor independently checks its allow-list and rejects sensitive confirmation targets and unsupported actions.
- Sending messages, placing calls, payments, purchases, deleting content, and other external side effects are not automated by the task planner.
- Android voice availability and voice gender depend on the speech services and voice packs installed on the device.
- Gemini requires an internet connection and may be subject to API quotas and provider changes.

## Privacy and configuration

- Do not commit API keys, signing keys, passwords, or personal data to the repository.
- The Gemini key is stored encrypted using Android Keystore on the device.
- Chat history and local activity history are stored on-device. Clearing app data removes local preferences and history.
- Screen and notification access should be enabled only when needed.

## Project status

This is an actively validated prototype. A successful Gradle build confirms compilation, not complete device compatibility. The release APK will be considered ready only after the current CI emulator installation/launch test passes and remaining limitations are clearly documented.

## Signing key (optional, recommended)

Without a fixed key every CI build gets a new debug key, so a new APK cannot be installed over the old one. To fix that, create a keystore once and add four repository secrets:

```bash
keytool -genkeypair -v -keystore sevya.jks -alias sevya -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 sevya.jks    # paste this as SEVYA_KEYSTORE_B64
```

| Secret | Value |
| --- | --- |
| `SEVYA_KEYSTORE_B64` | base64 of `sevya.jks` |
| `SEVYA_KEYSTORE_PASSWORD` | keystore password |
| `SEVYA_KEY_ALIAS` | `sevya` |
| `SEVYA_KEY_PASSWORD` | key password |

Keep a backup of `sevya.jks` somewhere safe and never commit it. If the secrets are missing, the build falls back to the default debug key.

## Tests

```bash
gradle testDebugUnitTest
```
