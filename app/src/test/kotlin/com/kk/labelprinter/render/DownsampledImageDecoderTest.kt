package com.kk.labelprinter.render

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DownsampledImageDecoderTest {
    @Test
    fun `given large 4000x3000 photo for 567x567 target when computing sample size then returns power of two`() {
        val sampleSize = DownsampledImageDecoder.calculateInSampleSize(
            sourceWidthPx = 4_000,
            sourceHeightPx = 3_000,
            maxTargetWidthPx = 567,
            maxTargetHeightPx = 567
        )

        assertTrue("Expected sampleSize >= 4, got $sampleSize", sampleSize >= 4)
        assertEquals("Expected power of two, got $sampleSize", 0, sampleSize and (sampleSize - 1))
        assertTrue(4_000 / sampleSize <= 567 * 2)
    }

    @Test
    fun `given small image within target dimensions when computing sample size then returns 1`() {
        val sampleSize = DownsampledImageDecoder.calculateInSampleSize(
            sourceWidthPx = 200,
            sourceHeightPx = 150,
            maxTargetWidthPx = 400,
            maxTargetHeightPx = 300
        )

        assertEquals(1, sampleSize)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given non positive target width when computing sample size then throws`() {
        DownsampledImageDecoder.calculateInSampleSize(
            sourceWidthPx = 100,
            sourceHeightPx = 100,
            maxTargetWidthPx = 0,
            maxTargetHeightPx = 100
        )
    }

    @Test
    fun `given large temp png file when decoded then downsamples safely and closes stream`() {
        val tempFile = File.createTempFile("kk_label_test_", ".png")
        try {
            val large = Bitmap.createBitmap(1_600, 1_200, Bitmap.Config.ARGB_8888)
            large.eraseColor(Color.GRAY)
            tempFile.outputStream().use { out ->
                large.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            large.recycle()

            val decoded = DownsampledImageDecoder.decodeFile(
                filePath = tempFile.absolutePath,
                maxTargetWidthPx = 400,
                maxTargetHeightPx = 300
            )
            assertNotNull(decoded)
            val bitmap = checkNotNull(decoded)
            try {
                assertTrue("Expected width <= 800, got ${bitmap.width}", bitmap.width <= 800)
                assertTrue("Expected height <= 600, got ${bitmap.height}", bitmap.height <= 600)
            } finally {
                bitmap.recycle()
            }
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun `given empty stream when decoding then returns null safely`() {
        val decoded = DownsampledImageDecoder.decodeStream(
            openStream = { ByteArrayInputStream(ByteArray(0)) },
            maxTargetWidthPx = 400,
            maxTargetHeightPx = 300
        )

        assertEquals(null, decoded)
    }
}
