package com.coveninja.cove.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.win32.StdCallLibrary
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import kotlin.test.*
import kotlinx.coroutines.delay
import org.junit.Assume.assumeTrue

@Structure.FieldOrder("left", "top", "right", "bottom")
open class DiagnosisRect : Structure() {
    @JvmField var left = 0; @JvmField var top = 0; @JvmField var right = 0; @JvmField var bottom = 0
    override fun toString() = "[$left,$top,$right,$bottom]"
}
@Structure.FieldOrder("cbSize", "monitor", "work", "flags")
class DiagnosisMonitor : Structure() {
    @JvmField var cbSize = 0
    @JvmField var monitor = DiagnosisRect()
    @JvmField var work = DiagnosisRect()
    @JvmField var flags = 0
    init { cbSize = size() }
}
internal interface DiagnosisUser32 : StdCallLibrary {
    fun GetWindowLongW(window: Pointer, index: Int): Int
    fun SetWindowLongW(window: Pointer, index: Int, value: Int): Int
    fun GetWindowRect(window: Pointer, rect: DiagnosisRect): Boolean
    fun GetClientRect(window: Pointer, rect: DiagnosisRect): Boolean
    fun ClientToScreen(window: Pointer, point: FullscreenPoint): Boolean
    fun SetWindowPos(window: Pointer, after: Pointer?, x: Int, y: Int, width: Int, height: Int, flags: Int): Boolean
    fun MonitorFromWindow(window: Pointer, flags: Int): Pointer
    fun GetMonitorInfoW(monitor: Pointer, info: DiagnosisMonitor): Boolean
    fun IsIconic(window: Pointer): Boolean
}

/** Measures the pinned Compose/Skiko/JDK path before changing the product. */
class WindowsFullscreenDiagnosisTest {
    @Test fun `measure exclusive behaviour and same peer client geometry`() {
        assumeTrue("Set HONJI_FULLSCREEN_DIAGNOSIS=1", System.getenv("HONJI_FULLSCREEN_DIAGNOSIS") == "1")
        val api = Native.load("user32", DiagnosisUser32::class.java)
        val failure = AtomicReference<Throwable?>()
        val marker = Path.of(System.getenv("COVE_DATA_DIR")).resolve("native-diagnosis-ready.txt")
        val inspected = marker.resolveSibling("native-diagnosis-inspected.txt")
        val runId = java.util.UUID.randomUUID().toString()
        application(exitProcessOnExit = false) {
            val state = rememberWindowState(width = 800.dp, height = 500.dp)
            Window(onCloseRequest = ::exitApplication, state = state, title = "HONJI native fullscreen diagnosis") {
                var tick by remember { mutableStateOf(0) }
                LaunchedEffect(Unit) { while (true) { delay(250); tick++ } }
                Box(Modifier.fillMaxSize().background(Color(0xFF136B4C))) { BasicText("SAME WINDOW · live tick $tick") }
                LaunchedEffect(Unit) {
                    val focus = JFrame("HONJI isolated focus target")
                    val hwnd = Native.getWindowPointer(window)
                    var savedStyle: Int? = null
                    var savedExStyle = 0
                    var savedBounds: DiagnosisRect? = null
                    fun snapshot(stage: String) {
                        val outer = DiagnosisRect(); val client = DiagnosisRect()
                        check(api.GetWindowRect(hwnd, outer)); check(api.GetClientRect(hwnd, client))
                        println("WINDOW_DIAG $stage placement=${state.placement} exclusive=${window.graphicsConfiguration.device.fullScreenWindow === window} style=${Integer.toHexString(api.GetWindowLongW(hwnd,-16))} outer=$outer client=$client insets=${window.insets} iconic=${api.IsIconic(hwnd)} tick=$tick")
                    }
                    try {
                        delay(700)
                        snapshot("normal")
                        state.placement = WindowPlacement.Fullscreen
                        delay(800)
                        snapshot("existing_fullscreen")
                        focus.setSize(240,140); focus.setLocation(100,100); focus.isVisible = true; focus.toFront(); focus.requestFocus()
                        delay(700)
                        assertSame(focus, java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow)
                        snapshot("existing_focus_lost")
                        focus.isVisible = false
                        state.placement = WindowPlacement.Floating
                        delay(800)
                        window.extendedState = Frame.NORMAL
                        delay(400)
                        savedStyle = api.GetWindowLongW(hwnd,-16)
                        savedExStyle = api.GetWindowLongW(hwnd,-20)
                        savedBounds = DiagnosisRect().also { check(api.GetWindowRect(hwnd,it)) }
                        val monitor = DiagnosisMonitor().also { check(api.GetMonitorInfoW(api.MonitorFromWindow(hwnd,2),it)) }.monitor
                        api.SetWindowLongW(hwnd,-16,(savedStyle!! and 0x00CF0000.inv()) or Int.MIN_VALUE)
                        api.SetWindowLongW(hwnd,-20,savedExStyle and 0x00000300.inv())
                        check(api.SetWindowPos(hwnd,null,monitor.left,monitor.top,monitor.right-monitor.left,monitor.bottom-monitor.top,0x0020 or 0x0004 or 0x0010 or 0x4000))
                        delay(1200)
                        snapshot("same_peer_borderless")
                        assertEquals(hwnd,Native.getWindowPointer(window))
                        assertNull(window.graphicsConfiguration.device.fullScreenWindow)
                        val client = DiagnosisRect().also { check(api.GetClientRect(hwnd,it)) }
                        assertEquals(monitor.right-monitor.left,client.right)
                        assertEquals(monitor.bottom-monitor.top,client.bottom)
                        val before = tick
                        delay(600)
                        assertTrue(tick > before)
                        Files.writeString(marker,runId)
                        repeat(100) { if (!Files.exists(inspected) || Files.readString(inspected).trim() != runId) delay(300) }
                        focus.isVisible = true; focus.toFront(); focus.requestFocus()
                        delay(700)
                        assertSame(focus, java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow)
                        snapshot("same_peer_focus_lost")
                        assertFalse(api.IsIconic(hwnd))
                    } catch (error: Throwable) { failure.set(error) }
                    finally {
                        focus.dispose()
                        savedStyle?.let { api.SetWindowLongW(hwnd,-16,it); api.SetWindowLongW(hwnd,-20,savedExStyle) }
                        savedBounds?.let { api.SetWindowPos(hwnd,null,it.left,it.top,it.right-it.left,it.bottom-it.top,0x0020 or 0x0004 or 0x4000) }
                        exitApplication()
                    }
                }
            }
        }
        failure.get()?.let { throw it }
    }
}

