# Round 2, 2026-12-22

| Severity | Found | Fixed | Open | Won't fix |
| --- | --- | --- | --- | --- |
| Critical | 0 | 0 | 0 | 0 |
| High | 2 | 2 | 0 | 0 |
| Medium | 14 | 14 | 0 | 0 |
| Low | 8 | 4 | 2 | 2 |

The findings and what was verified as sound are in `findings.md`, the gate numbers in `baseline.md`.

Residual risks: nothing was run on a phone, so whether each of the 50 or so assistants still opens on
the intended screen is not verified; if one doesn't, its main screen opens instead. Dependencies were
not checked against the OSV database.

# Round 1, 2026-12-04

Full audit of Assistant, 2026-12-04. Areas: functional bugs, visual bugs, architecture, account and data security.

# Counts

| Severity | Found | Fixed | Open or proposal |
| --- | --- | --- | --- |
| Critical | 0 | 0 | 0 |
| High | 0 | 0 | 0 |
| Medium | 1 | 0 | 1 |
| Low | 4 | 0 | 4 |

# Findings

Details of each finding (what happens, how it is reached, evidence) are in `docs/audit/findings.md`.

| Id | Title | Severity | Evidence | Status | Note |
| --- | --- | --- | --- | --- | --- |
| A-1 | Hard-coded launcher class names, no package-launch fallback | Medium | SUSPECTED | **OPEN** | Suspected: needs a phone with the assistants installed |
| A-2 | Pre-Android-13 setup flag set on button click, trusted afterwards | Low | CONFIRMED | **OPEN** | Low: not fixed in this audit |
| A-3 | loadAssistants does not cancel earlier job; stale list / early isLoading=false | Low | SUSPECTED | **OPEN** | Low: not fixed in this audit |
| A-4 | Exported AssistantService accepts any allow-listed assistant_key from any app | Low | CONFIRMED | **OPEN** | Low: not fixed in this audit |
| A-5 | Debug manifest exports WidgetPreviewActivity and RowPreviewActivity | Low | CONFIRMED | **OPEN** | Low: not fixed in this audit |

# Proposals

- **A-1, each assistant is opened by a fixed screen name.** When a vendor renames that screen in an update, the app shows the Play Store page and "not found" although the assistant is installed. Proposed: fall back to the package's own launch intent before the Play Store. Comes from the upstream project; needs trying on a phone.

# Visual pass

23 emulator screenshots on `main`: the picker, the Assistants screen, the default-assistant dialog, the widget previews. No Medium finding in the app.

| id | what | severity | status |
| --- | --- | --- | --- |
| AV-0 | The emulator flows were out of date since the app's icon opens the picker (#33): six steps failed looking for "Selector" and the settings screens were never captured. The flows now open the settings on their own. | Medium (tests) | FIXED |
| AS-1 | The large "Assistants" title starts 24 dp in, the cards 16 dp. | Low | OPEN |
| AS-2 | "Select assistant" dialog: the first row touches the line under the title. | Low | OPEN |

Not judged in this pass: Settings, Shortcuts and Appearance (not captured before the flow fix).

# Verified sound

- Widget PendingIntents are immutable with explicit components; the mutable list template also has an explicit component.
- Request codes do not collide.
- String parity complete (118 keys, 11 locales).
- No network code, no INTERNET permission; allowBackup=false.
- Clauder intents match /home/user/clauder shortcuts/AppLaunch.kt:18-19.
- AssistantsMap, arrays, manifest and icons are consistent.
- No secrets in git history; release workflow uses secrets only in the release job.
- Exported ASSIST activity and WidgetConfigureActivity take no meaningful input.

# Residual risks

Nothing was run on a device.

# Gates, baseline and final

| Gate | Baseline | Final |
| --- | --- | --- |
| Script tests | 36 pass | 36 pass (untouched) |
| Android tests and lint | green on main (CI) | CI on this pull request |
