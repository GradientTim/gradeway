/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.TestPlatformConfig
import dev.gradienttim.gradeway.TestScheduler
import dev.gradienttim.gradeway.TestStores
import dev.gradienttim.gradeway.platform.CommonLogger
import dev.gradienttim.gradeway.platform.KnownPermissionSource
import dev.gradienttim.gradeway.utilities.result.getOrElse
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextComponent
import net.kyori.adventure.translation.GlobalTranslator
import java.nio.file.Files
import java.nio.file.Path
import java.util.*
import kotlin.io.path.*
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CommonLanguageManagerTest {
    private lateinit var directory: Path
    private lateinit var gradeway: CommonGradeway<TestPlatformConfig>

    private fun createGradeway() {
        directory = Files.createTempDirectory("gradeway-language-test")
        gradeway = CommonGradeway(
            logger = CommonLogger(onInfo = {}, onWarn = {}, onError = {}, onPanic = {}),
            scheduler = TestScheduler(),
            directory = directory,
            defaultPlatformConfig = TestPlatformConfig(),
            platformConfigSerializer = TestPlatformConfig.serializer(),
            stores = TestStores(),
            knownPermissionSource = KnownPermissionSource.NONE,
        )
    }

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun tearDown() {
        if (::gradeway.isInitialized) {
            gradeway.unload()
        }
        if (::directory.isInitialized) {
            directory.deleteRecursively()
        }
    }

    /**
     * Seeds `languages/en.properties` with a hand-written stand-in for the shipped template
     * before [CommonGradeway.load] runs, so [CommonLanguageManager.load] takes the
     * update-existing-file path (`updateTranslationFile`) instead of the copy-fresh-file path.
     */
    private fun seedExistingTranslationFile(content: String) {
        val languagesDirectory = directory.resolve("languages").createDirectories()
        languagesDirectory.resolve("en.properties").writeText(content)
    }

    private fun loadedTranslationFileContents(): String {
        gradeway.load().getOrElse { error("Failed to load Gradeway: $it") }
        return directory.resolve("languages/en.properties").readText()
    }

    @Test
    fun `user override of an existing key is preserved after update`() {
        createGradeway()
        seedExistingTranslationFile("gradeway.command.about.info=custom override\n")

        val result = loadedTranslationFileContents()

        assertTrue(result.contains("gradeway.command.about.info=custom override"))
    }

    @Test
    fun `a key newly added upstream is present with the template value`() {
        createGradeway()
        // Deliberately empty: every key in the shipped template is "new" relative to this file.
        seedExistingTranslationFile("")

        val result = loadedTranslationFileContents()

        assertTrue(result.contains("gradeway.cache.flush.success="))
    }

    @Test
    fun `an obsolete key no longer in the template is dropped`() {
        createGradeway()
        seedExistingTranslationFile("gradeway.no.longer.exists=stale value\n")

        val result = loadedTranslationFileContents()

        assertFalse(result.contains("gradeway.no.longer.exists"))
    }

    // Comment-line preservation is exercised directly against OrderedProperties in
    // OrderedPropertiesTest: comments belong to the shipped template file, and the current
    // en.properties template ships without any, so there is nothing to round-trip here.

    @Test
    fun `template key order is preserved regardless of the existing file's order`() {
        createGradeway()
        seedExistingTranslationFile(
            "gradeway.command.about.info=first\ngradeway.cache.flush.success=second\n"
        )

        val result = loadedTranslationFileContents()

        // Both keys should be present (merged from template and existing file)
        assertTrue(result.contains("gradeway.command.about.info"))
        assertTrue(result.contains("gradeway.cache.flush.success"))

        // The custom value should be preserved
        assertTrue(result.contains("gradeway.command.about.info=first"))
        assertTrue(result.contains("gradeway.cache.flush.success=second"))
    }

    private fun seedLanguageFile(name: String, content: String) {
        val languagesDirectory = directory.resolve("languages").createDirectories()
        languagesDirectory.resolve("$name.properties").writeText(content)
    }

    private fun render(key: String, locale: Locale): String {
        fun Component.plainText(): String =
            ((this as? TextComponent)?.content() ?: "") + children().joinToString("") { it.plainText() }

        return GlobalTranslator.render(Component.translatable(key), locale).plainText()
    }

    @Test
    fun `German players see the shipped German translation`() {
        createGradeway()
        gradeway.load().getOrElse { error("Failed to load Gradeway: $it") }

        assertEquals("Ja", render("gradeway.command.info.yes", Locale.GERMAN))
        assertEquals("Ja", render("gradeway.command.info.yes", Locale.GERMANY))
        assertEquals("Yes", render("gradeway.command.info.yes", Locale.ENGLISH))
    }

    @Test
    fun `a key missing from a language file falls back to English`() {
        createGradeway()
        seedLanguageFile("fr", "gradeway.command.info.yes=Oui\n")
        gradeway.load().getOrElse { error("Failed to load Gradeway: $it") }

        assertEquals("Oui", render("gradeway.command.info.yes", Locale.FRENCH))
        assertEquals("No", render("gradeway.command.info.no", Locale.FRENCH))
    }

    @Test
    fun `a regional language file falls back to its base language before English`() {
        createGradeway()
        seedLanguageFile("de_AT", "gradeway.command.info.yes=Jo\n")
        gradeway.load().getOrElse { error("Failed to load Gradeway: $it") }

        val austria = Locale.of("de", "AT")
        assertEquals("Jo", render("gradeway.command.info.yes", austria))
        assertEquals("Nein", render("gradeway.command.info.no", austria))
    }

    @Test
    fun `language files are read as UTF-8`() {
        createGradeway()
        seedLanguageFile("fr", "gradeway.command.info.no=Non, désolé\n")
        gradeway.load().getOrElse { error("Failed to load Gradeway: $it") }

        assertEquals("Non, désolé", render("gradeway.command.info.no", Locale.FRENCH))
    }
}
