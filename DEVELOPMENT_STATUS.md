# DENO — Development Status

## Completed (Native Android Kotlin + Jetpack Compose)
- **Authentication & Cloud Sync**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption` + silent `GetGoogleIdOption`), per-user isolated Cloud Firestore (`users/{uid}/...`) with hardened zero-trust rules deployed.
- **AI Intelligence (`DenoAiEngine`)**:
  - Primary: Firebase AI Logic (`gemini-4-hydrogen` with `ThinkingLevel.LOW`) + automatic split-timeout failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`). No Gemini API key required.
  - Streaming replies, multi-turn history, multilingual support (English, Hindi, Gujarati, Hinglish), structured JSON task planner (`Schema.obj`), multimodal Vision Q&A (Android Photo Picker), and AI Email Drafting.
  - Optional user-configured OpenAI-compatible providers (Groq, OpenRouter, OpenAI, Mistral, Ollama LAN) with priority, cooldown, latency/token tracking, and live connection tests.
  - Optional real-time Web Search via Tavily or Brave Search APIs (source links included).
- **Voice & Privacy**: Native Android `SpeechRecognizer` (real RMS audio level driving the energy core waveform), `TextToSpeech` with barge-in interruption, Foreground Microphone Service (`DenoVoiceService`) standby notification with stop button, and mic privacy mute.
- **Offline Local Engine (`AndroidControlManager`)**: Time, date, day, battery status, safe arithmetic evaluator, flashlight, media volume, media play/pause, alarms/timers, open apps, camera, Google Maps/navigation, Wi-Fi/BT/display settings, dialer/SMS/WhatsApp intents, calendar event handoff, and real device diagnostics.
- **Windows Companion (`desktop/deno_companion.py`)**: Real Python WebSocket server with bearer token auth, nonce replay guard, strictly allowlisted apps/controls, `psutil` telemetry, `pyautogui` volume/media, `Pillow` screenshots, and Wake-on-LAN UDP magic packet sender in the Android app.
- **UI/UX**: Obsidian & electric-cyan JARVIS-inspired interface with animated Canvas energy core, adaptive bottom bar / navigation rail, custom bundled Google Fonts (Space Grotesk, Plus Jakarta Sans, JetBrains Mono), and custom adaptive launcher icon.

## Known Platform Constraints & Manual Setup
- Android cannot listen when the phone is completely powered off; continuous wake-word detection is constrained by Android OS lock-screen and battery restrictions.
- **Windows Companion**: Run `desktop/deno_companion.py` on Windows 10/11 (or package with `pyinstaller --onefile --name DENO-Windows deno_companion.py`) and enter the LAN IP, port `8765`, and printed pairing token in **Control → Connected Devices**. For remote access outside local Wi-Fi, place behind a TLS proxy (`wss://`) or Tailscale.
- **Optional Third-Party Keys**: Groq, OpenRouter, OpenAI, Mistral, Tavily, and Brave keys are not pre-configured; enter them locally inside **System → Providers**.
- **Testing Status**: Physical Android device voice/torch/hardware controls and Windows 10/11 companion execution have not been tested on physical hardware inside this cloud build container.
