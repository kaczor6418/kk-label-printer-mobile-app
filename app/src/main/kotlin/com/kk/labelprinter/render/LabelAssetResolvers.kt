package com.kk.labelprinter.render

import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.kk.labelprinter.engine.model.FontFamilyId

/** Resolves a domain [FontFamilyId] and style flags to an Android [Typeface]. */
fun interface LabelTypefaceResolver {
    fun resolve(fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean): Typeface
}

/** Resolves a domain icon identifier to a monochrome vector [Drawable], or `null` if unavailable. */
fun interface LabelIconResolver {
    fun resolve(iconId: String): Drawable?
}

/** Fallback system typeface resolver used until bundled OFL font resources are added in `CP-08`. */
object DefaultLabelTypefaceResolver : LabelTypefaceResolver {
    override fun resolve(fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean): Typeface {
        val baseFamily = when (fontFamily) {
            FontFamilyId.MERRIWEATHER -> Typeface.SERIF
            FontFamilyId.ATKINSON_HYPERLEGIBLE,
            FontFamilyId.ROBOTO,
            FontFamilyId.NUNITO,
            FontFamilyId.PATRICK_HAND -> Typeface.SANS_SERIF
        }
        val style = when {
            isBold && isItalic -> Typeface.BOLD_ITALIC
            isBold -> Typeface.BOLD
            isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(baseFamily, style)
    }
}

/** Empty icon resolver placeholder until the 48+ vector food icons are bundled in `CP-08`. */
object EmptyLabelIconResolver : LabelIconResolver {
    override fun resolve(iconId: String): Drawable? = null
}
