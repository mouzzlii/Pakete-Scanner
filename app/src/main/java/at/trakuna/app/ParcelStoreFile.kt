package at.trakuna.app

import java.io.File

/**
 * Resolves the durable local parcel-list file and migrates the former cache
 * file without deleting it. If migration fails, the legacy file remains in
 * use so existing parcel data is not hidden or discarded.
 */
internal object ParcelStoreFile {
    private const val FILE_NAME = "trakuna-parcels-v2.txt"

    fun resolve(cacheDirectory: File, filesDirectory: File): File {
        val persistent = File(filesDirectory, FILE_NAME)
        val legacy = File(cacheDirectory, FILE_NAME)

        if (persistent.isFile) return persistent
        if (!legacy.isFile) return persistent

        val migrated = runCatching {
            filesDirectory.mkdirs()
            legacy.copyTo(persistent, overwrite = false)
            persistent.isFile && persistent.length() == legacy.length()
        }.getOrDefault(false)

        return if (migrated) persistent else legacy
    }
}