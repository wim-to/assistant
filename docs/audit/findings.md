# Round 2, 2026-12-22

Replaces the statuses in round 1 below. Checked with unit tests and with screens rendered from the real layouts (light, dark, right-to-left, large text, landscape, tablet); not on a phone or emulator.

| id | area | title | severity | status | where |
| --- | --- | --- | --- | --- | --- |
| B-1 | Data | Turning something on or off in the picker also changed a widget that had never been arranged | High | FIXED | AssistantSelection.togglePicker |
| B-2 | Data | Uninstalled apps kept their place on the widget and in the app icon's menu; tapping them opened the store | High | FIXED | AssistantSelection, AppRemovedReceiver |
| B-3 | Data | First use: picker, widget and Assistants screen each fell back to a different list, with ChatGPT as main button even when not installed | Medium | FIXED | AssistantSelection |
| B-4 | Launching | A renamed or closed screen in an assistant app led to the store although the app is installed (was A-1) | Medium | FIXED | AssistantLauncher, InstinctAssistant |
| B-5 | Picker | Two loads at once could show an old list (was A-3); the picker also listened to the wrong settings | Medium | FIXED | AssistantSelectorViewModel |
| B-6 | Data | Settings were lost on a new phone: backup was off | Medium | FIXED | AndroidManifest.xml, res/xml |
| B-7 | Setup | "Set as digital assistant" trusted that the button had been tapped before Android 13 (was A-2) | Low | FIXED | DigitalAssistantChecker |
| B-8 | Tasks | Opening an assistant or the picker could bring the settings left open in the background to the front | Medium | FIXED | AndroidManifest.xml taskAffinity |
| B-9 | Performance | Shortcut icons were drawn on the main thread at every start, for entries no launcher shows | Low | FIXED | ShortcutManager |
| B-10 | Privacy | The app could see every app on the phone (QUERY_ALL_PACKAGES) | Medium | FIXED | AndroidManifest.xml queries |
| B-11 | Widget | A replaced main button could leave the widget without its old app | Low | FIXED | AssistantSelection.arrangeCards |
| B-12 | Security | Any app can ask AssistantService to open one of the supported assistants (was A-4) | Low | WON'T FIX: same as opening that app itself | AndroidManifest.xml |
| B-13 | Security | Debug build exports two preview screens (was A-5) | Low | WON'T FIX: not in releases | src/debug |
| V-1 | Widget | An app and its mode looked identical on sizes without room for the mode's name | Medium | FIXED | AssistantMaterialWidgetProvider |
| V-2 | Widget | 2×1: buttons did not fit beside the split button | Medium | FIXED | AssistantMaterialWidgetProvider |
| V-3 | Widget, picker | Right-to-left languages: split buttons rounded on the wrong side, grid cards unevenly spaced | Medium | FIXED | drawable-ldrtl, AssistantSelectorBottomSheet |
| V-4 | Picker | Landscape showed little more than the title | Medium | FIXED | AssistantSelectorBottomSheet |
| V-5 | Picker | Large text broke names in the grid | Medium | FIXED | AssistantSelectorBottomSheet |
| V-6 | Picker | An empty picker explained what to do but had no button for it | Medium | FIXED | dialog_assistant_selector.xml |
| V-7 | Assistants screen | Blank when no supported app is installed | Medium | FIXED | AssistantCardsEditor |
| V-8 | Accessibility | Cards could only be reordered by dragging; the main button's state was not announced | Medium | FIXED | AssistantCardsEditor |
| V-9 | Settings | Stretched over the full width of tablets, and under the camera cutout in landscape | Low | FIXED | BasePreferenceFragment |
| V-10 | Widget | Largest text size: long names on the widget are cut off with an ellipsis | Low | OPEN: the button still shows the icon | widget layouts |
| V-11 | Code | Unused picker code and resources from the original project (pins, tip, categories) | Low | OPEN: no effect for users | AssistantSelectorAdapter, res |

## Verified sound

- **Accounts, sync, leaks**: there are none to leak between. The app has no sign-in, server, token or
  internet permission; everything it stores is the two settings files and `device_state`.
- Stored lists are written in one go per file; unknown or removed entries are ignored when read, and
  older formats (unordered set, separate widget list) still load.
- PendingIntents are immutable, except the widget list's template, which names its own screen.
- No secrets in the full git history (gitleaks).

# Round 1, 2026-12-04

| id | area | title | severity | status | file:line |
| --- | --- | --- | --- | --- | --- |
| A-1 | launching | Hard-coded launcher class names, no package-launch fallback | Medium | SUSPECTED | AssistantActivity.kt (createAssistantIntent, 49 call sites); logic/AssistantLauncher.kt (openAssistant) |
| A-2 | setup | Pre-Android-13 setup flag set on button click, trusted afterwards | Low | CONFIRMED | DigitalAssistantSetupDialog.kt:42-47; DigitalAssistantChecker.kt:12-16 |
| A-3 | viewmodel | loadAssistants does not cancel earlier job; stale list / early isLoading=false | Low | SUSPECTED | AssistantSelectorViewModel.kt:~82-92 |
| A-4 | exported | Exported AssistantService accepts any allow-listed assistant_key from any app | Low | CONFIRMED | AndroidManifest.xml (AssistantService) |
| A-5 | debug build | Debug manifest exports WidgetPreviewActivity and RowPreviewActivity | Low | CONFIRMED | app/src/debug/AndroidManifest.xml |

## A-1 Hard-coded launcher class names (Medium, SUSPECTED)
What happens: each assistant is started with an explicit component (package + activity class). `getLaunchIntentForPackage` is used nowhere (0 hits). If a vendor renames the activity, `openAssistant` falls back to the Play Store page and shows "not found" although the app is installed.
How reached: pick an assistant whose app updated and renamed its launcher activity.
Evidence: grep of `createAssistantIntent` (49 sites) and `getLaunchIntentForPackage` (0 sites). Not reproduced on a device.
Fix: on ActivityNotFoundException, try `packageManager.getLaunchIntentForPackage(pkg)` before the store fallback.

## A-2 Setup flag set on click (Low, CONFIRMED)
What happens: on API < 33 the dialog sets IS_ASSIST_SETUP_DONE=true when the button is pressed, and the checker trusts the flag. If the user backs out of system settings without choosing the app, setup is reported done.
Evidence: DigitalAssistantSetupDialog.kt:42-47, DigitalAssistantChecker.kt:12-16.
Fix: verify the chosen assistant (Settings.Secure assistant) on resume instead of trusting the flag.

## A-3 loadAssistants race (Low, SUSPECTED)
What happens: calls overlap without cancelling the previous Job; an older result can overwrite a newer one and isLoading turns false early.
Fix: keep the Job and cancel it before launching, or use collectLatest.

## A-4 Exported AssistantService (Low, CONFIRMED)
Any app can send `assistant_key`; value is checked against an allow list, so impact is limited to opening one of the known assistants. Fix: acceptable; optionally require the system assist permission.

## A-5 Debug-only exported previews (Low, CONFIRMED)
Only in the debug build (installs as a Dev app); no release impact.

## Verified sound
- Widget PendingIntents are immutable with explicit components; the mutable list template also has an explicit component.
- Request codes do not collide.
- String parity complete (118 keys, 11 locales).
- No network code, no INTERNET permission; allowBackup=false.
- Clauder intents match /home/user/clauder shortcuts/AppLaunch.kt:18-19.
- AssistantsMap, arrays, manifest and icons are consistent.
- No secrets in git history; release workflow uses secrets only in the release job.
- Exported ASSIST activity and WidgetConfigureActivity take no meaningful input.
