package eu.kanade.tachiyomi.ui.reader.viewer.pager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderItemPair
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.viewer.calculateChapterGap
import eu.kanade.tachiyomi.ui.reader.viewer.viewerItems

/**
 * Items of a pager, where [ViewerChapters] updates are posted, inverted when the pager [isReversed] reads right to
 * left. Wide pages split in two get an [InsertPage] for their second half in single-page mode, or stand alone in
 * dual-page mode.
 */
class PagerItems(private val isReversed: Boolean) {

    /**
     * List of currently set items.
     */
    var items: List<Any> by mutableStateOf(emptyList())
        private set

    /**
     * Holds preprocessed items so they don't get removed when changing chapter
     */
    private var preprocessed: List<InsertPage> = emptyList()

    /**
     * Pages known to be wide spreads in dual-page mode, keyed by (chapterId, pageIndex).
     */
    private val widePages: MutableSet<Pair<Long, Int>> = mutableSetOf()

    private var lastChapters: ViewerChapters? = null
    private var lastForceTransition: Boolean = false
    private var lastDualPage: Boolean = false
    private var lastOffsetFirstPage: Boolean = true

    var nextTransition: ChapterTransition.Next? = null
        private set

    var currentChapter: ReaderChapter? = null
        private set

    /**
     * Updates the items with the given [chapters] while the pager is at [currentPosition], and returns where it must
     * go next.
     */
    fun setChapters(
        chapters: ViewerChapters,
        forceTransition: Boolean,
        currentPosition: Int,
        dualPage: Boolean = false,
        offsetFirstPage: Boolean = true,
    ): Update {
        lastChapters = chapters
        lastForceTransition = forceTransition
        lastDualPage = dualPage
        lastOffsetFirstPage = offsetFirstPage

        val activeChapterIds = setOfNotNull(
            chapters.prevChapter?.chapter?.id,
            chapters.currChapter.chapter.id,
            chapters.nextChapter?.chapter?.id,
        )
        widePages.retainAll { (chapterId, _) -> chapterId in activeChapterIds }

        val currentAnchor = anchorOf(items.getOrNull(currentPosition))
        val (newItems, insertPageLastPage) = buildItems(chapters, forceTransition, dualPage, offsetFirstPage)

        currentChapter = chapters.currChapter
        nextTransition = ChapterTransition.Next(chapters.currChapter, chapters.nextChapter)

        val adjacentChapterIds = setOfNotNull(chapters.prevChapter?.chapter?.id, chapters.nextChapter?.chapter?.id)
        preprocessed = preprocessed.filter { it.chapter.chapter.id in adjacentChapterIds }
        items = newItems

        // The pager only follows the pages it has laid out, so before its first layout it would stay at the same
        // position while pages are added in front, e.g. the next chapter's in right to left, and land in another
        // chapter
        val position = findPositionOf(currentAnchor).takeIf { it != -1 && it != currentPosition }
        return Update(position, insertPageLastPage)
    }

    /**
     * Rebuilds the items for updated dual-page settings while preserving the item at [currentPosition].
     */
    fun rebuild(dualPage: Boolean, offsetFirstPage: Boolean, currentPosition: Int): Update? {
        lastDualPage = dualPage
        lastOffsetFirstPage = offsetFirstPage
        val chapters = lastChapters ?: return null

        val currentAnchor = anchorOf(items.getOrNull(currentPosition))
        val (newItems, _) = buildItems(chapters, lastForceTransition, dualPage, offsetFirstPage)
        items = newItems

        val position = findPositionOf(currentAnchor).takeIf { it != -1 }
        return Update(position, null)
    }

    /**
     * Marks [page] as a wide spread so it stands alone in dual-page mode. Returns null if nothing changed.
     */
    fun markWidePage(page: ReaderPage, currentPosition: Int): Update? {
        val key = page.chapter.chapter.id to page.index
        if (!widePages.add(key)) return null
        if (!lastDualPage) return null
        val chapters = lastChapters ?: return null

        val currentAnchor = anchorOf(items.getOrNull(currentPosition))
        val (newItems, _) = buildItems(chapters, lastForceTransition, lastDualPage, lastOffsetFirstPage)
        items = newItems

        val position = findPositionOf(currentAnchor).takeIf { it != -1 && it != currentPosition }
        return Update(position, null)
    }

    /**
     * Finds the adapter position of [target], matching pages inside a [ReaderItemPair] and transitions by identity.
     */
    fun findPositionOf(target: Any?): Int {
        if (target == null) return -1
        val exact = items.indexOf(target)
        if (exact != -1) return exact

        return when (target) {
            is ReaderPage -> items.indexOfFirst {
                it is ReaderItemPair && (it.first == target || it.second == target)
            }
            is ReaderItemPair -> findPositionOf(target.first)
            is ChapterTransition -> items.indexOfFirst {
                it is ChapterTransition &&
                    it::class == target::class &&
                    it.from.chapter.id == target.from.chapter.id &&
                    it.to?.chapter?.id == target.to?.chapter?.id
            }
            else -> -1
        }
    }

