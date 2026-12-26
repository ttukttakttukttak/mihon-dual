package eu.kanade.tachiyomi.ui.reader.viewer.pager

import android.view.View
import android.view.ViewGroup
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderItemPair
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.util.system.createReaderThemeContext
import eu.kanade.tachiyomi.widget.ViewPagerAdapter
import tachiyomi.core.common.util.system.logcat

/**
 * Pager adapter used by this [viewer] to where [ViewerChapters] updates are posted.
 */
class PagerViewerAdapter(
    private val viewer: PagerViewer,
    private val pagerItems: PagerItems,
) : ViewPagerAdapter() {

    /**
     * List of currently set items.
     */
    val items: List<Any>
        get() = pagerItems.items

    private var lastDualPageActive: Boolean = viewer.isDualPageActive
    private var lastCenterSingle: Boolean = viewer.simplePaged.dualPageCenterSingle

    /**
     * Context that has been wrapped to use the correct theme values based on the
     * current app theme and reader background color
     */
    private var readerThemedContext = viewer.activity.createReaderThemeContext()

    /**
     * Updates this adapter with the given [chapters]. It handles setting a few pages of the
     * next/previous chapter to allow seamless transitions and inverting the pages if the viewer
     * has R2L direction.
     */
    fun setChapters(chapters: ViewerChapters, forceTransition: Boolean) {
        val dualPage = viewer.isDualPageActive
        lastDualPageActive = dualPage
        lastCenterSingle = viewer.simplePaged.dualPageCenterSingle
        val update = pagerItems.setChapters(
            chapters = chapters,
            forceTransition = forceTransition,
            currentPosition = viewer.pager.currentItem,
            dualPage = dualPage,
            offsetFirstPage = viewer.simplePaged.dualPageOffset,
        )
        notifyDataSetChanged()

        update.position?.let { viewer.pager.setCurrentItem(it, false) }

        // Will skip insert page otherwise
        update.insertPage?.let(viewer::moveToPage)
    }

    /**
     * Rebuilds items for updated dual-page settings and returns the target position for the current item.
     */
    fun rebuild(dualPage: Boolean, offsetFirstPage: Boolean): Int? {
        lastDualPageActive = dualPage
        lastCenterSingle = viewer.simplePaged.dualPageCenterSingle
        val update = pagerItems.rebuild(dualPage, offsetFirstPage, viewer.pager.currentItem)
        notifyDataSetChanged()
        return update?.position
    }

    /**
     * Marks [page] as a wide spread in dual-page mode and returns the update if items changed.
     */
    fun onWidePageDetected(page: ReaderPage): PagerItems.Update? {
        val update = pagerItems.markWidePage(page, viewer.pager.currentItem) ?: return null
        notifyDataSetChanged()
        return update
    }

    /**
     * Returns the amount of items of the adapter.
     */
    override fun getCount(): Int {
        return items.size
    }

    /**
     * Creates a new view for the item at the given [position].
     */
    override fun createView(container: ViewGroup, position: Int): View {
        return when (val item = items[position]) {
            is ReaderPage -> PagerPageHolder(readerThemedContext, viewer, item)
            is ReaderItemPair -> PagerPagePairHolder(readerThemedContext, viewer, item)
            is ChapterTransition -> PagerTransitionHolder(readerThemedContext, viewer, item)
            else -> throw NotImplementedError("Holder for ${item.javaClass} not implemented")
        }
    }

    /**
     * Returns the current position of the given [view] on the adapter.
     */
    override fun getItemPosition(view: Any): Int {
        if (lastDualPageActive != viewer.isDualPageActive ||
            lastCenterSingle != viewer.simplePaged.dualPageCenterSingle
        ) {
            return POSITION_NONE
        }
        if (view is PositionableView) {
            val position = items.indexOf(view.item)
            if (position != -1) {
                return position
            } else {
                logcat { "Position for ${view.item} not found" }
            }
        }
        return POSITION_NONE
    }

    fun onPageSplit(currentPage: Any?, newPage: InsertPage) {
        if (pagerItems.onPageSplit(currentPage, newPage)) {
            notifyDataSetChanged()
        }
    }

    fun cleanupPageSplit() {
        pagerItems.cleanupPageSplit()
        notifyDataSetChanged()
    }

    fun refresh() {
        readerThemedContext = viewer.activity.createReaderThemeContext()
    }
}
