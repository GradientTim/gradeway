/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.nio.file.Path

/**
 * Interface for managing backup-related operations, including exporting and importing backup data.
 */
interface BackupManager {
    /**
     * Exports backup data.
     *
     * @return A GradewayResult containing an ExportError if the export operation fails,
     *         or a Path representing the exported backup on success.
     */
    fun export(): GradewayResult<Path, ExportError>

    /**
     * Imports backup data from the specified file.
     *
     * @param fileName The name of the file from which backup data will be imported.
     * @param wipe If true, the existing backup data will be wiped before importing.
     * @return Either an ImportError if the import operation fails, or Unit if the import is successful.
     */
    fun importBackup(fileName: String, wipe: Boolean): GradewayResult<Unit, ImportError>

    /**
     * Wipes the existing data and imports backup data from the specified file.
     *
     * @see importBackup
     */
    fun importBackup(fileName: String): GradewayResult<Unit, ImportError> = importBackup(fileName, true)

    sealed interface ExportError {
        object FileAlreadyExists : ExportError
        data class Unexpected(val throwable: Throwable) : ExportError
    }

    sealed interface ImportError {
        object FileNotFound : ImportError
        data class CorruptArchive(val throwable: Throwable) : ImportError
        data class UnsupportedFormatVersion(val version: Int, val supportedVersion: Int) : ImportError
        data class Unexpected(val throwable: Throwable) : ImportError
    }
}
