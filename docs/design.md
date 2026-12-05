# Design of Assistant

This app's own design choices. They apply to this app only (see CLAUDE.md, "Decisions stay in this repository"). Everything not covered here follows Material 3 (the material-design-3-ui skill).

Assistant is a fork of [SwitchAI](https://github.com/WSTxda/SwitchAI), built with Views and
XML preferences rather than Compose.

- Seed `#1FAA6B` (green), the icon's middle gradient stop. `values/colors.xml` and
  `values-night/colors.xml` hold the full tonal scheme, including the medium and high contrast
  sets, generated with Material Color Utilities (`SchemeTonalSpot`).
- Settings › Appearance has Theme (System / Light / Dark) and, on Android 12+, Dynamic color,
  off by default. Dynamic color is applied per activity in `SwitchAI.kt`.
- The launcher icon is a four-point sparkle on its own (lime `#8BD650` to green `#1FAA6B` to
  teal `#0B7C72`, top left to bottom right) on a white adaptive-icon background, by the owner's
  choice, without a white detail inside. The splash screen shows the same icon.
- Languages: English, Dutch, French, German, Spanish and Italian, plus the upstream
  translations (Arabic, Korean, Brazilian Portuguese, Russian, Turkish, Ukrainian).

## Subtext under settings rows

This app's rule for the supporting line under a settings row (Android's settings guidelines:
show the status, keep explanations brief, longer ones go elsewhere).

1. A row that holds a value (choice, text, time) shows the current value.
2. A row that opens another settings page shows that page's current state when it has a
   meaningful one (Settings › Assistants shows the main assistant, Appearance shows the theme).
   A page with no single state (Shortcuts) has no subtext. Never a list of what is inside the
   page and never a description of it.
3. A switch or action row gets subtext only for a consequence, where data goes, or a term people
   may not know: one short sentence, never restating the label or what tapping does.
4. A longer explanation goes in footer text below the row (the info row with the info icon in
   `preference_material_info_bottom`, as under "Set as digital assistant") or on the page the
   row opens, never under the row itself.

Kept as they are: the Dynamic color line from the shared wording, warnings and errors.

## Material 3 Expressive (2026-12-05)

The owner's choice for all of their Android apps: use the newest Material 3 Expressive parts,
experimental ones included. Here that means:

- Every app theme (`AppTheme.Base` in each `values*/themes.xml`) inherits from
  `Theme.Material3Expressive.*` instead of `Theme.Material3.*`, so buttons, switches, dialogs and
  sheets take the Expressive shapes and motion of Material Components 1.14. The medium contrast
  overlays already did.
- Loading in the assistant picker already uses the Expressive `LoadingIndicator`.
- Theme stays a list row that opens a dialog and shows the current value, per the subtext rule
  above; no connected button group in settings.
