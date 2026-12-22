# SnapToon AI (`com.SnapToonAI.tahir`)

Native Android 2D Cartoon Studio built with Kotlin & Jetpack Compose (`minSdk = 24`).

## Features
- **Dual Video Formats:** Export both **Shorts (9:16, 1080x1920)** and **Long Video (16:9, 1920x1080)** MP4 files.
- **New Story Cartoon & Image-to-Video:** Powered by Gemini Story + Vision API (BYOK — zero hardcoded keys).
- **Gemini 3.8 Acting TTS:** Multi-character expressive voices using `gemini-3.8-flash-tts` and `gemini-3.8-flash-lite-tts` (`v1beta` `speech_metadata`).
- **Local 2D Animation + Hardware Export:** Procedural 2D scenes, animated characters with audio-amplitude lip-sync, eye blink, Ken Burns camera motion, particles, subtitles, and `MediaCodec` + `MediaMuxer` MP4 export.
- **1-Click Zero-Uninstall OTA Update:** Automatically checks GitHub Releases for `tahirsiddique4188-arch/SnapToon_ai` and installs updates in place using `REQUEST_INSTALL_PACKAGES` and `FileProvider`.

## GitHub Actions Release Signing Setup (Required for Zero-Uninstall OTA)
1. Generate your permanent release keystore once:
   ```bash
   keytool -genkeypair -v -keystore release.keystore -alias snaptoon -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Convert `release.keystore` to base64:
   ```bash
   base64 -w 0 release.keystore
   ```
3. Add these 4 Repository Secrets in `tahirsiddique4188-arch/SnapToon_ai` -> **Settings > Secrets and variables > Actions**:
   - `RELEASE_KEYSTORE` (base64 string of `release.keystore`)
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` (e.g., `snaptoon`)
   - `KEY_PASSWORD`
4. Every time you bump `versionCode` and `versionName` in `app/build.gradle.kts` and push to `main`, GitHub Actions builds the signed APK and publishes a new GitHub Release—triggering the 1-click OTA update popup on all installed phones!
