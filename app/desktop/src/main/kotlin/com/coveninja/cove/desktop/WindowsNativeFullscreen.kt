package com.coveninja.cove.desktop

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.win32.StdCallLibrary
import java.awt.Frame

internal interface NativeFullscreenHost {
    val active: Boolean
    fun enter()
    fun exit()
}

@Structure.FieldOrder("left", "top", "right", "bottom")
internal open class FullscreenRect : Structure() {
    @JvmField var left = 0; @JvmField var top = 0; @JvmField var right = 0; @JvmField var bottom = 0
}
@Structure.FieldOrder("x", "y")
internal class FullscreenPoint : Structure() { @JvmField var x = 0; @JvmField var y = 0 }
@Structure.FieldOrder("length", "flags", "showCmd", "minPosition", "maxPosition", "normalPosition")
internal class FullscreenPlacement : Structure() {
    @JvmField var length = 0; @JvmField var flags = 0; @JvmField var showCmd = 0
    @JvmField var minPosition = FullscreenPoint(); @JvmField var maxPosition = FullscreenPoint()
    @JvmField var normalPosition = FullscreenRect()
    init { length = size() }
}
@Structure.FieldOrder("cbSize", "monitor", "work", "flags")
internal class FullscreenMonitor : Structure() {
    @JvmField var cbSize = 0; @JvmField var monitor = FullscreenRect()
    @JvmField var work = FullscreenRect(); @JvmField var flags = 0
    init { cbSize = size() }
}
internal interface FullscreenUser32 : StdCallLibrary {
    fun GetWindowLongW(window: Pointer, index: Int): Int
    fun SetWindowLongW(window: Pointer, index: Int, value: Int): Int
    fun GetWindowPlacement(window: Pointer, placement: FullscreenPlacement): Boolean
    fun SetWindowPlacement(window: Pointer, placement: FullscreenPlacement): Boolean
    fun ShowWindow(window: Pointer, command: Int): Boolean
    fun MonitorFromWindow(window: Pointer, flags: Int): Pointer
    fun GetMonitorInfoW(monitor: Pointer, info: FullscreenMonitor): Boolean
    fun SetWindowPos(window: Pointer, after: Pointer?, x: Int, y: Int, width: Int, height: Int, flags: Int): Boolean
}

/** Keep the existing HWND/Compose/GL surfaces. Compose's Windows fullscreen path
 * enters JDK exclusive mode, whose focus listener deliberately iconifies it.
 * WM_NCCALCSIZE after SWP_FRAMECHANGED updates the AWT peer's client insets. */
internal class WindowsNativeFullscreen(private val window: Frame, private val state: WindowState) : NativeFullscreenHost {
    private val api by lazy { Native.load("user32", FullscreenUser32::class.java) }
    private data class Previous(val style: Int, val exStyle: Int, val native: FullscreenPlacement,
        val placement: WindowPlacement, val size: DpSize, val position: WindowPosition, val awtBounds: java.awt.Rectangle)
    private var previous: Previous? = null
    override val active: Boolean get() = previous != null

    override fun enter() {
        if (active) return
        val hwnd = Native.getWindowPointer(window)
        val native = FullscreenPlacement().also { check(api.GetWindowPlacement(hwnd,it)) }
        val monitor = FullscreenMonitor().also { check(api.GetMonitorInfoW(api.MonitorFromWindow(hwnd,2),it)) }.monitor
        val logical = window.graphicsConfiguration.bounds
        // Native placement is authoritative if Compose has not yet observed a recent
        // restore/maximize event when F11 is pressed.
        val saved = Previous(api.GetWindowLongW(hwnd,-16),api.GetWindowLongW(hwnd,-20),native,windowPlacementForNative(native.showCmd,state.placement),state.size,state.position,java.awt.Rectangle(window.bounds))
        previous = saved
        try {
            Snapshot.withMutableSnapshot {
                state.placement = WindowPlacement.Floating
                state.position = WindowPosition.Absolute(logical.x.dp,logical.y.dp)
                state.size = DpSize(logical.width.dp,logical.height.dp)
            }
            if (window.extendedState and Frame.MAXIMIZED_BOTH != 0) api.ShowWindow(hwnd,9)
            api.SetWindowLongW(hwnd,-16,(saved.style and (0x00CF0000 or 0x01000000).inv()) or Int.MIN_VALUE)
            api.SetWindowLongW(hwnd,-20,saved.exStyle and 0x00000300.inv())
            check(api.SetWindowPos(hwnd,null,monitor.left,monitor.top,monitor.right-monitor.left,monitor.bottom-monitor.top,FRAME_CHANGED))
            window.invalidate(); window.validate(); window.repaint()
        } catch (error: Throwable) { runCatching { exit() }; throw error }
    }

    override fun exit() {
        val saved = previous ?: return
        val hwnd = Native.getWindowPointer(window)
        api.SetWindowLongW(hwnd,-16,saved.style)
        api.SetWindowLongW(hwnd,-20,saved.exStyle)
        Snapshot.withMutableSnapshot { state.position = saved.position; state.size = saved.size; state.placement = saved.placement }
        // Win32 restoration can leave AWT's cached bounds at the fullscreen size,
        // especially when restoring maximized. Compose then lays out below the taskbar
        // although the native client is correct. Restore the peer model before placement.
        window.bounds = saved.awtBounds
        check(api.SetWindowPlacement(hwnd,saved.native))
        check(api.SetWindowPos(hwnd,null,0,0,0,0,FRAME_CHANGED or 0x0001 or 0x0002))
        previous = null
        java.awt.EventQueue.invokeLater {
            if (!window.isDisplayable) return@invokeLater
            // Insets change after Win32 frame restoration without a Java resize event.
            // Notify the existing Compose/Skia peer after that native transition settles.
            window.dispatchEvent(java.awt.event.ComponentEvent(window, java.awt.event.ComponentEvent.COMPONENT_RESIZED))
            window.invalidate(); window.validate(); window.repaint()
        }
    }

    private companion object { const val FRAME_CHANGED = 0x0020 or 0x0004 or 0x0010 or 0x4000 }
}

internal fun windowPlacementForNative(showCmd: Int, fallback: WindowPlacement): WindowPlacement = when (showCmd) {
    1, 4, 5, 8, 9 -> WindowPlacement.Floating
    3 -> WindowPlacement.Maximized
    else -> fallback
}
