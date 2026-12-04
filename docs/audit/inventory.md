# Inventory: Assistant

## Screens
| Screen | Class | How it is reached |
| --- | --- | --- |
| Picker (bottom sheet over transparent activity) | `AssistantSelectorActivity` + `AssistantSelectorBottomSheet` | Launcher icon, shortcut, tile, widget button, Assistant list |
| Settings home | `MainActivity` / `MainPreferencesFragment` | Cog in picker, `APPLICATION_PREFERENCES`, `QS_TILE_PREFERENCES`, widget configure |
| Assistants (default, cards, Widget/Picker chips, drag order) | `AssistantsPreferencesFragment` + `AssistantCardsEditor` | Settings home; widget "Settings" (extra `open_assistants`) |
| Shortcuts (add tile / widget) | `ShortcutsPreferencesFragment` (Android 13+ only) | Settings home |
| Appearance (theme, dynamic color) | `AppearancePreferencesFragment` | Settings home |
| Digital-assistant setup dialog | `DigitalAssistantSetupDialog` | Settings home row, hidden when the assistant role is held (Android 13+) |
| Debug only: `WidgetPreviewActivity`, `RowPreviewActivity` | `src/debug` | exported in debug builds |

## Exported components (main manifest)
| Component | Exported because | Inputs read |
| --- | --- | --- |
| `activity.MainActivity` | `APPLICATION_PREFERENCES`, `QS_TILE_PREFERENCES` | boolean extra `open_assistants` (navigation only) |
| `activity.AssistantSelectorActivity` | launcher (`MAIN`/`LAUNCHER`) | none |
| `widget.WidgetConfigureActivity` | `APPWIDGET_CONFIGURE` | `appWidgetId` |
| `service.DigitalAssistantService` (activity) | `ASSIST` | none; always opens picker |
| `service.AssistantService` (activity) | `VOICE_COMMAND`, `VOICE_ASSIST` | string extra `assistant_key`, checked against `AssistantsMap` allow list; else default assistant |
| `service.AssistantTileService` | `QS_TILE`, protected by `BIND_QUICK_SETTINGS_TILE` | none |
| `widget.AssistantMaterialWidgetProvider` | `APPWIDGET_UPDATE` | ids in `EXTRA_APPWIDGET_IDS` |
Not exported: 56 `assistant.*Assistant` activities, `WidgetAssistantListService` (`BIND_REMOTEVIEWS`).

## PendingIntents
- Widget buttons: `getActivity`, `FLAG_IMMUTABLE`, explicit component (`AssistantMaterialWidgetProvider.kt:271-294`).
- Widget list template: `FLAG_MUTABLE`, explicit component `AssistantService` (`:252-257`), needed for fill-in intents.
- Tile (Android 14+): `FLAG_IMMUTABLE`, explicit (`BaseTileService.kt:92-97`).

## API endpoints
None. No `INTERNET` permission, no HTTP client.

## Stored data
| Store | Content | Written by | Backup |
| --- | --- | --- | --- |
| Default SharedPreferences (`PreferenceManager`) | `digital_assistant_select`, `select_theme`, `dynamic_color`, `accessibility_vibration`, `is_assist_setup_done` | settings UI, setup dialog | `allowBackup=false` |
| `assistant_selector_prefs` | `pinned_assistants`, `widget_shortcuts`, `assistant_order`, `reorder_tip_dismissed`, legacy `widget_assistants`, `recently_used_assistants` | picker VM, cards editor, `WidgetAssistants` | none |
Only this app reads/writes them (private mode). No tokens or personal data.

## Permissions
`QUERY_ALL_PACKAGES` (to find installed assistants with `getPackageInfo`; Play review risk, not a code bug), `VIBRATE`.

## Environment variables / secrets read
Build: keystore secrets only in `release.yml`. App: none.

## Outbound requests (hosts)
No network from the app. It starts other apps/browser with: `market://details`, `https://www.google.com/search`, `https://www.google.com/gasearch`, `https://chatgpt.com`, `https://claude.ai`, `claude://code/new`, `https://github.com/wimvdon/assistant`.

## Third-party entry points the app depends on (hard-coded)
49 launcher classes via `createAssistantIntent(...)`, `com.whatsapp.Conversation` with a fixed JID (Instinct), `to.wim.clauder.MainActivity` plus actions `to.wim.clauder.action.NEW_NOTE` / `SESSIONS` (exist in `/home/user/clauder` `shortcuts/AppLaunch.kt:18-19`), `notion.local.id.OPEN_NOTION_AI`.
