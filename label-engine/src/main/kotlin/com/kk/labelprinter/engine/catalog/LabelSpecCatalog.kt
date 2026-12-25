package com.kk.labelprinter.engine.catalog

import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec

/** Catalog facade over the single-source-of-truth 11 predefined Niimbot label specs (Section 3.2). */
object LabelSpecCatalog {
    const val RECT_CORNER_RADIUS_MM: Float = 2.0f

    val all: List<LabelSpec>
        get() = LabelSpec.entries

    fun findById(id: String): LabelSpec? = LabelSpec.byId(id)

    fun requireById(id: String): LabelSpec = requireNotNull(findById(id)) {
        "Unknown labelSpecId: $id"
    }

    fun cornerRadiusMm(labelSpec: LabelSpec): Float = when (labelSpec.shape) {
        LabelShape.RECTANGULAR,
        LabelShape.SQUARE -> RECT_CORNER_RADIUS_MM
        LabelShape.ROUND -> labelSpec.widthMm / 2.0f
    }
}
