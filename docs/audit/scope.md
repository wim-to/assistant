# Audit scope: Assistant (to.wim.assistant)

Find phase only. Source code was read, nothing was built, no Gradle was run, nothing was contacted.

## In scope
- All Kotlin, XML and manifest sources under `app/src/main` and `app/src/debug` (about 3,400 lines plus 51 small assistant launcher classes).
- `AndroidManifest.xml` (main and debug), `res/xml/*`, `res/navigation/nav_settings.xml`, layouts, string resources (all 11 locales).
- `.github/workflows/{ci,emulator,release}.yml`, `scripts/*.py`, `gradle/libs.versions.toml`, `app/build.gradle.kts`.
- Git history of this clone (secret scan with `git log -p -G`).
- Local run: `python3 -m unittest discover -s scripts/tests`.

## Out of scope (not contacted, not tested)
- The apps this app launches (ChatGPT, Claude, Gemini, Notion, WhatsApp, Clauder `to.wim.clauder` and about 45 more): only their documented or guessed entry points were read from our code. Their real behaviour was not checked.
- Google Play / Play Store listings opened by `market://details?id=...` and `https://www.google.com/search` (fallback when an assistant is missing).
- Web targets opened by mode entries: `https://chatgpt.com/`, `https://chatgpt.com/images`, `https://claude.ai/new`, `claude://code/new`, `https://www.google.com/gasearch?udm=50`, `https://www.google.com/search?udm=50`.
- `https://github.com/wimvdon/assistant` (footer link) and the upstream `WSTxda/SwitchAI`.
- GitHub Actions secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (referenced in `release.yml:129-132`, values not seen). The commented Play publishing block references `PLAY_SERVICE_ACCOUNT_JSON` (`release.yml:300`, commented out).
- Any device or emulator: all UI findings are from code, not from a screen.
- Gradle dependency vulnerability audit: no network, no Gradle run.
