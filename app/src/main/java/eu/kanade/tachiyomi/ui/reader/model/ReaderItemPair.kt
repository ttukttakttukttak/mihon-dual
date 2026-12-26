// Adapted from https://github.com/mis0suppe/mihon-ds
// Copyright Mihon DS Contributors, Apache-2.0
package eu.kanade.tachiyomi.ui.reader.model

/**
 * A pair of reader pages shown side-by-side in dual-page mode.
 */
data class ReaderItemPair(
    val first: ReaderPage,
    val second: ReaderPage? = null,
)
