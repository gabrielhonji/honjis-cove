package com.coveninja.cove.desktop

import androidx.compose.ui.window.WindowPlacement
import kotlin.test.Test
import kotlin.test.assertEquals

class WindowsPlacementDecisionTest {
    @Test fun `native restored and maximized state wins over stale compose placement`() {
        assertEquals(WindowPlacement.Floating, windowPlacementForNative(1, WindowPlacement.Maximized))
        assertEquals(WindowPlacement.Maximized, windowPlacementForNative(3, WindowPlacement.Floating))
        assertEquals(WindowPlacement.Floating, windowPlacementForNative(2, WindowPlacement.Floating))
    }
}
