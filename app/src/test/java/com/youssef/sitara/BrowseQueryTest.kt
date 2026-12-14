package com.youssef.sitara

import com.youssef.sitara.data.repository.BrowseQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The query string is the whole contract with the provider's browse endpoint. These tests pin
 * the parameter names, the omission of blanks and the encoding, because a typo here is a silent
 * empty catalogue rather than an error.
 */
class BrowseQueryTest {

    @Test
    fun defaultQueryCarriesOrientationSortAndPaging() {
        val query = BrowseQuery().toQueryString()
        assertTrue(query.contains("orientation=all"))
        assertTrue(query.contains("sort=newest"))
        assertTrue(query.contains("page=1"))
        assertTrue(query.contains("page_size=24"))
    }

    @Test
    fun blankValuesAreLeftOut() {
        val query = BrowseQuery(search = "   ", contentType = "").toQueryString()
        assertFalse(query.contains("search="))
        assertFalse(query.contains("content_type="))
        assertFalse(query.contains("categories="))
    }

    @Test
    fun searchIsTrimmedAndSpacesArePercentEncoded() {
        val query = BrowseQuery(search = "  cherry kiss  ").toQueryString()
        assertTrue(query.contains("search=cherry%20kiss"))
    }

    @Test
    fun slugsAreJoinedWithCommas() {
        val query = BrowseQuery(categories = listOf("anal", "big-ass")).toQueryString()
        assertTrue(query.contains("categories=anal,big-ass"))
    }

    @Test
    fun nextPageOnlyMovesThePageNumber() {
        val first = BrowseQuery(search = "test", page = 1)
        val second = first.nextPage()
        assertEquals(2, second.page)
        assertEquals(first.search, second.search)
        assertEquals(first.orientation, second.orientation)
    }

    @Test
    fun changingAFilterGoesBackToPageOne() {
        val query = BrowseQuery(categories = listOf("anal"), page = 7)
        assertEquals(1, query.withCategories(listOf("big-ass")).page)
        assertEquals(1, query.withOrientation("gay").page)
        assertEquals(1, query.withSort("popular").page)
        assertEquals(1, query.withSearch("x").page)
    }

    @Test
    fun clearingKeepsSearchAndOrientationButDropsTheRest() {
        val query = BrowseQuery(
            search = "test",
            orientation = "gay",
            categories = listOf("anal"),
            sort = "longest",
            page = 4,
        ).cleared()
        assertEquals("test", query.search)
        assertEquals("gay", query.orientation)
        assertTrue(query.categories.isEmpty())
        assertEquals(BrowseQuery.SORT_NEWEST, query.sort)
        assertEquals(1, query.page)
        assertFalse(query.hasFilters)
    }

    @Test
    fun hasFiltersSeesACategory() {
        assertTrue(BrowseQuery(categories = listOf("anal")).hasFilters)
        assertFalse(BrowseQuery().hasFilters)
    }
}
