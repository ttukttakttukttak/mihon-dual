package eu.kanade.tachiyomi.ui.reader.viewer.pager

import eu.kanade.tachiyomi.ui.reader.model.ChapterTransition
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderItemPair
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tachiyomi.domain.chapter.model.Chapter

class PagerItemsTest {

    private fun createChapter(id: Long, number: Double, pageCount: Int): ReaderChapter {
        val chapter = Chapter.create().copy(
            id = id,
            number = number.toString(),
            name = "Ch $number",
        )
        return ReaderChapter(chapter).apply {
            val pages = List(pageCount) { index ->
                ReaderPage(index).also { it.chapter = this }
            }
            state = ReaderChapter.State.Loaded(pages)
        }
    }

    @Test
    fun `single page mode keeps pages ordered for L2R and R2L`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 4)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val l2r = PagerItems(isReversed = false)
        l2r.setChapters(chapters, forceTransition = false, currentPosition = 0, dualPage = false)
        assertEquals(
            listOf(
                ChapterTransition.Prev(curr, null),
                pages[0],
                pages[1],
                pages[2],
                pages[3],
                ChapterTransition.Next(curr, null),
            ),
            l2r.items,
        )

        val r2l = PagerItems(isReversed = true)
        r2l.setChapters(chapters, forceTransition = false, currentPosition = 0, dualPage = false)
        assertEquals(
            listOf(
                ChapterTransition.Next(curr, null),
                pages[3],
                pages[2],
                pages[1],
                pages[0],
                ChapterTransition.Prev(curr, null),
            ),
            r2l.items,
        )
    }

    @Test
    fun `dual page L2R with offset shows cover alone and pairs remaining pages`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 5)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(
            chapters = chapters,
            forceTransition = false,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = true,
        )

        assertEquals(
            listOf(
                ChapterTransition.Prev(curr, null),
                ReaderItemPair(pages[0]),
                ReaderItemPair(pages[1], pages[2]),
                ReaderItemPair(pages[3], pages[4]),
                ChapterTransition.Next(curr, null),
            ),
            items.items,
        )
    }

    @Test
    fun `dual page L2R without offset pairs starting from index zero`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 5)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(
            chapters = chapters,
            forceTransition = false,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = false,
        )

        assertEquals(
            listOf(
                ChapterTransition.Prev(curr, null),
                ReaderItemPair(pages[0], pages[1]),
                ReaderItemPair(pages[2], pages[3]),
                ReaderItemPair(pages[4]),
                ChapterTransition.Next(curr, null),
            ),
            items.items,
        )
    }

    @Test
    fun `dual page R2L reverses pair order while keeping first and second order`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 5)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = true)
        items.setChapters(
            chapters = chapters,
            forceTransition = false,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = true,
        )

        assertEquals(
            listOf(
                ChapterTransition.Next(curr, null),
                ReaderItemPair(pages[3], pages[4]),
                ReaderItemPair(pages[1], pages[2]),
                ReaderItemPair(pages[0]),
                ChapterTransition.Prev(curr, null),
            ),
            items.items,
        )
    }

    @Test
    fun `wide page stands alone and re-pairs following pages`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 6)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(
            chapters = chapters,
            forceTransition = false,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = true,
        )

        // Initially: [Prev, (0), (1,2), (3,4), (5), Next]
        // Viewing (1,2) at index 2; mark page 2 as wide
        val update = items.markWidePage(pages[2], currentPosition = 2)
        assertNotNull(update)

        assertEquals(
            listOf(
                ChapterTransition.Prev(curr, null),
                ReaderItemPair(pages[0]),
                ReaderItemPair(pages[1]),
                pages[2],
                ReaderItemPair(pages[3], pages[4]),
                ReaderItemPair(pages[5]),
                ChapterTransition.Next(curr, null),
            ),
            items.items,
        )
        // Position stayed at index 2 because anchor page 1 is still at index 2
        assertNull(update!!.position)

        // Duplicate detection returns null to avoid infinite loops
        assertNull(items.markWidePage(pages[2], currentPosition = 2))
    }

    @Test
    fun `wide cover with offset does not double offset following page`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 4)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(
            chapters = chapters,
            forceTransition = false,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = true,
        )

        val update = items.markWidePage(pages[0], currentPosition = 1)
        assertNotNull(update)
        assertEquals(
            listOf(
                ChapterTransition.Prev(curr, null),
                pages[0],
                ReaderItemPair(pages[1], pages[2]),
                ReaderItemPair(pages[3]),
                ChapterTransition.Next(curr, null),
            ),
            items.items,
        )
    }

    @Test
    fun `chapters pair independently and transitions are never paired`() {
        val prev = createChapter(id = 1L, number = 1.0, pageCount = 3)
        val curr = createChapter(id = 2L, number = 2.0, pageCount = 3)
        val next = createChapter(id = 3L, number = 3.0, pageCount = 2)
        val chapters = ViewerChapters(currChapter = curr, prevChapter = prev, nextChapter = next)

        val items = PagerItems(isReversed = false)
        items.setChapters(
            chapters = chapters,
            forceTransition = true,
            currentPosition = 0,
            dualPage = true,
            offsetFirstPage = false,
        )

        assertEquals(
            listOf(
                ReaderItemPair(prev.pages!![0], prev.pages!![1]),
                ReaderItemPair(prev.pages!![2]),
                ChapterTransition.Prev(curr, prev),
                ReaderItemPair(curr.pages!![0], curr.pages!![1]),
                ReaderItemPair(curr.pages!![2]),
                ChapterTransition.Next(curr, next),
                ReaderItemPair(next.pages!![0], next.pages!![1]),
            ),
            items.items,
        )
    }

    @Test
    fun `switching between single and dual page preserves position and excludes InsertPage`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 4)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(chapters, forceTransition = false, currentPosition = 0, dualPage = false)
        assertTrue(items.onPageSplit(pages[1], InsertPage(pages[1])))

        // Currently on page 2 (index 4: Prev, p0, p1, insert1, p2)
        val p2Index = items.findPositionOf(pages[2])
        assertEquals(4, p2Index)

        val toDual = items.rebuild(dualPage = true, offsetFirstPage = true, currentPosition = p2Index)
        assertNotNull(toDual)
        assertTrue(items.items.none { it is InsertPage })
        // [Prev, (0), (1,2), (3), Next] -> page 2 is in pair at index 2
        assertEquals(2, toDual!!.position)
        assertEquals(2, items.findPositionOf(pages[2]))
        assertEquals(2, items.findPositionOf(pages[1]))

        // Toggling offset off while on (1,2) keeps anchor page 1 visible -> (0,1) at index 1
        val toggleOffset = items.rebuild(dualPage = true, offsetFirstPage = false, currentPosition = 2)
        assertNotNull(toggleOffset)
        assertEquals(1, toggleOffset!!.position)
        assertEquals(ReaderItemPair(pages[0], pages[1]), items.items[1])

        // Switching back to single page keeps anchor page 0 visible -> index 1
        val toSingle = items.rebuild(dualPage = false, offsetFirstPage = false, currentPosition = 1)
        assertNotNull(toSingle)
        assertEquals(1, toSingle!!.position)
        assertEquals(pages[0], items.items[1])
    }

    @Test
    fun `onPageSplit is ignored in dual page mode`() {
        val curr = createChapter(id = 1L, number = 1.0, pageCount = 4)
        val pages = curr.pages!!
        val chapters = ViewerChapters(currChapter = curr, prevChapter = null, nextChapter = null)

        val items = PagerItems(isReversed = false)
        items.setChapters(chapters, forceTransition = false, currentPosition = 0, dualPage = true)
        assertEquals(false, items.onPageSplit(pages[1], InsertPage(pages[1])))
        assertTrue(items.items.none { it is InsertPage })
    }
}
