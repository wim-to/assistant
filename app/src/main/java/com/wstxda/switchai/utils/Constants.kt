package com.wstxda.switchai.utils

object Constants {

    // Preferences keys: digital assistant

    const val DIGITAL_ASSISTANT_SETUP_PREF_KEY = "digital_assistant_setup"
    const val DIGITAL_ASSISTANT_SELECT_PREF_KEY = "digital_assistant_select"

    // Preferences keys: appearance

    const val THEME_PREF_KEY = "select_theme"
    const val DYNAMIC_COLOR_PREF_KEY = "dynamic_color"

    // Preferences keys: selector


    // Preferences keys: accessibility

    const val ACCESSIBILITY_VIBRATION_PREF_KEY = "accessibility_vibration"
    const val PICKER_GRID_PREF_KEY = "picker_grid"

    // Preferences keys: shortcuts

    const val SHORTCUT_TILE_PREF_KEY = "shortcut_tile"
    const val SHORTCUT_WIDGET_PREF_KEY = "shortcut_widget"

    // Preferences keys: footer

    const val FOOTER_PREF_KEY = "footer"
    const val SOURCE_CODE_URL = "https://github.com/wim-to/assistant"

    // Entries on the main screen; each one navigates to its sub-screen.

    const val NAV_SHORTCUTS_PREF_KEY = "nav_shortcuts"
    const val NAV_APPEARANCE_PREF_KEY = "nav_appearance"

    // Theme values

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    // Assistant selector component values


    // Assistant selector RecyclerView/Adapter configurations

    const val VIEW_TYPE_CATEGORY_HEADER = 0
    const val VIEW_TYPE_ASSISTANT_ITEM = 1
    const val VIEW_TYPE_REORDER_TIP = 2

    /** Category keys for AssistantSelectorBottomSheet. */
    const val CAT_PINNED_ASSISTANTS_KEY = "pinned_assistants"

    /** The widget's own ordered assistants, apart from the picker's pins. */
    const val WIDGET_ASSISTANTS_KEY = "widget_assistants"
    const val WIDGET_SHORTCUTS_KEY = "widget_shortcuts"
    const val ASSISTANT_ORDER_KEY = "assistant_order"



    // Dialog / fragment tags

    const val ASSISTANT_MANAGER_DIALOG = "AssistantManagerDialog"
    const val DIGITAL_ASSISTANT_DIALOG = "DigitalAssistantSetupDialog"
    const val DIGITAL_ASSISTANT_SELECTOR_DIALOG = "AssistantSelectorBottomSheet"
    const val PREFERENCE_DIALOG = "PreferenceDialog"

    // Assistant widget

    const val EXTRA_ASSISTANT_KEY = "assistant_key"
    const val EXTRA_OPEN_PICKER = "open_picker"

    // SharedPreferences

    const val PREFS_NAME = "assistant_selector_prefs"

    /** Device-only state, left out of the backup. */
    const val DEVICE_PREFS_NAME = "device_state"
    const val INSTALLED_ASSISTANTS_KEY = "installed_assistants"
}
