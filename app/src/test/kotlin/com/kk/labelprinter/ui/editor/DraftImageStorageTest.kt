package com.kk.labelprinter.ui.editor

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DraftImageStorageTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `given readable stream when imported then saves copy under draft_images directory`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val storage = FileDraftImageStorage(
            draftImagesDir = File(tempFolder.root, "draft_images"),
            ioDispatcher = dispatcher
        )
        val bytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

        val result = storage.importStream(openStream = { ByteArrayInputStream(bytes) })

        assertTrue(result.isSuccess)
        val savedFile = File(requireNotNull(result.getOrNull()))
        assertTrue(savedFile.exists())
        assertEqualsPathParent("draft_images", savedFile)
        assertArrayEquals(bytes, savedFile.readBytes())
    }

    @Test
    fun `given previous draft image in draft_images when deleted then removes file safely`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val draftDir = File(tempFolder.root, "draft_images")
        val storage = FileDraftImageStorage(draftImagesDir = draftDir, ioDispatcher = dispatcher)
        val importedPath = requireNotNull(
            storage.importStream { ByteArrayInputStream(byteArrayOf(1, 2, 3)) }.getOrNull()
        )
        val imported = File(importedPath)
        val outsideFile = tempFolder.newFile("external.png").apply { writeBytes(byteArrayOf(4, 5)) }

        storage.deleteIfOwned(imported.absolutePath)
        storage.deleteIfOwned(outsideFile.absolutePath)

        assertFalse(imported.exists())
        assertTrue(outsideFile.exists())
    }

    @Test
    fun `given failing stream when imported then returns failure result`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val storage = FileDraftImageStorage(
            draftImagesDir = File(tempFolder.root, "draft_images"),
            ioDispatcher = dispatcher
        )

        val result = storage.importStream(openStream = { throw IOException("stream broken") })

        assertTrue(result.isFailure)
    }

    @Test
    fun `given empty stream when imported then fails and leaves directory empty`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val draftDir = File(tempFolder.root, "draft_images")
        val storage = FileDraftImageStorage(draftImagesDir = draftDir, ioDispatcher = dispatcher)

        val result = storage.importStream(openStream = { ByteArrayInputStream(ByteArray(0)) })

        assertTrue(result.isFailure)
        assertTrue(draftDir.listFiles().orEmpty().isEmpty())
    }

    @Test(expected = CancellationException::class)
    fun `given cancelled stream read when imported then rethrows cancellation and cleans up`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val draftDir = File(tempFolder.root, "draft_images")
        val storage = FileDraftImageStorage(draftImagesDir = draftDir, ioDispatcher = dispatcher)

        try {
            storage.importStream(openStream = { throw CancellationException("cancelled") })
        } finally {
            assertTrue(draftDir.listFiles().orEmpty().isEmpty())
        }
    }

    private fun assertEqualsPathParent(expectedParentName: String, file: File) {
        val actualParent = file.parentFile?.name
        assertTrue(
            "Expected parent $expectedParentName, got $actualParent",
            actualParent == expectedParentName
        )
    }
}
