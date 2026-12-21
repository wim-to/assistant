# Assistant

> **Assistant is a modified version of [SwitchAI](https://github.com/WSTxda/SwitchAI) by WSTxda**, forked on 3 December 2026.
> Changes so far: the app is named "Assistant" and installs as `to.wim.assistant`, so it can sit next to SwitchAI on the same phone;
> voice input (and the Shizuku setup behind it), the in-app updater, the warning dialog and the tutorial are gone,
> and the settings footer links to this repository. Like the original, it is licensed under the
> [GNU GPL v3](LICENSE). The original README follows below.

## Building and releasing this fork

The workflows come from Wim's Android app template:

- **CI** (every pull request and push to `main`): runs the unit tests, lint and both builds, and attaches a debug APK. A pull request from a Claude session (branch `claude/…`) skips the tests and lint, which the session already ran; Release checks that CI passed on the commit it releases instead of testing again.
- **Release** (started by hand): builds a signed APK and publishes it as a GitHub release.
- **Emulator tests** (started by hand): walks through the app on an Android emulator and keeps screenshots (`scripts/emulator-flows.sh`).

### Installing the app on your phone

#### From a GitHub Release (the normal way)
1. On your phone, open the repository on GitHub and tap **Releases** (or go to `…/releases/latest`).
2. Under **Assets**, tap `<app>-<version>.apk` to download it.
3. Open the downloaded file. The first time, Android asks you to allow installing apps from your
   browser ("Install unknown apps"). Allow it, go back, and tap **Install**.
4. Updates: install the newer APK the same way. Your data is kept.

#### Testing a pull request
Every pull request builds a **debug APK**:
1. Open the pull request → **Checks** → **CI** → scroll to **Artifacts**.
2. Download `<app>-<version>-debug.apk` and install it like above.

For a change that is hard to judge from unit tests (a gesture, a screen that must survive
turning the phone), the **Emulator tests** run the app on an Android emulator and keep a
screenshot of every step. They only run when started: **Actions → Emulator tests → Run
workflow**, pick the pull request's branch (or ask Claude to start them). The screenshots are on
the branch `emulator-results/<branch>`, linked as "Results" in the run's summary.

The debug app installs **next to** the released app (it has its own ID ending in `.debug` and
its own data), so you will see two icons with the same name. Uninstall the debug one when you're
done testing.

---

#### Signing key

Releases are signed with your own key, stored as four **repository secrets**. You need a
computer with Java once (any JDK, or Android Studio, which includes one).

**Create the keystore.** Pick a strong password and use it for both prompts (with a PKCS12
keystore, the key password *is* the keystore password).

macOS / Linux (Terminal):
```sh
keytool -genkeypair -v -keystore upload.jks -storetype PKCS12 \
  -alias upload -keyalg RSA -keysize 4096 -validity 10000
```
Windows (PowerShell). If `keytool` is not found, use Android Studio's copy:
`& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"` instead of `keytool`.
```powershell
keytool -genkeypair -v -keystore upload.jks -storetype PKCS12 `
  -alias upload -keyalg RSA -keysize 4096 -validity 10000
```
It asks for your name etc. Any values are fine; they are visible in the APK's certificate.

**Encode it as base64** (this copies it to the clipboard):

| System | Command |
|---|---|
| Windows (PowerShell) | `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\upload.jks")) \| Set-Clipboard` |
| macOS | `base64 -i upload.jks \| pbcopy` |
| Linux | `base64 -w 0 upload.jks \| xclip -selection clipboard` (or `base64 -w 0 upload.jks > upload.b64` and copy the file's content) |

**Add the secrets.** In the repository: **Settings → Secrets and variables → Actions →
New repository secret**, four times:

| Secret | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | the base64 text from the clipboard |
| `ANDROID_KEYSTORE_PASSWORD` | the keystore password |
| `ANDROID_KEY_ALIAS` | `upload` (the `-alias` you used) |
| `ANDROID_KEY_PASSWORD` | the key password (same as the keystore password for PKCS12) |

Or with the GitHub CLI: `gh secret set ANDROID_KEYSTORE_BASE64 < upload.b64`, and
`gh secret set ANDROID_KEYSTORE_PASSWORD` (it prompts for the value), and so on.

The release workflow is forgiving about copy/paste mistakes in the base64 secret (line breaks,
quotes, missing `=` and so on). If something is still wrong, the run explains what without showing
the secret. It also checks the passwords and alias before building.

#### Backing up the key

Store **`upload.jks` and both passwords** in at least two safe places, e.g. a password manager
(as an attachment) and an encrypted USB stick. Do **not** put them in the repository, email or
chat. GitHub secrets cannot be read back, so they are not a backup. Then delete `upload.b64` and
any other copies on your computer that aren't backups.

#### Making a release

1. Make sure `main` contains what you want to release and CI is green. The release checks this once and
   stops within a minute if CI on that commit is still running or failed: run it again once CI is green.
2. **Actions → Release → Run workflow**, branch `main`, choose:
   - `patch` (1.2.**3**): fixes, small changes
   - `minor` (1.**3**.0): new features
   - `major` (**2**.0.0): big changes
   - `none`: only build a downloadable APK (no version, no release)
3. When it finishes, the new release (with the APK) is on the **Releases** page.

The first `patch`/`minor`/`major` release becomes `0.0.1` / `0.1.0` / `1.0.0`.
Pushing a tag (`git tag v1.2.3 && git push origin v1.2.3`) also releases.

The workflow **refuses** to publish when you're not on `main`, when the tag already exists, when the
version would not be higher than the last one, or when nothing changed since the last release.

Each release also includes `<app>-<version>-mapping.txt`. You need it to read crash stack traces
from release builds .

**Version numbers:** a release `X.Y.Z` gets `versionCode = X*10000 + Y*100 + Z` (so `Y` and `Z`
must stay below 100). All other builds are named after `git describe`, e.g. `1.2.0-3-gabc1234`
(3 commits after 1.2.0), or `0.0.0-dev` without tags, so they never look like a release.

---

# SwitchAI – Switch AI Digital Assistant

Easily select, start, and manage your preferred AI digital assistants on Android. A fresh streamlined way to choose and control AI assistants on your device.

[![GitHub Actions Status](https://img.shields.io/github/actions/workflow/status/WSTxda/SwitchAI/.github%2Fworkflows%2Fandroid.yml?style=for-the-badge&logo=github-actions&labelColor=21262D&color=3FB950)](https://github.com/WSTxda/SwitchAI/actions)
[![Platform](https://img.shields.io/badge/android-platform?style=for-the-badge&label=platform&labelColor=21262d&color=6e7681)](https://www.android.com)
[![API](https://img.shields.io/badge/26%2B-level?style=for-the-badge&logo=android&logoColor=3cd382&label=API&labelColor=21262d&color=ff663b)](https://developer.android.com/studio/releases/platforms)
[![Release](https://img.shields.io/github/v/release/WSTxda/SwitchAI?display_name=release&style=for-the-badge&labelColor=21262d&color=1f6feb)](https://github.com/WSTxda/SwitchAI/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/WSTxda/SwitchAI/total?style=for-the-badge&labelColor=21262d&color=238636)](https://github.com/WSTxda/SwitchAI/releases)

![Banner](https://raw.githubusercontent.com/WSTxda/SwitchAI/main/images/Banner.svg)

SwitchAI is an Android application that lets you easily select, start, and manage your preferred AI digital assistants. With a single tap, choose which AI to use on the fly, or set a default option for your device’s system assistant feature. The selector interface and settings are built using the Material 3 Expressive design, complete with home screen widgets and Quick Settings tiles for a modern, highly customizable experience that integrates seamlessly with Android.

<details>
  <summary><h3>Screenshots</h3></summary>

![Screenshot](https://raw.githubusercontent.com/WSTxda/SwitchAI/main/images/Screenshots.png)

</details>

## Features

#### Switch between digital assistants
Quickly choose between installed AI assistant apps from your device's digital assistant feature.

#### Assistant selector
Select which assistant to use each time you trigger your digital assistant—perfect for optimizing different workflows.

#### Shortcuts & Widgets
Launch your main assistant or the picker directly from your home screen widget, the app icon's long-press menu or the Quick Settings tile. It works whether or not Assistant is your device assistant.

- **Assistants screen** (Settings › Assistants, or long-press the widget and tap Settings): one card per installed app, with its modes, such as Claude New chat. Two chips on each say whether it shows on the **Widget** and in the **Picker**, each chosen on its own. Drag a card to reorder both. The first entry of the top card is the widget's main button. With a screen reader, the drag handle offers Move up and Move down.
- **Widget**: from a single cell to a tall grid, with a layout for each size: the more room, the more assistants it shows. Up to two modes of the main assistant join its button as a split button.
- **Picker**: a list or a grid, with an app's modes as round buttons on its row.
- **Apps that come and go**: an uninstalled app disappears from the widget, the picker and the icon's menu, and returns to its place when you install it again.

#### Your data
Assistant has no accounts, no sync and no internet permission: it only opens other apps. Your settings stay on the phone, apart from Android's own backup (when you have it turned on), which carries them to a new phone.

#### Broad compatibility
Supports 40+ popular AI assistant apps including ChatGPT, Claude, DeepSeek, Gemini, and many more.

### Supported AI Assistant Apps

* **[Accio](https://play.google.com/store/apps/details?id=com.accio.android.app)** by Accio
* **[Alexa](https://play.google.com/store/apps/details?id=com.amazon.dee.app)** by Amazon
* **[Alice](https://play.google.com/store/apps/details?id=com.yandex.aliceapp)** by Yandex
* **[Bixby](https://www.samsung.com/bixby)** by Samsung
* **[Breeno](https://www.coloros.com/version/coloros16/#AI%E7%94%9F%E4%BA%A7%E5%8A%9B)** by OPPO
* **[ChatGPT](https://play.google.com/store/apps/details?id=com.openai.chatgpt)** by OpenAI
* **[Claude](https://play.google.com/store/apps/details?id=com.anthropic.claude)** by Anthropic
* **[Conduit](https://play.google.com/store/apps/details?id=app.cogwheel.conduit)** by Cogwheel
* **[Copilot](https://play.google.com/store/apps/details?id=com.microsoft.copilot)** by Microsoft
* **[DeepSeek](https://play.google.com/store/apps/details?id=com.deepseek.chat)** by DeepSeek
* **[Dicio](https://github.com/DicioTeam/dicio-android)** by DicioTeam
* **[Dola](https://play.google.com/store/apps/details?id=com.larus.wolf)** by ByteDance
* **[Doubao](https://play.google.com/store/apps/details?id=com.larus.nova)** by ByteDance
* **[Euria](https://play.google.com/store/apps/details?id=com.infomaniak.euria)** by Infomaniak
* **[Gemini](https://play.google.com/store/apps/details?id=com.google.android.apps.bard)** by Google
* **[Grok](https://play.google.com/store/apps/details?id=ai.x.grok)** by xAI
* **[Home Assistant](https://play.google.com/store/apps/details?id=io.homeassistant.companion.android)** by Open Home Foundation
* **[ima](https://play.google.com/store/apps/details?id=com.tencent.ima)** by Tencent
* **[Kimi](https://play.google.com/store/apps/details?id=com.moonshot.kimichat)** by Moonshot AI
* **[Kruti](https://play.google.com/store/apps/details?id=com.app.krutrim.prod)** by Ola Krutrim
* **[Liner](https://play.google.com/store/apps/details?id=com.getliner.liner)** by Liner
* **[Lumo](https://play.google.com/store/apps/details?id=me.proton.android.lumo)** by Proton
* **[Luzia](https://play.google.com/store/apps/details?id=co.thewordlab.luzia)** by Factoría Elcano
* **[Manus](https://play.google.com/store/apps/details?id=tech.butterfly.app)** by Butterfly Tech
* **[Marusya](https://play.google.com/store/apps/details?id=ru.mail.search.electroscope)** by VK
* **[Meta AI](https://play.google.com/store/apps/details?id=com.facebook.stella)** by Meta
* **[MiniMax](https://play.google.com/store/apps/details?id=com.minimax.ai)** by MiniMax AI
* **[MiroMind](https://play.google.com/store/apps/details?id=ai.miromind.app)** by EverMind AI
* **[Monica](https://play.google.com/store/apps/details?id=im.monica.app.monica)** by Monica IM
* **[Moto AI](https://play.google.com/store/apps/details?id=com.motorola.uxcore)** by Motorola
* **[Notion](https://play.google.com/store/apps/details?id=notion.id)** by Notion Labs
* **[oxproxion](https://github.com/stardomains3/oxproxion)** by stardomains3
* **[Perplexity](https://play.google.com/store/apps/details?id=ai.perplexity.app.android)** by Perplexity AI
* **[Pi](https://play.google.com/store/apps/details?id=ai.inflection.pi)** by Inflection AI
* **[Poe](https://play.google.com/store/apps/details?id=com.poe.android)** by Quora
* **[Qingyan](https://chatglm.cn/download?fr=web_home)** by Zhipu AI
* **[Qwen](https://play.google.com/store/apps/details?id=com.tongyi.intl)** by Alibaba Cloud
* **[RikkaHub](https://rikka-ai.com/en)** by RikkaHub
* **[Spark](https://xinghuo.xfyun.cn/)** by iFlytek
* **[StepFun](https://play.google.com/store/apps/details?id=cn.yuewen.ywapp)** by StepFun
* **[Tianxi AI](https://tianxi.cn/)** by Lenovo
* **[Ultimate Alexa](https://play.google.com/store/apps/details?id=com.customsolutions.android.alexa)** by Custom Solutions
* **[Venice AI](https://play.google.com/store/apps/details?id=com.ai.venice)** by Venice AI
* **[Vibe](https://play.google.com/store/apps/details?id=ai.mistral.chat)** by Mistral AI
* **[Wenxiaoyan](https://apkpure.com/cn/wen-xin-yi-yan/com.baidu.newapp)** by Baidu
* **[XiaoAI](https://xiaoai.mi.com/)** by Xiaomi
* **[Yuanbao](https://yuanbao.tencent.com/download)** by Tencent
* **[Zapia](https://play.google.com/store/apps/details?id=com.brainlogic.zapia)** by BrainLogic AI

> [!IMPORTANT]
> App availability may vary by region and device. SwitchAI launches these apps using package and class names; if an app is not installed, you may see an error and be prompted to install it. Please ensure the apps are installed.

## Download

[<img src="https://raw.githubusercontent.com/WSTxda/WSTxda/main/images/GitHub.svg"
alt='Get it on GitHub' height="80">](https://github.com/WSTxda/SwitchAI/releases/latest)
[<img src="https://raw.githubusercontent.com/WSTxda/WSTxda/main/images/Telegram.svg" alt='Get it on Telegram' height="80">](https://t.me/WSTprojects)

## Development

### Donate

[<img src="https://raw.githubusercontent.com/WSTxda/WSTxda/main/images/PayPal.svg" alt="Donate with PayPal" height="80">](https://www.paypal.com/donate/?cmd=_donations&business=wstxda@gmail.com&currency_code=USD)
[<img src="https://raw.githubusercontent.com/WSTxda/WSTxda/main/images/BMC.svg" alt="Donate with Buy Me a Coffee" height="80">](https://www.buymeacoffee.com/wstxda)

### Inspiration

A continuation of **[Plugin-VoiceGPT](https://github.com/WSTxda/SwitchAI/tree/plugin-voicegpt)** with extensive support for assistants apps and much more features.
