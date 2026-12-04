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
