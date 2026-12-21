package com.wstxda.switchai.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class AssistantsMapTest {

    private val manifest = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/AndroidManifest.xml")).documentElement

    private fun names(parent: String, tag: String): Set<String> {
        val inside = manifest.getElementsByTagName(parent).item(0) as Element
        val nodes = inside.getElementsByTagName(tag)
        return (0 until nodes.length).map { (nodes.item(it) as Element).getAttribute("android:name") }.toSet()
    }

    /** An app missing from the queries would always look uninstalled. */
    @Test
    fun `the manifest asks for exactly the supported apps`() {
        assertEquals(AssistantsMap.assistantPackage.values.toSet(), names("queries", "package"))
    }

    @Test
    fun `every assistant has a package and a declared activity`() {
        assertEquals(AssistantsMap.assistantActivity.keys, AssistantsMap.assistantPackage.keys)
        val declared = names("application", "activity")
        AssistantsMap.assistantActivity.values.forEach {
            assertTrue(it.name, it.name.removePrefix("com.wstxda.switchai") in declared)
        }
    }

    @Test
    fun `every mode is an assistant`() {
        assertTrue(AssistantsMap.assistantActivity.keys.containsAll(AssistantsMap.assistantMode.keys))
    }
}
