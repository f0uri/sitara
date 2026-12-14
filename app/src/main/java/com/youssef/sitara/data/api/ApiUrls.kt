package com.youssef.sitara.data.api

import com.youssef.sitara.data.repository.BrowseQuery
import java.net.URLEncoder

/**
 * Every address this app asks the provider for, in one pure object.
 *
 * The trailing slash is not cosmetic: each of these paths answers 301 without it, and OkHttp
 * turns a redirected POST into a GET, which would quietly break the embed call. So the slash is
 * part of the address here, and a unit test pins it.
 */
object ApiUrls {

    const val BASE = "https://adultembed.com/"

    fun browse(query: BrowseQuery): String =
        BASE + "api/database/browse/?" + query.toQueryString()

    fun video(id: Long): String = BASE + "api/videos/" + id + "/"

    fun embed(id: Long): String = BASE + "api/videos/" + id + "/get-embed/"

    fun taxonomy(
        kind: String,
        page: Int = 1,
        perPage: Int = 60,
        ordering: String = "popular",
        search: String? = null,
    ): String {
        val query = StringBuilder()
        query.append("page=").append(page)
        query.append("&per_page=").append(perPage)
        query.append("&ordering=").append(encode(ordering))
        if (!search.isNullOrBlank()) query.append("&search=").append(encode(search.trim()))
        return BASE + "api/taxonomy/" + kind + "/?" + query
    }

    fun metadata(type: String = "categories", limit: Int = 40): String =
        BASE + "api/database/metadata/?type=" + encode(type) + "&limit=" + limit

    /** The provider's permanent unsigned player, used when the signed call fails. */
    fun unsignedPlayer(id: Long): String = BASE + "player/embed/" + id + "/"

    private fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
