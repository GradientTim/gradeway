/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import arrow.core.Either
import arrow.core.raise.either
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.configs.GradewayConfig
import dev.gradienttim.gradeway.extensions.cleanUnusedKeys
import dev.gradienttim.gradeway.extensions.createDirectoryIfNotExists
import dev.gradienttim.gradeway.extensions.fillMissingKeys
import dev.gradienttim.gradeway.extensions.replacePositionalArguments
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.minimessage.translation.MiniMessageTranslationStore
import net.kyori.adventure.translation.GlobalTranslator
import java.nio.file.FileSystems
import java.nio.file.Path
import java.util.*
import kotlin.io.path.*

class CommonLanguageManager(val gradeway: CommonGradeway<*>) : LanguageManager {
    private val directory = gradeway.directory.createDirectoryIfNotExists(
        name = "languages",
        requiresRead = true,
        requiresWrite = true
    )
    private lateinit var translator: MiniMessageTranslationStore

    override fun load(): Either<Throwable, Unit> = either {
        try {
            saveResourceLanguages()

            translator = MiniMessageTranslationStore.create(Key.key("gradeway", "languages"), gradeway.miniMessage)
            val defaultLocale = gradeway.configs.gradewayEntry.config.defaultLocale
            translator.defaultLocale(
                defaultLocale.takeIf { it.isNotBlank() }?.let(::localeOf) ?: GradewayConfig.DEFAULT_LOCALE
            )

            val availableLocales = Locale.availableLocales().toList().toSet()
            val translations = directory.listDirectoryEntries("*.properties").mapNotNull { filePath ->
                val name = filePath.name.removeSuffix(".properties")
                val locale = localeOf(name)

                if (locale !in availableLocales) {
                    gradeway.logger.warn("Skipping registering locale '$name'. Locale is not available.")
                    return@mapNotNull null
                }

                locale to readTranslations(filePath)
            }.toMap()

            val fallbackEntries = translations[FALLBACK_LOCALE].orEmpty()
            translations.forEach { (locale, entries) ->
                val languageEntries = if (locale.country.isNotEmpty()) {
                    translations[Locale.of(locale.language)].orEmpty()
                } else {
                    emptyMap()
                }

                runCatching {
                    translator.registerAll(locale, fallbackEntries + languageEntries + entries)
                }
            }

            if (!GlobalTranslator.translator().addSource(translator)) {
                gradeway.logger.error("Failed to add MiniMessage translation store.")
            }
        } catch (throwable: Throwable) {
            raise(throwable)
        }
    }

    override fun unload(): Either<Throwable, Unit> = either {
        try {
            if (::translator.isInitialized) {
                GlobalTranslator.translator().removeSource(translator)
            }
        } catch (throwable: Throwable) {
            raise(throwable)
        }
    }

    override fun reload(): Either<Throwable, Unit> = either {
        unload()
            .onLeft { raise(it) }
            .onRight {
                load().bind()
            }
    }

    private fun saveResourceLanguages() {
        val uri = this::class.java.classLoader.getResource("languages")?.toURI()
            ?: error("No local language files found.")

        if (uri.scheme == "jar") {
            FileSystems.newFileSystem(uri, emptyMap<String, Any>()).use { fileSystem ->
                copyResourceLanguages(fileSystem.getPath("/languages"))
            }
        } else {
            copyResourceLanguages(uri.toPath())
        }
    }

    private fun copyResourceLanguages(languagesPath: Path) {
        languagesPath.listDirectoryEntries().filter { it.extension == "properties" }.forEach { path ->
            val translationFile = directory.resolve(path.name)
            if (translationFile.exists()) {
                updateTranslationFile(path, translationFile)
                return@forEach
            }
            saveResourceTranslationFile(path, translationFile)
        }
    }

    private fun saveResourceTranslationFile(source: Path, destination: Path) {
        source.inputStream().use { inputStream ->
            destination.outputStream().use { outputStream ->
                inputStream.transferTo(outputStream)
            }
        }
    }

    private fun updateTranslationFile(source: Path, destination: Path) {
        val templateProperties = Properties()
        val destinationProperties = Properties()

        source.bufferedReader(Charsets.UTF_8).use { templateProperties.load(it) }
        destination.bufferedReader(Charsets.UTF_8).use { destinationProperties.load(it) }

        val unusedKeysCount = destinationProperties.cleanUnusedKeys(templateProperties)
        val missingKeysCount = destinationProperties.fillMissingKeys(templateProperties)
        val outdatedKeysCount = destinationProperties.replacePositionalArguments(templateProperties)

        if (unusedKeysCount > 0 || missingKeysCount > 0 || outdatedKeysCount > 0) {
            gradeway.logger.info(
                "Updated translation file: ${destination.name}. " +
                        "Unused keys: $unusedKeysCount, missing keys: $missingKeysCount, " +
                        "outdated keys: $outdatedKeysCount"
            )

            destination.bufferedWriter(Charsets.UTF_8).use {
                destinationProperties.store(it, "Updated unused/missing/outdated keys")
            }
        }
    }

    private fun readTranslations(filePath: Path): Map<String, String> {
        val properties = Properties()
        filePath.bufferedReader(Charsets.UTF_8).use { properties.load(it) }
        return properties.entries.associate { (key, value) -> key.toString() to value.toString() }
    }

    companion object {
        /**
         * Locale whose shipped translation file is complete by definition; every other locale
         * falls back to it for keys it does not define.
         */
        val FALLBACK_LOCALE: Locale = Locale.ENGLISH

        /**
         * Parses a language file name or configured locale such as `de`, `pt_BR` or `pt-BR`.
         */
        fun localeOf(name: String): Locale = Locale.forLanguageTag(name.replace('_', '-'))
    }
}
