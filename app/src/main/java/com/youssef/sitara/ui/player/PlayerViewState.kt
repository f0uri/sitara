package com.youssef.sitara.ui.player

/** What a back press does, in the order the layers nest. */
enum class BackAction {
    /** A menu was open: close it and stay. */
    CLOSE_MENU,

    /** The player is fullscreen: leave fullscreen and stay. */
    EXIT_FULLSCREEN,

    /** The controls are locked: unlock and stay. */
    UNLOCK,

    /** Nothing is open: leave the player. */
    LEAVE_PLAYER,
}

/**
 * The player's own state machine, kept free of Android so it can be tested without a device.
 *
 * The rule it enforces is the one that broke: back never jumps straight out of a fullscreen
 * player. It unwinds one layer at a time, menu first, then fullscreen, then the lock, and only
 * then leaves. Every layer that can be entered has exactly one way out, and leaving fullscreen
 * always reports it so the caller can release the rotation and put the system bars back.
 */
data class PlayerViewState(
    val fullscreen: Boolean = false,
    val menuOpen: Boolean = false,
    val locked: Boolean = false,
) {

    fun enterFullscreen(): PlayerViewState = copy(fullscreen = true, menuOpen = false)

    fun exitFullscreen(): PlayerViewState = copy(fullscreen = false)

    fun toggleFullscreen(): PlayerViewState =
        if (fullscreen) exitFullscreen() else enterFullscreen()

    fun openMenu(): PlayerViewState = copy(menuOpen = true)

    fun closeMenu(): PlayerViewState = copy(menuOpen = false)

    fun lock(): PlayerViewState = copy(locked = true, menuOpen = false)

    fun unlock(): PlayerViewState = copy(locked = false)

    /** One back press: the next state and what the caller has to do about it. */
    fun onBack(): Pair<PlayerViewState, BackAction> = when {
        menuOpen -> copy(menuOpen = false) to BackAction.CLOSE_MENU
        fullscreen -> copy(fullscreen = false) to BackAction.EXIT_FULLSCREEN
        locked -> copy(locked = false) to BackAction.UNLOCK
        else -> this to BackAction.LEAVE_PLAYER
    }
}
