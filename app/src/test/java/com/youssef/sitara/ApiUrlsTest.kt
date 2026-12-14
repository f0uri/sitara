package com.youssef.sitara

import com.youssef.sitara.data.api.ApiUrls
import com.youssef.sitara.data.repository.BrowseQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The provider answers 301 on every path without its trailing slash, and OkHttp turns a
 * redirected POST into a GET — which would break the embed call silently. These tests pin the
 * slash on every address the app uses.
 */
class ApiUrlsTest {

    @Test
    fun everyAddressKeepsItsTrailingSlashBeforeTheQuery() {
        assertTrue(ApiUrls.browse(BrowseQuery()).startsWith("https://adultembed.com/api/database/browse/?"))
        assertEquals("https://adultembed.com/api/videos/7242203/", ApiUrls.video(7242203))
        assertEquals("https://adultembed.com/api/videos/7242203/get-embed/", ApiUrls.embed(7242203))
        assertTrue(ApiUrls.taxonomy("categories").startsWith("https://adultembed.com/api/taxonomy/categories/?"))
        assertTrue(ApiUrls.metadata().startsWith("https://adultembed.com/api/database/metadata/?"))
        assertEquals("https://adultembed.com/player/embed/7242203/", ApiUrls.unsignedPlayer(7242203))
    }

    @Test
    fun taxonomyCarriesItsPagingAndOrder() {
        val url = ApiUrls.taxonomy("performers", page = 2, perPage = 60, ordering = "name")
        assertTrue(url.contains("page=2"))
        assertTrue(url.contains("per_page=60"))
        assertTrue(url.contains("ordering=name"))
        assertFalse(url.contains("search="))
    }

    @Test
    fun aSearchTermIsEncoded() {
        val url = ApiUrls.taxonomy("performers", search = "cherry kiss")
        assertTrue(url.contains("search=cherry%20kiss"))
    }
}
