package com.coveninja.cove.desktop

import java.awt.event.KeyEvent
import kotlin.test.*

class GlobalFullscreenShortcutTest {
    @Test fun `F11 is consumed once per press without capturing player shortcuts`() {
        var toggles = 0
        val key = FullscreenKeyLatch { toggles++ }
        repeat(5) { assertTrue(key.handle(KeyEvent.KEY_PRESSED, KeyEvent.VK_F11)) }
        assertEquals(1,toggles)
        assertTrue(key.handle(KeyEvent.KEY_RELEASED,KeyEvent.VK_F11))
        key.handle(KeyEvent.KEY_PRESSED,KeyEvent.VK_F11)
        assertEquals(2,toggles)
        assertFalse(key.handle(KeyEvent.KEY_PRESSED,KeyEvent.VK_F))
        assertFalse(key.handle(KeyEvent.KEY_PRESSED,KeyEvent.VK_ESCAPE))
        key.reset()
        key.handle(KeyEvent.KEY_PRESSED,KeyEvent.VK_F11)
        assertEquals(3,toggles)
    }
}
