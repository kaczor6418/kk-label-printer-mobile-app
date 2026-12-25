package com.kk.labelprinter.engine.layout

import com.kk.labelprinter.engine.model.ImageAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImageTransformEngineTest {
    @Test
    fun `given image attachment when nudged in all 4 directions then shifts by exact stepPx`() {
        val initial = ImageAttachment(localImagePath = "images/photo.png", scale = 1.5f, offsetX = 5f, offsetY = -3f)

        val up = ImageTransformEngine.nudge(initial, NudgeDirection.UP, stepPx = 10)
        val down = ImageTransformEngine.nudge(up, NudgeDirection.DOWN, stepPx = 25)
        val left = ImageTransformEngine.nudge(down, NudgeDirection.LEFT, stepPx = 10)
        val right = ImageTransformEngine.nudge(left, NudgeDirection.RIGHT, stepPx = 15)

        assertEquals(-13f, up.offsetY, 0.001f)
        assertEquals(5f, up.offsetX, 0.001f)
        assertEquals(12f, down.offsetY, 0.001f)
        assertEquals(-5f, left.offsetX, 0.001f)
        assertEquals(10f, right.offsetX, 0.001f)
        assertEquals(12f, right.offsetY, 0.001f)
        assertEquals(1.5f, right.scale, 0.001f)
    }

    @Test
    fun `given invalid nudge step when nudged then throws IllegalArgumentException`() {
        val initial = ImageAttachment(localImagePath = "images/photo.png")

        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.nudge(initial, NudgeDirection.UP, stepPx = 0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.nudge(initial, NudgeDirection.DOWN, stepPx = -10)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.nudge(initial, NudgeDirection.LEFT, stepPx = 101)
        }
    }

    @Test
    fun `given shifted image when centering or fitting then resets expected axes and scale`() {
        val shifted = ImageAttachment(localImagePath = "images/photo.png", scale = 2.4f, offsetX = 33f, offsetY = -44f)

        val centeredV = ImageTransformEngine.centerVertically(shifted)
        assertEquals(33f, centeredV.offsetX, 0.001f)
        assertEquals(0f, centeredV.offsetY, 0.001f)
        assertEquals(2.4f, centeredV.scale, 0.001f)

        val centeredH = ImageTransformEngine.centerHorizontally(shifted)
        assertEquals(0f, centeredH.offsetX, 0.001f)
        assertEquals(-44f, centeredH.offsetY, 0.001f)
        assertEquals(2.4f, centeredH.scale, 0.001f)

        val fitted = ImageTransformEngine.fitToLabel(shifted)
        assertEquals(0f, fitted.offsetX, 0.001f)
        assertEquals(0f, fitted.offsetY, 0.001f)
        assertEquals(1.0f, fitted.scale, 0.001f)
    }

    @Test
    fun `given landscape and portrait images when computing fit size then scales proportionally within canvas`() {
        val landscape = ImageTransformEngine.computeFitSizePx(
            imageWidthPx = 1200,
            imageHeightPx = 600,
            canvasWidthPx = 400,
            canvasHeightPx = 240
        )
        assertEquals(400f, landscape.widthPx, 0.01f)
        assertEquals(200f, landscape.heightPx, 0.01f)

        val portrait = ImageTransformEngine.computeFitSizePx(
            imageWidthPx = 400,
            imageHeightPx = 800,
            canvasWidthPx = 400,
            canvasHeightPx = 240
        )
        assertEquals(120f, portrait.widthPx, 0.01f)
        assertEquals(240f, portrait.heightPx, 0.01f)
    }

    @Test
    fun `given non positive image or canvas dimensions when computing fit size then throws IllegalArgumentException`() {
        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.computeFitSizePx(0, 100, 400, 240)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.computeFitSizePx(100, -1, 400, 240)
        }
        assertThrows(IllegalArgumentException::class.java) {
            ImageTransformEngine.computeFitSizePx(100, 100, 0, 240)
        }
    }

    @Test
    fun `given arbitrary zoom scale when withScale called then clamps to supported range`() {
        val initial = ImageAttachment(localImagePath = "images/photo.png")

        assertEquals(0.1f, ImageTransformEngine.withScale(initial, 0.01f).scale, 0.001f)
        assertEquals(5.0f, ImageTransformEngine.withScale(initial, 9.5f).scale, 0.001f)
        assertEquals(2.25f, ImageTransformEngine.withScale(initial, 2.25f).scale, 0.001f)
    }
}
