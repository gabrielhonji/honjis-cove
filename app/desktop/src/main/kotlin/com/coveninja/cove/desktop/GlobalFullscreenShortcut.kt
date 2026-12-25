package com.coveninja.cove.desktop

import com.coveninja.cove.ui.state.FullscreenController
import java.awt.KeyEventDispatcher
import java.awt.KeyboardFocusManager
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import javax.swing.SwingUtilities

/** One dispatcher per main window, before Compose/text fields/modal content. */
internal class GlobalFullscreenShortcut(
    private val window: Window,
    controller: FullscreenController,
) : AutoCloseable {
    private val manager = KeyboardFocusManager.getCurrentKeyboardFocusManager()
    private val key = FullscreenKeyLatch(controller::toggle)
    private val focus = object : WindowAdapter() {
        override fun windowLostFocus(event: WindowEvent) { key.reset() }
    }
    private val dispatcher = KeyEventDispatcher { event ->
        val source = event.component
        val owner = (source as? Window) ?: source?.let(SwingUtilities::getWindowAncestor) ?: manager.focusedWindow
        if (!belongsToMainWindow(owner)) false
        else key.handle(event.id, event.keyCode).also { if (it) event.consume() }
    }

    init {
        manager.addKeyEventDispatcher(dispatcher)
        window.addWindowFocusListener(focus)
    }

    private fun belongsToMainWindow(candidate: Window?): Boolean {
        var current = candidate
        while (current != null) {
            if (current === window) return true
            current = current.owner
        }
        return false
    }

    override fun close() {
        manager.removeKeyEventDispatcher(dispatcher)
        window.removeWindowFocusListener(focus)
        key.reset()
    }
}

internal class FullscreenKeyLatch(private val toggle: () -> Unit) {
    private var down = false
    fun reset() { down = false }
    fun handle(eventId: Int, code: Int): Boolean {
        if (code != KeyEvent.VK_F11) return false
        when (eventId) {
            KeyEvent.KEY_PRESSED -> if (!down) { down = true; toggle() }
            KeyEvent.KEY_RELEASED -> down = false
        }
        return true
    }
}
