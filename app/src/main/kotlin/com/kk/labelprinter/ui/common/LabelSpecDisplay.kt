package com.kk.labelprinter.ui.common

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec

private const val MAX_CORNER_RADIUS_FRACTION: Float = 0.2f

/** Formats a [LabelSpec] using the localized Section 3.2 display convention (e.g. `50 × 30 mm (Prostokątna)`). */
@Composable
fun LabelSpec.localizedDisplayName(): String {
    val shapeName = when (shape) {
        LabelShape.RECTANGULAR -> stringResource(R.string.label_shape_rectangular)
        LabelShape.SQUARE -> stringResource(R.string.label_shape_square)
        LabelShape.ROUND -> stringResource(R.string.label_shape_round)
    }
    return when (shape) {
        LabelShape.ROUND -> "⌀ $widthMm mm ($shapeName)"
        LabelShape.RECTANGULAR,
        LabelShape.SQUARE -> "$widthMm × $heightMm mm ($shapeName)"
    }
}

/** Formats concise physical dimensions for gallery mismatch badges (e.g. `50 × 30 mm` or `⌀ 50 mm`). */
fun LabelSpec.shortDimensionsLabel(): String = when (shape) {
    LabelShape.ROUND -> "⌀ $widthMm mm"
    LabelShape.RECTANGULAR,
    LabelShape.SQUARE -> "$widthMm × $heightMm mm"
}

/** Resolves the Compose clip [Shape] matching [labelSpec] within `[maxWidth, maxHeight]`. */
fun resolveLabelComposeShape(labelSpec: LabelSpec, maxWidth: Dp, maxHeight: Dp): Shape =
    if (labelSpec.shape == LabelShape.ROUND) {
        CircleShape
    } else {
        val aspectRatio = labelSpec.widthMm.toFloat() / labelSpec.heightMm.toFloat()
        val fraction = (LabelSpecCatalog.cornerRadiusMm(labelSpec) / labelSpec.heightMm.toFloat())
            .coerceIn(0f, MAX_CORNER_RADIUS_FRACTION)
        val baseDim = if (maxWidth / aspectRatio <= maxHeight) maxWidth / aspectRatio else maxHeight
        RoundedCornerShape(baseDim * fraction)
    }
