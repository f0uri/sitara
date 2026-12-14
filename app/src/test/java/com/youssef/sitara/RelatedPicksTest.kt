package com.youssef.sitara

import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.CatalogueRepository
import org.junit.Assert.assertEquals
import org.junit.Test

/** The watch grid's rules: no repeats, nothing watched, never the video he is on. */
class RelatedPicksTest {

    private fun video(id: Long) = Video(id = id, title = "v$id")

    @Test
    fun `themed results come before performer results`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = listOf(video(1), video(2)),
            byPerformer = listOf(video(3)),
            currentId = 99,
            watched = emptySet(),
            limit = 10,
        )
        assertEquals(listOf(1L, 2L, 3L), picks.map { it.id })
    }

    @Test
    fun `the video being watched is never in the grid`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = listOf(video(1), video(7)),
            byPerformer = listOf(video(7), video(2)),
            currentId = 7,
            watched = emptySet(),
            limit = 10,
        )
        assertEquals(listOf(1L, 2L), picks.map { it.id })
    }

    @Test
    fun `anything already watched is dropped`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = listOf(video(1), video(2)),
            byPerformer = listOf(video(3)),
            currentId = 99,
            watched = setOf(2L, 3L),
            limit = 10,
        )
        assertEquals(listOf(1L), picks.map { it.id })
    }

    @Test
    fun `a video that appears in both queries appears once`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = listOf(video(1), video(2)),
            byPerformer = listOf(video(2), video(3)),
            currentId = 99,
            watched = emptySet(),
            limit = 10,
        )
        assertEquals(listOf(1L, 2L, 3L), picks.map { it.id })
    }

    @Test
    fun `the limit is a hard ceiling`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = (1L..20L).map(::video),
            byPerformer = (21L..40L).map(::video),
            currentId = 99,
            watched = emptySet(),
            limit = 24,
        )
        assertEquals(24, picks.size)
        assertEquals(1L, picks.first().id)
    }

    @Test
    fun `nothing to show is an empty grid, not a crash`() {
        val picks = CatalogueRepository.relatedPicks(
            byTheme = emptyList(),
            byPerformer = emptyList(),
            currentId = 1,
            watched = emptySet(),
            limit = 24,
        )
        assertEquals(0, picks.size)
    }
}