    /**
     * Adds [newPage], the second half of [currentPage], and returns whether the items changed.
     */
    fun onPageSplit(currentPage: Any?, newPage: InsertPage): Boolean {
        if (lastDualPage) return false
        if (currentPage !is ReaderPage) return false

        val currentIndex = items.indexOf(currentPage)

        // Put aside pages of an adjacent chapter until it becomes the current one, so they are not lost on the change
        if (currentPage.chapter.chapter.id != currentChapter?.chapter?.id) {
            val chapterId = newPage.chapter.chapter.id
            if (preprocessed.none { it.chapter.chapter.id == chapterId && it.index == newPage.index }) {
                preprocessed = preprocessed + newPage
            }
            return false
        }

        val placeAtIndex = if (isReversed) currentIndex else currentIndex + 1

        // It will enter a endless cycle of insert pages
        if (isReversed && placeAtIndex - 1 >= 0 && items[placeAtIndex - 1] is InsertPage) {
            return false
        }

        // Same here it will enter a endless cycle of insert pages
        if (items[placeAtIndex] is InsertPage) {
            return false
        }

        items = items.toMutableList().apply { add(placeAtIndex, newPage) }
        return true
    }

    fun cleanupPageSplit() {
        preprocessed = emptyList()
        items = items.filterNot { it is InsertPage }
    }

    private fun buildItems(
        chapters: ViewerChapters,
        forceTransition: Boolean,
        dualPage: Boolean,
        offsetFirstPage: Boolean,
    ): Pair<List<Any>, InsertPage?> {
        var insertPageLastPage: InsertPage? = null

        val newItems = if (dualPage) {
            buildDualPageItems(chapters, forceTransition, offsetFirstPage)
        } else {
            val currPages = chapters.currChapter.pages?.toMutableList()?.also { pages ->
                val lastPage = pages.last()

                // Insert preprocessed pages into current page list. Pages of the adjacent chapters are split too, and
                // placed by their index, so only this chapter's belong here.
                preprocessed.filter { it.chapter.chapter.id == chapters.currChapter.chapter.id }
                    .sortedByDescending { it.index }
                    .forEach { page ->
                        if (lastPage.index == page.index) {
                            insertPageLastPage = page
                        }
                        pages.add(page.index + 1, page)
                    }
            }
            viewerItems(chapters, forceTransition, currPages)
        }

        if (isReversed) {
            newItems.reverse()
        }

        return newItems to insertPageLastPage
    }

    private fun buildDualPageItems(
        chapters: ViewerChapters,
        forceTransition: Boolean,
        offsetFirstPage: Boolean,
    ): MutableList<Any> {
        val result = mutableListOf<Any>()

        val prevHasMissingChapters = calculateChapterGap(chapters.currChapter, chapters.prevChapter) > 0
        val nextHasMissingChapters = calculateChapterGap(chapters.nextChapter, chapters.currChapter) > 0

        chapters.prevChapter?.pages?.let { result.addAll(groupChapterPages(it, offsetFirstPage)) }

        if (prevHasMissingChapters || forceTransition || chapters.prevChapter?.state !is ReaderChapter.State.Loaded) {
            result.add(ChapterTransition.Prev(chapters.currChapter, chapters.prevChapter))
        }

        chapters.currChapter.pages?.let { result.addAll(groupChapterPages(it, offsetFirstPage)) }

        if (nextHasMissingChapters || forceTransition || chapters.nextChapter?.state !is ReaderChapter.State.Loaded) {
            result.add(ChapterTransition.Next(chapters.currChapter, chapters.nextChapter))
        }

        chapters.nextChapter?.pages?.let { result.addAll(groupChapterPages(it, offsetFirstPage)) }

        return result
    }

    private fun groupChapterPages(pages: List<ReaderPage>, offsetFirstPage: Boolean): List<Any> {
        val grouped = mutableListOf<Any>()
        var i = 0

        if (offsetFirstPage && pages.isNotEmpty()) {
            val cover = pages[0]
            grouped.add(if (cover.isWide()) cover else ReaderItemPair(cover))
            i = 1
        }

        while (i < pages.size) {
            val first = pages[i]
            if (first.isWide()) {
                grouped.add(first)
                i += 1
                continue
            }

            val second = pages.getOrNull(i + 1)
            if (second != null && !second.isWide()) {
                grouped.add(ReaderItemPair(first, second))
                i += 2
            } else {
                grouped.add(ReaderItemPair(first))
                i += 1
            }
        }

        return grouped
    }

    private fun ReaderPage.isWide(): Boolean = (chapter.chapter.id to index) in widePages

    private fun anchorOf(item: Any?): Any? = (item as? ReaderItemPair)?.first ?: item

    /**
     * Where the pager goes after the items change: to [position] to stay on the same item, then to [insertPage] at
     * the end of the chapter, which it would skip otherwise.
     */
    class Update(val position: Int?, val insertPage: InsertPage?)
}
