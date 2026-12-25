package com.kk.labelprinter.engine.catalog

import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class LabelSpecCatalogTest {
    @Test
    fun `given predefined catalog when listed then contains all 11 spec sizes with exact dimensions and shapes`() {
        val expected = listOf(
            ExpectedSpec("RECT_50X30", 50, 30, LabelShape.RECTANGULAR),
            ExpectedSpec("RECT_40X30", 40, 30, LabelShape.RECTANGULAR),
            ExpectedSpec("RECT_50X80", 50, 80, LabelShape.RECTANGULAR),
            ExpectedSpec("RECT_50X20", 50, 20, LabelShape.RECTANGULAR),
            ExpectedSpec("RECT_40X20", 40, 20, LabelShape.RECTANGULAR),
            ExpectedSpec("SQUARE_50X50", 50, 50, LabelShape.SQUARE),
            ExpectedSpec("SQUARE_40X40", 40, 40, LabelShape.SQUARE),
            ExpectedSpec("SQUARE_30X30", 30, 30, LabelShape.SQUARE),
            ExpectedSpec("ROUND_50", 50, 50, LabelShape.ROUND),
            ExpectedSpec("ROUND_41", 41, 41, LabelShape.ROUND),
            ExpectedSpec("ROUND_31", 31, 31, LabelShape.ROUND)
        )

        val actual = LabelSpecCatalog.all.map { spec ->
            ExpectedSpec(spec.id, spec.widthMm, spec.heightMm, spec.shape)
        }

        assertEquals(11, actual.size)
        assertEquals(expected, actual)
    }

    @Test
    fun `given known and unknown ids when looking up label spec then returns spec or null`() {
        assertSame(LabelSpec.ROUND_41, LabelSpecCatalog.findById("ROUND_41"))
        assertNull(LabelSpecCatalog.findById("UNKNOWN_99X99"))
        assertNull(LabelSpecCatalog.findById(""))
    }

    @Test
    fun `given valid id when requireById called then returns matching label spec`() {
        assertSame(LabelSpec.RECT_50X30, LabelSpecCatalog.requireById("RECT_50X30"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `given unknown id when requireById called then throws IllegalArgumentException`() {
        LabelSpecCatalog.requireById("MISSING_SPEC")
    }

    @Test
    fun `given label shapes when cornerRadiusMm queried then returns 2mm for rect and square and radius for round`() {
        assertEquals(2.0f, LabelSpecCatalog.cornerRadiusMm(LabelSpec.RECT_50X30), 0.001f)
        assertEquals(2.0f, LabelSpecCatalog.cornerRadiusMm(LabelSpec.SQUARE_40X40), 0.001f)
        assertEquals(25.0f, LabelSpecCatalog.cornerRadiusMm(LabelSpec.ROUND_50), 0.001f)
        assertEquals(20.5f, LabelSpecCatalog.cornerRadiusMm(LabelSpec.ROUND_41), 0.001f)
        assertEquals(15.5f, LabelSpecCatalog.cornerRadiusMm(LabelSpec.ROUND_31), 0.001f)
    }

    private data class ExpectedSpec(
        val id: String,
        val widthMm: Int,
        val heightMm: Int,
        val shape: LabelShape
    )
}
