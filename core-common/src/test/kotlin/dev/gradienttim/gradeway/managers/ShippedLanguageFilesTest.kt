/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import java.nio.file.Path
import java.util.*
import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Keeps every shipped language file (`languages/<locale>.properties`) in step with `en.properties`, the
 * reference file that defines which keys exist and which MiniMessage tags each message uses.
 */
class ShippedLanguageFilesTest {
    private val languagesDirectory: Path = this::class.java.classLoader.getResource("languages")
        ?.toURI()
        ?.toPath()
        ?: error("No shipped language files found.")

    private val referenceFile = languagesDirectory.resolve("en.properties")
    private val reference = load(referenceFile)

    private val translationFiles = languagesDirectory.listDirectoryEntries("*.properties")
        .filter { it != referenceFile }
        .sortedBy { it.name }

    private val allFiles = translationFiles + listOf(referenceFile)

    private fun load(file: Path): Map<String, String> {
        val properties = Properties()
        file.bufferedReader(Charsets.UTF_8).use { properties.load(it) }
        return properties.entries.associate { (key, value) -> key.toString() to value.toString() }
    }

    private fun tagsOf(value: String): Set<String> = TAG_PATTERN.findAll(value).map { it.value }.toSet()

    private fun assertNoProblems(problems: List<String>) {
        if (problems.isNotEmpty()) {
            fail(problems.joinToString(separator = "\n", prefix = "\n"))
        }
    }

    @Test
    fun `at least one translation besides English is shipped`() {
        assertTrue(translationFiles.isNotEmpty())
    }

    @Test
    fun `every shipped language file name is a known locale`() {
        val availableLocales = Locale.availableLocales().toList().toSet()
        val problems = allFiles.mapNotNull { file ->
            val name = file.name.removeSuffix(".properties")
            "${file.name}: '$name' is not an available locale"
                .takeIf { CommonLanguageManager.localeOf(name) !in availableLocales }
        }
        assertNoProblems(problems)
    }

    @Test
    fun `every shipped language file has exactly the keys of en properties`() {
        val problems = translationFiles.flatMap { file ->
            val keys = load(file).keys
            (reference.keys - keys).sorted().map { "${file.name}: missing key $it" } +
                    (keys - reference.keys).sorted().map { "${file.name}: extra key $it" }
        }
        assertNoProblems(problems)
    }

    @Test
    fun `every translated message uses the same tags and placeholders as en properties`() {
        val problems = translationFiles.flatMap { file ->
            load(file).mapNotNull { (key, value) ->
                val expected = tagsOf(reference[key] ?: return@mapNotNull null)
                val actual = tagsOf(value)
                if (expected == actual) return@mapNotNull null
                "${file.name}: $key - missing ${expected - actual}, unexpected ${actual - expected}"
            }
        }
        assertNoProblems(problems)
    }

    @Test
    fun `every translated message keeps the leading and trailing spaces of en properties`() {
        val problems = translationFiles.flatMap { file ->
            load(file).mapNotNull { (key, value) ->
                val expected = reference[key] ?: return@mapNotNull null
                val leadingMatches = expected.startsWith(' ') == value.startsWith(' ')
                val trailingMatches = expected.endsWith(' ') == value.endsWith(' ')
                if (leadingMatches && trailingMatches) return@mapNotNull null
                "${file.name}: $key - leading/trailing spaces differ from en.properties (use \\u0020)"
            }
        }
        assertNoProblems(problems)
    }

    @Test
    fun `no shipped language file defines a key twice`() {
        val problems = allFiles.flatMap { file ->
            file.readLines(Charsets.UTF_8)
                .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("!") }
                .map { it.substringBefore('=').trim() }
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys
                .sorted()
                .map { "${file.name}: duplicate key $it" }
        }
        assertNoProblems(problems)
    }

    private companion object {
        val TAG_PATTERN = Regex("<[^<>]+>")
    }
}
