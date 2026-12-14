package com.youssef.sitara.data.tube

import java.text.Normalizer

/** How sure the resolver is that a tube page is the item the catalogue named. */
enum class MatchConfidence { EXACT_TITLE, TITLE_AND_PERFORMER, NONE }

/**
 * The guard that stops a wrong video playing silently.
 *
 * A catalogue row has no tube address, so the app searches the item's own site for its title and
 * has to decide whether the best result really is that video. Only two answers are allowed to
 * play natively: the title matches exactly after normalisation, or the title matches and a
 * performer is named in the result. Whenever both runtimes are known they must agree to within
 * five seconds, which is what separates a video from a re-upload of it. Everything else is NONE
 * and plays in the labelled fallback.
 */
object TitleMatch {

    const val RUNTIME_TOLERANCE_SECONDS = 5

    fun normalise(value: String): String {
        val folded = Normalizer.normalize(value, Normalizer.Form.NFKD)
            .replace(Regex("""\p{Mn}+"""), "")
            .lowercase()
        return folded.replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")
    }

    fun confidence(
        catalogueTitle: String,
        performers: List<String>,
        durationSeconds: Double,
        candidate: TubeItem,
    ): MatchConfidence {
        val title = normalise(catalogueTitle)
        if (title.isEmpty()) return MatchConfidence.NONE
        val candidateText = normalise(candidate.title)
        if (candidateText.isEmpty()) return MatchConfidence.NONE

        val exact = candidateText == title
        val names = performers.map { normalise(it) }.filter { it.isNotEmpty() }
        val namesPerformer = names.any { candidateText.contains(it) }
        // Either the title is the whole of the result, or the result carries the title and names
        // a performer: "Title - Performer" is how a site usually prints it.
        if (!exact && !(candidateText.contains(title) && namesPerformer)) return MatchConfidence.NONE

        val known = durationSeconds > 0.0 && candidate.durationSeconds > 0
        if (known) {
            val difference = kotlin.math.abs(candidate.durationSeconds - durationSeconds)
            if (difference > RUNTIME_TOLERANCE_SECONDS) return MatchConfidence.NONE
        }

        return if (exact && !namesPerformer) MatchConfidence.EXACT_TITLE else MatchConfidence.TITLE_AND_PERFORMER
    }

    /** The best row that may play natively, with how it qualified. */
    fun best(
        catalogueTitle: String,
        performers: List<String>,
        durationSeconds: Double,
        candidates: List<TubeItem>,
    ): Pair<TubeItem, MatchConfidence>? =
        run {
            val qualified = candidates.mapNotNull { candidate ->
                val confidence = confidence(catalogueTitle, performers, durationSeconds, candidate)
                if (confidence == MatchConfidence.NONE) null else candidate to confidence
            }
            // The site's own ranking decides between equals; a named performer outranks a bare title.
            qualified.firstOrNull { it.second == MatchConfidence.TITLE_AND_PERFORMER }
                ?: qualified.firstOrNull()
        }
}
