package com.youssef.sitara.data.api

import com.youssef.sitara.data.repository.BrowseQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** Which call failed, so a screen can name the failing step instead of showing nothing. */
enum class ApiStep { CATALOGUE, VIDEO, EMBED, TAXONOMY }

class SitaraApiException(
    val step: ApiStep,
    val code: Int,
    message: String,
) : IOException(message)

/**
 * AdultEmbed's public catalogue API. No key and no signup: every call carries X-Site-URL so the
 * provider can attribute the traffic, which is also what its terms ask for.
 *
 * Nothing here is cached. A player URL lives two hours and the token inside it ninety seconds,
 * so the only safe rule is to ask again on every play.
 */
class SitaraApi(
    private val client: OkHttpClient,
    private val siteUrl: String = SITE_URL,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    suspend fun browse(query: BrowseQuery): VideoPage =
        read(ApiStep.CATALOGUE, get(ApiUrls.browse(query))) {
            json.decodeFromString<VideoPage>(it)
        }

    suspend fun video(id: Long): Video =
        read(ApiStep.VIDEO, get(ApiUrls.video(id))) { json.decodeFromString<Video>(it) }

    /** Signed embed for one video. POST, because the provider signs per call. */
    suspend fun embed(id: Long): Embed {
        val request = Request.Builder()
            .url(ApiUrls.embed(id).toHttpUrl())
            .post(EMPTY_JSON.toRequestBody(JSON_MEDIA))
            .header("X-Site-URL", siteUrl)
            .header("Accept", "application/json")
            .build()
        return read(ApiStep.EMBED, request) { json.decodeFromString<Embed>(it) }
    }

    suspend fun taxonomy(
        kind: String,
        page: Int = 1,
        perPage: Int = 60,
        search: String? = null,
        ordering: String = "popular",
    ): TermPage = read(
        ApiStep.TAXONOMY,
        get(ApiUrls.taxonomy(kind, page, perPage, ordering, search))
    ) { json.decodeFromString<TermPage>(it) }

    /** Top terms by usage in one call — the home screen's category strip. */
    suspend fun metadata(type: String = "categories", limit: Int = 40): Metadata =
        read(ApiStep.TAXONOMY, get(ApiUrls.metadata(type, limit))) {
            json.decodeFromString<Metadata>(it)
        }

    private fun get(url: String): Request = Request.Builder()
        .url(url.toHttpUrl())
        .header("X-Site-URL", siteUrl)
        .header("Accept", "application/json")
        .build()

    private suspend fun <T> read(step: ApiStep, request: Request, decode: (String) -> T): T =
        withContext(Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw SitaraApiException(step, response.code, "HTTP ${response.code}")
                }
                try {
                    decode(body)
                } catch (e: Exception) {
                    throw SitaraApiException(step, response.code, "unreadable response: ${e.message}")
                }
            }
        }

    companion object {
        /** The provider attributes traffic to this string; it is also the app's own address. */
        const val SITE_URL = "https://github.com/f0uri/sitara"

        private const val EMPTY_JSON = "{}"
        private val JSON_MEDIA = "application/json".toMediaType()
    }
}
