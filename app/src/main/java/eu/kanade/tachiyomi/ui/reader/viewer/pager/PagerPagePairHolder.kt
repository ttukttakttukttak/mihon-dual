// Adapted from https://github.com/mis0suppe/mihon-ds
// Copyright Mihon DS Contributors, Apache-2.0
package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.view.ViewGroup
import eu.kanade.tachiyomi.ui.reader.model.ReaderItemPair
import eu.kanade.tachiyomi.widget.ViewPagerAdapter

/**
 * ViewPager holder that displays one or two [ReaderPage]s side-by-side.
 */
@SuppressLint("ViewConstructor")
class PagerPagePairHolder(
    readerThemedContext: Context,
    val viewer: PagerViewer,
    val pair: ReaderItemPair,
) : SideBySideLayout(readerThemedContext), ViewPagerAdapter.PositionableView {

    override val item: Any
        get() = pair

    init {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )

        val isRtl = viewer is R2LPagerViewer
        val centerSingle = viewer.simplePaged.dualPageCenterSingle
        val second = pair.second

        fun flexParams() = ViewGroup.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT)

        if (second == null && centerSingle) {
            centerSingleChild = true
            addView(PagerPageHolder(readerThemedContext, viewer, pair.first), flexParams())
        } else if (isRtl) {
            if (second != null) {
                addView(PagerPageHolder(readerThemedContext, viewer, second), flexParams())
            } else {
                addView(View(context), flexParams())
            }
            addView(PagerPageHolder(readerThemedContext, viewer, pair.first), flexParams())
        } else {
            addView(PagerPageHolder(readerThemedContext, viewer, pair.first), flexParams())
            if (second != null) {
                addView(PagerPageHolder(readerThemedContext, viewer, second), flexParams())
            } else {
                addView(View(context), flexParams())
            }
        }
    }
}
