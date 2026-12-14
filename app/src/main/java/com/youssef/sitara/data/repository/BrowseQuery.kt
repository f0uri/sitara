package com.youssef.sitara.data.repository

import java.net.URLEncoder

/**
 * One browse request, as data. The whole query string is built here and nowhere else, so the
 * unit test can prove what the app asks for without a network or an Android runtime.
 *
 * Parameter names and the values each accepts are AdultEmbed's own
 * (/api/database/browse/ in its openapi).
 */
data class BrowseQuery(
    val search: String = "",
    val orientation: String = ORIENTATION_ALL,
    val contentType: String = "",
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val performers: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val sort: String = SORT_NEWEST,
    val page: Int = 1,
    val pageSize: Int = DEFAULT_PAGE_SIZE,
) {
    fun toQueryString(): String {
        val parts = mutableListOf<String>()
        fun add(name: String, value: String?) {
            if (!value.isNullOrBlank()) parts.add(name + "=" + encode(value))
        }
        fun addJoined(name: String, values: List<String>) {
            if (values.isNotEmpty()) {
                parts.add(name + "=" + values.joinToString(",") { encode(it) })
            }
        }
        add("orientation", orientation)
        add("content_type", contentType)
        add("search", search.trim())
        // Slugs are encoded one by one and joined with a literal comma, so the provider reads
        // them as a list rather than as one encoded string.
        addJoined("categories", categories)
        addJoined("tags", tags)
        addJoined("performers", performers)
        addJoined("studios", studios)
        add("sort", sort)
        add("page", page.toString())
        add("page_size", pageSize.toString())
        return parts.joinToString("&")
    }

    fun nextPage(): BrowseQuery = copy(page = page + 1)

    fun withSearch(value: String): BrowseQuery = copy(search = value, page = 1)

    fun withOrientation(value: String): BrowseQuery = copy(orientation = value, page = 1)

    fun withSort(value: String): BrowseQuery = copy(sort = value, page = 1)

    fun withCategories(value: List<String>): BrowseQuery = copy(categories = value, page = 1)

    fun cleared(): BrowseQuery = copy(
        categories = emptyList(),
        tags = emptyList(),
        performers = emptyList(),
        studios = emptyList(),
        contentType = "",
        sort = SORT_NEWEST,
        page = 1,
    )

    /** True when anything narrows the catalogue beyond orientation and order. */
    val hasFilters: Boolean
        get() = categories.isNotEmpty() || tags.isNotEmpty() || performers.isNotEmpty() ||
            studios.isNotEmpty() || contentType.isNotBlank()

    companion object {
        const val DEFAULT_PAGE_SIZE = 24

        const val ORIENTATION_ALL = "all"
        const val ORIENTATION_STRAIGHT = "straight"
        const val ORIENTATION_GAY = "gay"
        const val ORIENTATION_TRANS = "trans"
        const val ORIENTATION_BI = "bi"

        const val SORT_NEWEST = "newest"
        const val SORT_TRENDING = "trending"
        const val SORT_POPULAR = "popular"
        const val SORT_LONGEST = "longest"

        const val CONTENT_SCENE = "scene"
        const val CONTENT_AMATEUR = "amateur"

        private fun encode(value: String): String =
            URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
