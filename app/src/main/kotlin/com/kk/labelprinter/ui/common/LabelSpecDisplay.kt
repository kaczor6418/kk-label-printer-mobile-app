package com.kk.labelprinter.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.kk.labelprinter.R
import com.kk.labelprinter.protocol.LabelShape
import com.kk.labelprinter.protocol.LabelSpec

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
