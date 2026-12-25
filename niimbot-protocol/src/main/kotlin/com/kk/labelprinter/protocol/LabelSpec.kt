package com.kk.labelprinter.protocol

/** Physical geometry shape of a supported Niimbot label roll. */
enum class LabelShape {
    RECTANGULAR,
    SQUARE,
    ROUND
}

/** Predefined catalog of all 11 supported Niimbot B1 / B1 Pro label sizes (Section 3.2). */
enum class LabelSpec(
    val widthMm: Int,
    val heightMm: Int,
    val shape: LabelShape
) {
    RECT_50X30(widthMm = 50, heightMm = 30, shape = LabelShape.RECTANGULAR),
    RECT_40X30(widthMm = 40, heightMm = 30, shape = LabelShape.RECTANGULAR),
    RECT_50X80(widthMm = 50, heightMm = 80, shape = LabelShape.RECTANGULAR),
    RECT_50X20(widthMm = 50, heightMm = 20, shape = LabelShape.RECTANGULAR),
    RECT_40X20(widthMm = 40, heightMm = 20, shape = LabelShape.RECTANGULAR),
    SQUARE_50X50(widthMm = 50, heightMm = 50, shape = LabelShape.SQUARE),
    SQUARE_40X40(widthMm = 40, heightMm = 40, shape = LabelShape.SQUARE),
    SQUARE_30X30(widthMm = 30, heightMm = 30, shape = LabelShape.SQUARE),
    ROUND_50(widthMm = 50, heightMm = 50, shape = LabelShape.ROUND),
    ROUND_41(widthMm = 41, heightMm = 41, shape = LabelShape.ROUND),
    ROUND_31(widthMm = 31, heightMm = 31, shape = LabelShape.ROUND)
    ;

    val id: String
        get() = name

    companion object {
        private val BY_ID: Map<String, LabelSpec> = entries.associateBy(LabelSpec::id)

        fun byId(id: String): LabelSpec? = BY_ID[id]
    }
}
