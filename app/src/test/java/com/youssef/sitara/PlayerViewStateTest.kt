package com.youssef.sitara

import com.youssef.sitara.ui.player.BackAction
import com.youssef.sitara.ui.player.PlayerViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fullscreen escape, pinned. Every case here is one the phone could not get out of before:
 * a back press that jumped out of the player instead of leaving fullscreen, or a lock that
 * swallowed it.
 */
class PlayerViewStateTest {

    @Test
    fun `enter fullscreen then back leaves fullscreen and stays`() {
        val entered = PlayerViewState().enterFullscreen()
        assertTrue(entered.fullscreen)

        val (after, action) = entered.onBack()
        assertEquals(BackAction.EXIT_FULLSCREEN, action)
        assertFalse(after.fullscreen)
    }

    @Test
    fun `a second back press leaves the player`() {
        val (afterFullscreen, _) = PlayerViewState().enterFullscreen().onBack()
        val (after, action) = afterFullscreen.onBack()
        assertEquals(BackAction.LEAVE_PLAYER, action)
        assertEquals(afterFullscreen, after)
    }

    @Test
    fun `a menu inside fullscreen closes first, then fullscreen, then leaves`() {
        var state = PlayerViewState().enterFullscreen().openMenu()

        val first = state.onBack()
        assertEquals(BackAction.CLOSE_MENU, first.second)
        state = first.first
        assertTrue("fullscreen must survive closing the menu", state.fullscreen)
        assertFalse(state.menuOpen)

        val second = state.onBack()
        assertEquals(BackAction.EXIT_FULLSCREEN, second.second)
        state = second.first

        assertEquals(BackAction.LEAVE_PLAYER, state.onBack().second)
    }

    @Test
    fun `back on a locked player unlocks it and stays`() {
        val locked = PlayerViewState().lock()
        val (after, action) = locked.onBack()
        assertEquals(BackAction.UNLOCK, action)
        assertFalse(after.locked)
        assertEquals(BackAction.LEAVE_PLAYER, after.onBack().second)
    }

    @Test
    fun `back on a locked fullscreen player leaves fullscreen first`() {
        val state = PlayerViewState().enterFullscreen().lock()
        val (after, action) = state.onBack()
        assertEquals(BackAction.EXIT_FULLSCREEN, action)
        assertFalse(after.fullscreen)
        // The lock is a separate layer: it is still on, and the next press releases it.
        assertTrue(after.locked)
        assertEquals(BackAction.UNLOCK, after.onBack().second)
    }

    @Test
    fun `back in the ordinary case leaves the player`() {
        assertEquals(BackAction.LEAVE_PLAYER, PlayerViewState().onBack().second)
    }

    @Test
    fun `toggling fullscreen twice returns to where it started`() {
        val state = PlayerViewState().toggleFullscreen()
        assertTrue(state.fullscreen)
        assertFalse(state.toggleFullscreen().fullscreen)
    }

    @Test
    fun `opening fullscreen closes an open menu`() {
        val state = PlayerViewState().openMenu().enterFullscreen()
        assertTrue(state.fullscreen)
        assertFalse(state.menuOpen)
    }
}
