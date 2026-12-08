package com.princeofgiri.sharpac.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.LinearLayout
import com.princeofgiri.sharpac.R

/** Caps the remote body width so it stays phone-shaped on tablets. */
class MaxWidthLinearLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val maxWidthPx =
        resources.getDimensionPixelSize(R.dimen.body_max_width)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mode = MeasureSpec.getMode(widthMeasureSpec)
        val size = MeasureSpec.getSize(widthMeasureSpec)
        val width = if (mode == MeasureSpec.UNSPECIFIED) {
            maxWidthPx
        } else {
            minOf(size, maxWidthPx)
        }
        super.onMeasure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            heightMeasureSpec
        )
    }
}
