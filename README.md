# Yusuf AI Mimic

Android 10+ app. The APK calls the selected AI provider and Fish Audio directly; **no Render server or backend deployment is required**.

## Setup inside the app

1. Open the gear icon (Settings).
2. Choose **Groq** or **OpenRouter** and enter that provider's API key.
3. Enter a Fish Audio API key to enable voice cloning and speech generation.
4. Save. Keys are encrypted on the device with Android Keystore.

The app sends requests directly from the phone to the selected provider:
- Groq: `https://api.groq.com/openai/v1/chat/completions`
- OpenRouter: `https://openrouter.ai/api/v1/chat/completions`
- Fish Audio: `https://api.fish.audio`

## Important key safety

API keys entered in a mobile app are client-side credentials. Android Keystore encryption protects locally stored values, but it cannot make a key impossible to extract from a compromised or modified device. Use provider-side spending limits, do not share the APK with your keys inside it, and revoke a key if you think it was exposed. API calls may incur charges.

Voice cloning requires the recorded speaker's explicit permission. Samples are uploaded directly to Fish Audio and the model is requested as private.

No API key is bundled in the APK or committed to this repository.
