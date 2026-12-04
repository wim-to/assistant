# Findings: assistant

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
