package com.whoosh.play

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Promises the repository makes that no compiler checks. */
class RepositoryTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").exists() }

    private val modules = listOf("app", "core", "games").map { File(root, it) }

    private fun files(vararg under: String) =
        modules.flatMap { it.walkTopDown().onEnter { dir -> dir.name != "build" }.toList() }
            .filter { file -> file.isFile && under.any { "/src/main/$it/" in file.path } }
            .map { it.relativeTo(root).path }

    @Test
    fun everyBundledFileHasAnEntryInTheNotices() {
        val notices = File(root, "THIRD_PARTY_NOTICES.md").readText()
        val listed = Regex("`([^`]+)`").findAll(notices).map { it.groupValues[1] }.toList()
        val missing = files("assets", "res/font").filter { file ->
            listed.none { it == file || (it.endsWith("/") && file.startsWith(it)) }
        }
        assertEquals("no licence entry in THIRD_PARTY_NOTICES.md", emptyList<String>(), missing)
    }

    @Test
    fun everyStringExistsInEnglishAndPersian() {
        val english = files("res/values").filter { it.endsWith("/strings.xml") }
        assertTrue("found no strings to check", english.isNotEmpty())
        for (path in english) {
            val persian = path.replace("/res/values/", "/res/values-fa/")
            assertEquals(path, strings(path), strings(persian))
        }
    }

    private fun strings(path: String): Set<String> {
        val file = File(root, path)
        if (!file.exists()) return emptySet()
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            .getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) }
            .filter { it.textContent.isNotBlank() }
            .map { it.attributes.getNamedItem("name").nodeValue }
            .toSet()
    }
}
