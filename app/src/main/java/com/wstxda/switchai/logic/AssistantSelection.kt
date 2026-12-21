package com.wstxda.switchai.logic

import com.wstxda.switchai.utils.AssistantsMap

/** What is stored about the user's choices; null means never chosen. */
data class StoredChoices(
    val main: String? = null,
    val picker: List<String>? = null,
    val widget: List<String>? = null,
    val cardOrder: List<String> = emptyList(),
)

/**
 * The choices as the screens, the widget and the shortcuts show them: the stored ones, limited to
 * the assistants that are [installed]. The stored choices keep apps that are gone, so an app that
 * comes back is where it was.
 */
class AssistantSelection(
    private val stored: StoredChoices,
    val installed: Set<String>,
    private val nameOf: (String) -> String,
) {
    private val fullPicker: List<String>
    private val fullWidget: List<String>

    /** The widget's main button. Without its app, the first installed app stands in. */
    val main: String

    /** One group per installed app, the main button's app on top. */
    val cards: List<List<String>>

    init {
        val storedMain = stored.main?.takeIf { it in AssistantsMap.assistantActivity }
        val byOrder = AssistantGroups.group(
            installed,
            // Until the cards are arranged, apps follow their first place on the widget or in the picker.
            stored.cardOrder.ifEmpty {
                (stored.widget.orEmpty() + stored.picker.orEmpty()).map(AssistantGroups::appOf).distinct()
            },
            nameOf,
        )
        main = (storedMain ?: FALLBACK_MAIN).takeIf { it in installed }
            ?: byOrder.firstOrNull()?.first()
            ?: storedMain ?: FALLBACK_MAIN
        val (top, rest) = byOrder.partition { main in it }
        cards = top + rest
        fullPicker = known(stored.picker) ?: cards.map { it.first() }
        fullWidget = known(stored.widget) ?: fullPicker
    }

    val picker: List<String> = fullPicker.filter { it in installed }
    val widget: List<String> = fullWidget.filter { it in installed }

    /** Modes of the main assistant on the widget, such as Claude New chat, shown on its button. */
    val foldedModes: List<String> =
        widget.filter { AssistantsMap.assistantMode[it]?.first == main }.take(MAX_FOLDED_MODES)

    /**
     * The widget's small buttons: what it shows, without the main assistant and the modes folded
     * onto its button. A size with room for fewer round buttons ([maxModes]) keeps the other
     * modes as small buttons, so no mode chosen for the widget goes missing.
     */
    fun smallButtons(maxModes: Int = MAX_FOLDED_MODES): List<String> {
        val folded = foldedModes.take(maxModes)
        return widget.filterNot { it == main || it in folded }
    }

    /**
     * The assistants for the app icon's long-press menu: the main button, then everything on the
     * widget or in the picker, in the order of the cards.
     */
    val launcherShortcuts: List<String>
        get() {
            val order = cards.map { AssistantGroups.appOf(it.first()) }
            return (listOf(main) + widget + picker).distinct().filter { it in installed }.sortedWith(
                compareBy(
                    { if (it == main) -1 else order.indexOf(AssistantGroups.appOf(it)) },
                    { if (AssistantGroups.appOf(it) == it) 0 else 1 },
                )
            )
        }

    /** Whether [key] needs its mode shown to tell it from another entry of its app in [shown]. */
    fun needsMode(key: String, shown: Collection<String>): Boolean =
        key in AssistantsMap.assistantMode &&
            shown.any { it != key && AssistantGroups.appOf(it) == AssistantGroups.appOf(key) }

    /** The choices after switching [key] on or off for the widget. */
    fun toggleWidget(key: String): StoredChoices =
        if (key == main) stored else stored.copy(widget = arrange(fullWidget.toggle(key), stored.cardOrder))

    /**
     * The choices after switching [key] on or off for the picker. A widget that was never chosen
     * follows the picker, so what it shows now is stored first and stays as it is.
     */
    fun togglePicker(key: String): StoredChoices = stored.copy(
        picker = arrange(fullPicker.toggle(key), stored.cardOrder),
        widget = fullWidget,
    )

    /** The choices after arranging the cards as [apps]; the first entry of the top card is the main button. */
    fun arrangeCards(apps: List<String>): StoredChoices {
        val top = cards.firstOrNull { AssistantGroups.appOf(it.first()) == apps.firstOrNull() } ?: return stored
        val order = AssistantGroups.mergeOrder(stored.cardOrder, apps)
        return StoredChoices(
            // Dragging lower cards keeps a main button that is a mode or whose app is away.
            main = if (main in top) stored.main ?: main else top.first(),
            picker = arrange(fullPicker, order),
            // The main button shows as on the widget, so it stays there when another takes its place.
            widget = arrange(if (main in top) fullWidget else (fullWidget + main).distinct(), order),
            cardOrder = order,
        )
    }

    private fun arrange(keys: List<String>, order: List<String>): List<String> {
        val apps = order.ifEmpty { cards.map { AssistantGroups.appOf(it.first()) } }
        return AssistantGroups.arrange(keys, AssistantGroups.group(installed + keys, apps, nameOf))
    }

    private fun known(keys: List<String>?) =
        keys?.filter { it in AssistantsMap.assistantActivity }?.distinct()

    private fun List<String>.toggle(key: String) = if (key in this) this - key else this + key

    companion object {
        const val FALLBACK_MAIN = "chatgpt_assistant"

        /** How many modes of the main assistant can show as round buttons on its button. */
        const val MAX_FOLDED_MODES = 2
    }
}
