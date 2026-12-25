package com.kk.labelprinter.render

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import androidx.annotation.FontRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.res.ResourcesCompat
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.model.FontFamilyId
import java.util.concurrent.ConcurrentHashMap

/** Resolves a domain [FontFamilyId] and style flags to an Android [Typeface]. */
fun interface LabelTypefaceResolver {
    fun resolve(fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean): Typeface

    /**
     * Applies both the resolved [Typeface] and any synthetic bold/italic flags required when
     * a bundled font family (such as Patrick Hand) provides only a regular TTF file.
     */
    fun applyTextStyle(paint: TextPaint, fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean) {
        paint.typeface = resolve(fontFamily, isBold, isItalic)
        paint.isFakeBoldText = false
        paint.textSkewX = 0f
    }
}

/** Resolves a domain icon identifier to a monochrome vector [Drawable], or `null` if unavailable. */
fun interface LabelIconResolver {
    fun resolve(iconId: String): Drawable?
}

/** Fallback system typeface resolver used in pure unit tests without Android font resources. */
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

/** Empty icon resolver placeholder for tests that provide custom fake drawables. */
object EmptyLabelIconResolver : LabelIconResolver {
    override fun resolve(iconId: String): Drawable? = null
}

/** Loads and caches the 5 bundled SIL OFL font families from `res/font/`. */
class AndroidLabelTypefaceResolver(context: Context) : LabelTypefaceResolver {
    private val appContext: Context = context.applicationContext
    private val cache = ConcurrentHashMap<FontCacheKey, Typeface>()

    override fun resolve(fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean): Typeface {
        val key = FontCacheKey(
            fontFamily = fontFamily,
            isBold = isBold && fontFamily != FontFamilyId.PATRICK_HAND,
            isItalic = isItalic && fontFamily != FontFamilyId.PATRICK_HAND
        )
        return cache.getOrPut(key) {
            val fontResId = fontResFor(key.fontFamily, key.isBold, key.isItalic)
            ResourcesCompat.getFont(appContext, fontResId)
                ?: DefaultLabelTypefaceResolver.resolve(fontFamily, isBold, isItalic)
        }
    }

    override fun applyTextStyle(paint: TextPaint, fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean) {
        paint.typeface = resolve(fontFamily, isBold, isItalic)
        val usesSyntheticStyle = fontFamily == FontFamilyId.PATRICK_HAND
        paint.isFakeBoldText = usesSyntheticStyle && isBold
        paint.textSkewX = if (usesSyntheticStyle && isItalic) SYNTHETIC_ITALIC_SKEW_X else 0f
    }

    @FontRes
    private fun fontResFor(fontFamily: FontFamilyId, isBold: Boolean, isItalic: Boolean): Int {
        val resources = FAMILY_RESOURCES.getValue(fontFamily)
        return resources.resolveRes(isBold = isBold, isItalic = isItalic)
    }

    private data class FontFamilyResources(
        @FontRes val regular: Int,
        @FontRes val bold: Int,
        @FontRes val italic: Int,
        @FontRes val boldItalic: Int
    ) {
        @FontRes
        fun resolveRes(isBold: Boolean, isItalic: Boolean): Int = when {
            isBold && isItalic -> boldItalic
            isBold -> bold
            isItalic -> italic
            else -> regular
        }
    }

    private data class FontCacheKey(
        val fontFamily: FontFamilyId,
        val isBold: Boolean,
        val isItalic: Boolean
    )

    companion object {
        const val SYNTHETIC_ITALIC_SKEW_X: Float = -0.25f

        private val FAMILY_RESOURCES: Map<FontFamilyId, FontFamilyResources> = mapOf(
            FontFamilyId.ATKINSON_HYPERLEGIBLE to FontFamilyResources(
                regular = R.font.atkinson_regular,
                bold = R.font.atkinson_bold,
                italic = R.font.atkinson_italic,
                boldItalic = R.font.atkinson_bold_italic
            ),
            FontFamilyId.ROBOTO to FontFamilyResources(
                regular = R.font.roboto_regular,
                bold = R.font.roboto_bold,
                italic = R.font.roboto_italic,
                boldItalic = R.font.roboto_bold_italic
            ),
            FontFamilyId.NUNITO to FontFamilyResources(
                regular = R.font.nunito_regular,
                bold = R.font.nunito_bold,
                italic = R.font.nunito_italic,
                boldItalic = R.font.nunito_bold_italic
            ),
            FontFamilyId.MERRIWEATHER to FontFamilyResources(
                regular = R.font.merriweather_regular,
                bold = R.font.merriweather_bold,
                italic = R.font.merriweather_italic,
                boldItalic = R.font.merriweather_bold_italic
            ),
            FontFamilyId.PATRICK_HAND to FontFamilyResources(
                regular = R.font.patrick_hand_regular,
                bold = R.font.patrick_hand_regular,
                italic = R.font.patrick_hand_regular,
                boldItalic = R.font.patrick_hand_regular
            )
        )
    }
}

/** Resolves bundled monochrome food `VectorDrawable` resources by domain icon ID. */
class AndroidLabelIconResolver(context: Context) : LabelIconResolver {
    private val appContext: Context = context.applicationContext

    override fun resolve(iconId: String): Drawable? {
        val entry = LabelIconCatalog.findById(iconId) ?: return null
        return AppCompatResources.getDrawable(appContext, entry.drawableResId)
    }
}
