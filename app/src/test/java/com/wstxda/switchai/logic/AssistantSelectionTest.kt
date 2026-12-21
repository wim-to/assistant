package com.wstxda.switchai.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantSelectionTest {

    private val chatGpt = "chatgpt_assistant"
    private val chatGptNew = "chatgpt_new_chat_assistant"
    private val chatGptImages = "chatgpt_images_assistant"
    private val claude = "claude_assistant"
    private val claudeNew = "claude_new_chat_assistant"
    private val claudeCode = "claude_code_assistant"
    private val gemini = "gemini_assistant"
    private val grok = "grok_assistant"

    private val chatGptKeys = setOf(chatGpt, chatGptNew, chatGptImages)
    private val claudeKeys = setOf(claude, claudeNew, claudeCode)
    private val all = chatGptKeys + claudeKeys + gemini + grok

    private fun select(stored: StoredChoices = StoredChoices(), installed: Set<String> = all) =
        AssistantSelection(stored, installed) { it }

    private fun AssistantSelection.apps() = cards.map { it.first() }

    @Test
    fun `a fresh install uses the installed apps`() {
        val selection = select(installed = claudeKeys + gemini)
        assertEquals(claude, selection.main)
        assertEquals(listOf(claude, gemini), selection.picker)
        assertEquals(listOf(claude, gemini), selection.widget)
        assertEquals(listOf(gemini), selection.smallButtons())
    }

    @Test
    fun `a fresh install starts with ChatGPT when it is there`() {
        assertEquals(chatGpt, select(installed = all).main)
        assertEquals(chatGpt, select(installed = all).apps().first())
    }

    @Test
    fun `nothing installed gives empty lists`() {
        val selection = select(installed = emptySet())
        assertEquals(chatGpt, selection.main)
        assertTrue(selection.cards.isEmpty())
        assertTrue(selection.picker.isEmpty())
        assertTrue(selection.launcherShortcuts.isEmpty())
    }

    @Test
    fun `everything turned off stays off`() {
        val selection = select(StoredChoices(picker = emptyList(), widget = emptyList()))
        assertTrue(selection.picker.isEmpty())
        assertTrue(selection.widget.isEmpty())
    }

    @Test
    fun `changing the picker leaves a widget that was never chosen as it is`() {
        val before = select(StoredChoices(main = chatGpt, picker = listOf(chatGpt, claude)))
        val stored = before.togglePicker(gemini)
        val after = select(stored)
        assertEquals(before.widget, after.widget)
        assertTrue(gemini in after.picker)
        assertEquals(before.widget, select(after.togglePicker(claude)).widget)
    }

    @Test
    fun `the widget and the picker are switched apart`() {
        val start = StoredChoices(main = chatGpt, picker = listOf(claude), widget = listOf(gemini))
        val stored = select(start).toggleWidget(grok)
        assertEquals(listOf(claude), stored.picker)
        assertEquals(setOf(gemini, grok), stored.widget!!.toSet())
        assertEquals(listOf(gemini), select(stored).toggleWidget(grok).widget)
    }

    @Test
    fun `the main button can't be taken off the widget`() {
        val start = StoredChoices(main = chatGpt, picker = listOf(claude), widget = listOf(chatGpt))
        assertEquals(start, select(start).toggleWidget(chatGpt))
    }

    @Test
    fun `an uninstalled app is hidden and comes back where it was`() {
        val stored = StoredChoices(
            main = chatGpt,
            picker = listOf(chatGpt, claude, gemini),
            widget = listOf(chatGpt, claude, gemini),
            cardOrder = listOf(chatGpt, claude, gemini),
        )
        val without = select(stored, all - claudeKeys)
        assertEquals(listOf(chatGpt, gemini), without.picker)
        assertEquals(listOf(gemini), without.smallButtons())
        assertFalse(claude in without.launcherShortcuts)

        val edited = without.togglePicker(grok)
        assertEquals(listOf(chatGpt, claude, gemini, grok), select(edited).picker)
        val arranged = without.arrangeCards(listOf(chatGpt, grok, gemini))
        assertEquals(listOf(chatGpt, claude, grok, gemini), select(arranged).apps())
        assertEquals(listOf(chatGpt, claude, gemini), select(arranged).picker)
    }

    @Test
    fun `without the main app the top card stands in until it is back`() {
        val stored = StoredChoices(main = chatGpt, cardOrder = listOf(chatGpt, gemini, claude, grok))
        val without = select(stored, all - chatGptKeys)
        assertEquals(gemini, without.main)
        assertEquals(gemini, without.apps().first())
        assertEquals(chatGpt, select(without.togglePicker(grok)).main)
        // Choosing another top card is a new choice, which lasts.
        val chosen = without.arrangeCards(listOf(claude, gemini, grok))
        assertEquals(claude, select(chosen).main)
        assertEquals(claude, select(chosen).apps().first())
    }

    @Test
    fun `switching a chip never changes the main button`() {
        val start = StoredChoices(main = chatGpt, picker = listOf(chatGpt, claude))
        assertEquals(chatGpt, select(select(start).togglePicker(chatGpt)).main)
    }

    @Test
    fun `the main card is on top even when the stored order says otherwise`() {
        val selection = select(StoredChoices(main = grok, cardOrder = listOf(claude, chatGpt, grok, gemini)))
        assertEquals(listOf(grok, claude, chatGpt, gemini), selection.apps())
    }

    @Test
    fun `dragging a card to the top makes it the main button and orders both lists`() {
        val start = StoredChoices(
            main = chatGpt, picker = listOf(chatGpt, claude), widget = listOf(chatGpt, claudeCode, claude),
            cardOrder = listOf(chatGpt, claude, gemini, grok),
        )
        val stored = select(start).arrangeCards(listOf(claude, chatGpt, gemini, grok))
        assertEquals(claude, stored.main)
        assertEquals(listOf(claude, chatGpt), stored.picker)
        assertEquals(listOf(claude, claudeCode, chatGpt), stored.widget)
    }

    @Test
    fun `the old main button stays on the widget when another takes its place`() {
        val start = StoredChoices(main = chatGpt, picker = listOf(claude), widget = listOf(gemini))
        val stored = select(start).arrangeCards(listOf(claude, chatGpt, gemini, grok))
        assertEquals(listOf(chatGpt, gemini), select(stored).smallButtons())
    }

    @Test
    fun `modes fold onto the main button and the rest stay small buttons`() {
        val selection = select(
            StoredChoices(main = chatGpt, widget = listOf(chatGpt, chatGptNew, chatGptImages, claudeNew))
        )
        assertEquals(listOf(chatGptNew, chatGptImages), selection.foldedModes)
        assertEquals(listOf(claudeNew), selection.smallButtons())
        assertEquals(listOf(chatGptImages, claudeNew), selection.smallButtons(maxModes = 1))
    }

    @Test
    fun `shortcuts start with the main button and follow the cards`() {
        val selection = select(
            StoredChoices(
                main = gemini, picker = listOf(claudeCode, claude, grok), widget = listOf(chatGpt),
                cardOrder = listOf(gemini, claude, chatGpt, grok),
            )
        )
        assertEquals(listOf(gemini, claude, claudeCode, chatGpt, grok), selection.launcherShortcuts)
    }

    @Test
    fun `a mode is named only next to another entry of its app`() {
        val selection = select()
        assertTrue(selection.needsMode(claudeCode, listOf(claude, claudeCode)))
        assertTrue(selection.needsMode(claudeCode, listOf(claudeNew, claudeCode)))
        assertFalse(selection.needsMode(claudeCode, listOf(chatGpt, claudeCode)))
        assertFalse(selection.needsMode(claude, listOf(claude, claudeCode)))
    }

    @Test
    fun `unknown and double keys are dropped`() {
        val selection = select(StoredChoices(main = "gone", picker = listOf("gone", claude, claude)))
        assertEquals(chatGpt, selection.main)
        assertEquals(listOf(claude), selection.picker)
    }
}
