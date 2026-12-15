package com.youssef.sitara.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.tube.MatchConfidence
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.data.tube.TitleMatch
import com.youssef.sitara.data.tube.TubeSite
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which step of the playback chain failed, so the screen can say so. */
enum class PlayStep { RESOLVE, EMBED, SHELL, PLAYER }

sealed interface PlayerUiState {
    data object Loading : PlayerUiState

    /** The app's own player, on a stream resolved on device. */
    data class Native(
        val stream: ResolvedStream,
        val confidence: MatchConfidence,
        val title: String,
    ) : PlayerUiState

    /** The provider's player in a WebView, labelled as such. */
    data class Fallback(
        val url: String,
        val signed: Boolean,
        val reason: String,
        val title: String,
    ) : PlayerUiState

    data class Failed(val step: PlayStep, val detail: String) : PlayerUiState
}

/**
 * Resolves what to play, and remembers where he stopped.
 *
 * A catalogue row carries no tube address, so the view model searches the item's own site for
 * its title and lets [TitleMatch] decide. Only a confident hit plays natively; everything else
 * falls back to the provider's player, and the screen says which of the two is on.
 */
class PlayerViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow<PlayerUiState>(PlayerUiState.Loading)
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /** The catalogue record behind the watch page header, when there is one. */
    private val _watch = MutableStateFlow<Video?>(null)
    val watch: StateFlow<Video?> = _watch.asStateFlow()

    /** The grid under the watch screen, asked for fresh each time it opens. */
    private val _related = MutableStateFlow<List<Video>>(emptyList())
    val related: StateFlow<List<Video>> = _related.asStateFlow()

    /** The reference this player is on: `id:<catalogue id>` or `tube:<page address>`. */
    var ref: String = ""
        private set

    private var videoId = 0L
    private var pageUrl: String? = null

    fun load(id: Long) {
        videoId = id
        pageUrl = null
        ref = FeedQueue.refForId(id)
        viewModelScope.launch {
            val record = container.repository.video(id)
            _watch.value = record
            loadRelated(record)
        }
        resolve()
    }

    fun loadUrl(url: String) {
        pageUrl = url
        videoId = 0L
        _watch.value = null
        _related.value = emptyList()
        ref = FeedQueue.refForTube(url)
        resolve()
    }

    /**
     * A page picked at random for each open, so the same video does not show the same grid twice.
     * Anything already watched and the video itself are dropped by the repository.
     */
    private fun loadRelated(video: Video?) = viewModelScope.launch {
        _related.value = emptyList()
        relatedEnd = false
        if (video == null) return@launch
        val page = container.settings.relatedNextPage
        container.settings.relatedNextPage = if (page >= 6) 2 else page + 1
        val fromQueue = FeedQueue.refs()
            .mapNotNull { it.removePrefix("id:").toLongOrNull() }
            .toSet()
        _related.value = runCatching { container.repository.related(video, page, exclude = fromQueue) }
            .getOrDefault(emptyList())
    }

    private var relatedBusy = false
    private var relatedEnd = false

    /** The next page of the same query, appended, as he nears the bottom of the watch grid. */
    fun loadMoreRelated() {
        val video = _watch.value ?: return
        if (relatedBusy || relatedEnd) return
        relatedBusy = true
        viewModelScope.launch {
            val fromQueue = FeedQueue.refs().mapNotNull { it.removePrefix("id:").toLongOrNull() }.toSet()
            // A page with nothing new is not an answer: walk on, up to five pages.
            var attempts = 0
            var added = 0
            while (attempts < 5) {
                val page = container.settings.relatedNextPage
                container.settings.relatedNextPage = if (page >= 6) 2 else page + 1
                val more = runCatching {
                    container.repository.related(video, page, exclude = fromQueue)
                }.getOrDefault(emptyList())
                val before = _related.value.size
                _related.value = (_related.value + more).distinctBy { it.id }
                added = _related.value.size - before
                if (added > 0 || more.isEmpty()) break
                attempts += 1
            }
            if (added == 0) relatedEnd = true
            relatedBusy = false
        }
    }

    fun currentVideoId(): Long = videoId

    fun currentPageUrl(): String? = pageUrl

    fun retry() {
        when {
            videoId != 0L -> load(videoId)
            pageUrl != null -> loadUrl(pageUrl!!)
        }
    }

    /** The next item in the list he opened the player from, or null at the end of it. */
    fun nextRef(): String? = FeedQueue.next(ref)

    fun resumePosition(): Long = if (ref.isEmpty()) 0L else container.progress.position(ref)

    fun savePosition(positionMs: Long, durationMs: Long) {
        if (ref.isNotEmpty()) container.progress.save(ref, positionMs, durationMs)
    }

    var speed: Float
        get() = container.progress.speed
        set(value) {
            container.progress.speed = value
        }

    /**
     * The labelled fallback, used when the native player cannot decode the stream it was given.
     * For a tube-only reference there is no provider embed to fall back to, so the screen keeps
     * the failure and its "open in browser" escape.
     */
    fun useProviderPlayer(reason: String) = viewModelScope.launch {
        if (videoId == 0L) {
            _state.value = PlayerUiState.Failed(PlayStep.PLAYER, reason)
            return@launch
        }
        val target = runCatching { container.repository.playTarget(videoId) }.getOrNull()
        _state.value = if (target == null) {
            PlayerUiState.Failed(PlayStep.EMBED, "get-embed")
        } else {
            PlayerUiState.Fallback(target.url, target.signed, reason, "")
        }
    }

    /** Remembered, because a device that cannot show the picture should not ask every time. */
    fun preferBrowser() {
        container.settings.openInBrowser = true
    }

    fun preferInApp() {
        container.settings.openInBrowser = false
    }

    fun reportFailure(step: PlayStep, detail: String) {
        _state.value = PlayerUiState.Failed(step, detail)
    }

    private fun resolve() = viewModelScope.launch {
        _state.value = PlayerUiState.Loading
        val tubeUrl = pageUrl
        if (tubeUrl != null) {
            val resolved = runCatching { container.tube.resolve(tubeUrl) }.getOrNull()
            _state.value = if (resolved == null) {
                PlayerUiState.Failed(PlayStep.RESOLVE, tubeUrl)
            } else {
                PlayerUiState.Native(resolved, MatchConfidence.EXACT_TITLE, "")
            }
            return@launch
        }

        val video = runCatching { container.repository.video(videoId) }.getOrNull()
        if (video != null) {
            val native = resolveNative(video)
            if (native != null) {
                runCatching { container.library.record(video) }
                _state.value = native
                return@launch
            }
        }

        val target = runCatching { container.repository.playTarget(videoId) }.getOrNull()
        _state.value = if (target == null) {
            PlayerUiState.Failed(PlayStep.EMBED, "get-embed")
        } else {
            PlayerUiState.Fallback(
                url = target.url,
                signed = target.signed,
                reason = if (video == null) "catalogue" else "no confident source",
                title = video?.title.orEmpty(),
            )
        }
    }

    /** The first site whose search returns a result the guard accepts. */
    private suspend fun resolveNative(video: Video): PlayerUiState.Native? {
        if (video.title.isBlank()) return null
        val performers = video.performers.map { it.name }
        for (site in TubeSite.entries) {
            val items = runCatching { container.tube.search(site, video.title) }.getOrDefault(emptyList())
            if (items.isEmpty()) continue
            val hit = TitleMatch.best(video.title, performers, video.durationSeconds, items) ?: continue
            val resolved = runCatching { container.tube.resolve(hit.first.pageUrl) }.getOrNull() ?: continue
            return PlayerUiState.Native(resolved, hit.second, video.title)
        }
        return null
    }
}
