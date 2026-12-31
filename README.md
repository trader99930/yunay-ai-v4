# Yunay AI v4 — Clean Source Project

100% clean, editable Kotlin + Gradle Android source code project with built-in **Auto AI Agent** (`AccessibilityService`) and **GitHub Actions** auto-APK build.

## Project Structure
- `app/src/main/java/com/yunay/ai/MainActivity.kt` — WebView HUD + `YunayNative` JavaScript bridge
- `app/src/main/java/com/yunay/ai/YunayAccessibilityService.kt` — Auto AI Agent service (`home`, `back`, `recents`, `captureScreenText`)
- `app/src/main/assets/hud/index.html` — Antariksh-style dark HUD UI
- `.github/workflows/build.yml` — Automatic cloud APK build on every push to `main`

## Build APK Automatically (No PC Needed)
1. Push this folder to a new GitHub repo (e.g. `trader99930/yunay-ai-v4`).
2. Open the repo on GitHub → **Actions** tab → **Build Yunay AI APK**.
3. Download **`YunayAI-v4-debug-apk`** directly to your phone.
