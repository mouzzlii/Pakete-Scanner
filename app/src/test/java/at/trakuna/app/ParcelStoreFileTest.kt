package at.trakuna.app

import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelStoreFileTest {
    private fun tempDirectory(): File =
        File(System.getProperty("java.io.tmpdir"), "trakuna-store-test-${UUID.randomUUID()}").apply {
            check(mkdirs())
        }

    @Test
    fun migratesLegacyCacheFileToPersistentPrivateStorageWithoutDeletingBackup() {
        val root = tempDirectory()
        try {
            val cache = File(root, "cache").apply { mkdirs() }
            val files = File(root, "files").apply { mkdirs() }
            val legacy = File(cache, "trakuna-parcels-v2.txt")
            val content = "parcel-1\t31220879741\tGLS"
            legacy.writeText(content)

            val resolved = ParcelStoreFile.resolve(cache, files)

            assertEquals(File(files, "trakuna-parcels-v2.txt").canonicalPath, resolved.canonicalPath)
            assertEquals(content, resolved.readText())
            assertTrue("Legacy backup must remain available during migration", legacy.isFile)
            assertEquals(content, legacy.readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun persistentFileTakesPrecedenceOverLegacyCache() {
        val root = tempDirectory()
        try {
            val cache = File(root, "cache").apply { mkdirs() }
            val files = File(root, "files").apply { mkdirs() }
            File(cache, "trakuna-parcels-v2.txt").writeText("old")
            val persistent = File(files, "trakuna-parcels-v2.txt").apply { writeText("new") }

            val resolved = ParcelStoreFile.resolve(cache, files)

            assertEquals(persistent.canonicalPath, resolved.canonicalPath)
            assertEquals("new", resolved.readText())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun usesPersistentPrivateStorageForNewInstall() {
        val root = tempDirectory()
        try {
            val cache = File(root, "cache").apply { mkdirs() }
            val files = File(root, "files").apply { mkdirs() }

            val resolved = ParcelStoreFile.resolve(cache, files)

            assertEquals(File(files, "trakuna-parcels-v2.txt").canonicalPath, resolved.canonicalPath)
            assertEquals(false, resolved.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}