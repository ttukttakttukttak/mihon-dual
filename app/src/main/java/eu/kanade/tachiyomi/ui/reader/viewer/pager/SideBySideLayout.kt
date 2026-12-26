// Adapted from https://github.com/mis0suppe/mihon-ds
// Copyright Mihon DS Contributors, Apache-2.0
package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

/**
 * Splits available width evenly across two columns so dual-page spreads stay 50/50
 * without LinearLayout weight collapsing issues.
 */
open class SideBySideLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : ViewGroup(context, attrs, defStyleAttr) {

    var centerSingleChild: Boolean = false

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(width, height)

        val visibleChildren = buildList {
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility != View.GONE) add(child)
            }
        }
        if (visibleChildren.isEmpty()) return

        val heightSpec = MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        if (width <= 0) {
            val zeroSpec = MeasureSpec.makeMeasureSpec(0, MeasureSpec.EXACTLY)
            visibleChildren.forEach { it.measure(zeroSpec, heightSpec) }
            return
        }

        // Always divide by 2 for 1 or 2 children so a lone side-aligned page stays half-width
        val columns = if (visibleChildren.size <= 2) 2 else visibleChildren.size
        val baseWidth = width / columns
        val remainder = width % columns

        visibleChildren.forEachIndexed { idx, child ->
            val w = baseWidth + if (idx < remainder) 1 else 0
            child.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), heightSpec)
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val visibleChildren = buildList {
            for (i in 0 until childCount) {
                val child = getChildAt(i)
                if (child.visibility != View.GONE) add(child)
            }
        }

        if (visibleChildren.size == 1 && centerSingleChild) {
            val child = visibleChildren[0]
            val childWidth = child.measuredWidth
            val startX = (width - childWidth) / 2
            child.layout(startX, 0, startX + childWidth, height)
            return
        }

        var currentX = 0
        for (child in visibleChildren) {
            val childWidth = child.measuredWidth
            child.layout(currentX, 0, currentX + childWidth, height)
            currentX += childWidth
        }
    }
}
