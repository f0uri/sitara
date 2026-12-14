package com.youssef.sitara.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One row of AdultEmbed's catalogue. The field names are the API's own; defaults are
 * generous because the provider adds fields without warning and one unexpected value must
 * never cost a whole page of results.
 */
@Serializable
data class Video(
    val id: Long = 0L,
    val title: String = "",
    val slug: String = "",
    val description: String = "",
    val thumbnail: String? = null,
    @SerialName("duration_seconds") val durationSeconds: Double = 0.0,
    val resolution: String = "",
    @SerialName("view_count") val viewCount: Int = 0,
    @SerialName("like_count") val likeCount: Int = 0,
    val rating: Int = 0,
    @SerialName("content_type") val contentType: String = "",
    val categories: List<Term> = emptyList(),
    val tags: List<Term> = emptyList(),
    val performers: List<Performer> = emptyList(),
    val studio: Studio? = null,
    @SerialName("primary_source_type") val primarySourceType: String = "",
    @SerialName("published_at") val publishedAt: String? = null,
) {
    val studioName: String? get() = studio?.name?.takeIf { it.isNotBlank() }

    val castLine: String
        get() = performers.joinToString(", ") { it.name }
}

@Serializable
data class Performer(
    val id: Long = 0L,
    val name: String = "",
    val slug: String = "",
    val bio: String = "",
    val verified: Boolean = false,
    @SerialName("video_count") val videoCount: Int = 0,
    val image: String? = null,
)

@Serializable
data class Studio(
    val id: Long = 0L,
    val name: String = "",
    val slug: String = "",
    @SerialName("network_name") val networkName: String? = null,
)

/** A category, tag, performer or studio row from /api/taxonomy/<kind>/. */
@Serializable
data class Term(
    val id: Long = 0L,
    val name: String = "",
    val slug: String = "",
    @SerialName("video_count") val videoCount: Int = 0,
    val description: String = "",
    val filter: String? = null,
    val image: String? = null,
    val logo: String? = null,
)

@Serializable
data class VideoPage(
    val count: Int = 0,
    val next: String? = null,
    val previous: String? = null,
    val results: List<Video> = emptyList(),
)

@Serializable
data class TermPage(
    val list: String = "",
    val count: Int = 0,
    val page: Int = 1,
    @SerialName("per_page") val perPage: Int = 0,
    val pages: Int = 0,
    val next: String? = null,
    val previous: String? = null,
    val results: List<Term> = emptyList(),
)

@Serializable
data class Metadata(
    val categories: List<Term> = emptyList(),
    val tags: List<Term> = emptyList(),
    val performers: List<Term> = emptyList(),
)

@Serializable
data class Embed(
    @SerialName("player_url") val playerUrl: String = "",
    @SerialName("video_id") val videoId: Long = 0L,
    val title: String = "",
    @SerialName("embed_code") val embedCode: String = "",
)
