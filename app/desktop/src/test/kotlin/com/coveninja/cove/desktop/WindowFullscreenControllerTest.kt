package com.coveninja.cove.desktop

import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowFullscreenControllerTest {
    @Test fun `native route never requests exclusive placement`() {
        val state = WindowState()
        val host = object : NativeFullscreenHost {
            override var active = false
            override fun enter() { active = true }
            override fun exit() { active = false }
        }
        val controller = WindowFullscreenController(state,host)
        controller.toggle()
        assertTrue(controller.isFullscreen.value)
        assertEquals(WindowPlacement.Floating,state.placement)
        controller.toggle()
        assertFalse(controller.isFullscreen.value)
    }
    @Test
    fun `fullscreen restores normal and maximized placement on repeated visits`() {
        val state = WindowState(placement = WindowPlacement.Maximized)
        val controller = WindowFullscreenController(state)
        for (previous in listOf(WindowPlacement.Maximized, WindowPlacement.Floating, WindowPlacement.Maximized)) {
            state.placement = previous
            controller.toggle()
            assertEquals(WindowPlacement.Fullscreen, state.placement)
            assertTrue(controller.isFullscreen.value)
            controller.toggle()
            assertEquals(previous, state.placement)
            assertFalse(controller.isFullscreen.value)
        }
    }

    @Test
    fun `starting fullscreen has a normal window fallback`() {
        val state = WindowState(placement = WindowPlacement.Fullscreen)
        val controller = WindowFullscreenController(state)
        controller.toggle()
        assertEquals(WindowPlacement.Floating, state.placement)
        assertFalse(controller.isFullscreen.value)
    }
}
