package com.coveninja.cove.desktop

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.sun.jna.Native
import java.awt.KeyboardFocusManager
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JFrame
import kotlinx.coroutines.delay
import kotlin.test.*
import org.junit.Assume.assumeTrue

class WindowsNativeFullscreenTest {
    @Test fun `production controller preserves peer client focus and previous placement`() {
        assumeTrue(System.getenv("HONJI_WINDOW_TEST") == "1")
        val failure = AtomicReference<Throwable?>()
        val api = Native.load("user32", DiagnosisUser32::class.java)
        application(exitProcessOnExit = false) {
            val state = rememberWindowState(width = 800.dp, height = 500.dp)
            val controller = remember { WindowFullscreenController(state) }
            Window(onCloseRequest = ::exitApplication, state = state, title = "HONJI production fullscreen test") {
                DisposableEffect(window) { controller.attachWindow(window); onDispose { controller.detachWindow() } }
                var tick by remember { mutableStateOf(0) }
                LaunchedEffect(Unit) { while (true) { delay(100); tick++ } }
                var viewport by remember { mutableStateOf(IntSize.Zero) }
                Box(Modifier.fillMaxSize().onSizeChanged { viewport=it }) { BasicText("Original composition: $tick") }
                LaunchedEffect(Unit) {
                    val focus = JFrame("HONJI isolated focus target")
                    try {
                        delay(800)
                        val hwnd = Native.getWindowPointer(window)
                        for (placement in listOf(WindowPlacement.Floating, WindowPlacement.Maximized, WindowPlacement.Floating)) {
                            state.placement = placement
                            delay(800)
                            val before = DiagnosisRect().also { check(api.GetWindowRect(hwnd,it)) }
                            val clientBefore = DiagnosisRect().also { check(api.GetClientRect(hwnd,it)) }
                            val origin = FullscreenPoint().also { check(api.ClientToScreen(hwnd,it)) }
                            val work = DiagnosisMonitor().also { check(api.GetMonitorInfoW(api.MonitorFromWindow(hwnd,2),it)) }.work
                            println("MAXIMIZE_DIAG viewport=$viewport client=$clientBefore placement=$placement clientBottom=${origin.y+clientBefore.bottom} workBottom=${work.bottom} bounds=${window.bounds} maximizedBounds=${window.maximizedBounds}")
                            if (placement == WindowPlacement.Maximized) assertTrue(origin.y+clientBefore.bottom <= work.bottom,"Maximized client overlaps taskbar")
                            val oldTick = tick
                            controller.toggle()
                            delay(1000)
                            assertTrue(controller.isFullscreen.value)
                            assertEquals(hwnd,Native.getWindowPointer(window))
                            assertNull(window.graphicsConfiguration.device.fullScreenWindow)
                            val monitor = DiagnosisMonitor().also { check(api.GetMonitorInfoW(api.MonitorFromWindow(hwnd,2),it)) }.monitor
                            val client = DiagnosisRect().also { check(api.GetClientRect(hwnd,it)) }
                            assertEquals(monitor.right-monitor.left,client.right)
                            assertEquals(monitor.bottom-monitor.top,client.bottom)
                            assertEquals(0,window.insets.top)
                            assertTrue(tick > oldTick)
                            focus.setSize(240,140); focus.setLocation(100,100); focus.isVisible=true; focus.toFront(); focus.requestFocus()
                            delay(500)
                            assertSame(focus,KeyboardFocusManager.getCurrentKeyboardFocusManager().focusedWindow)
                            assertFalse(api.IsIconic(hwnd))
                            focus.isVisible=false
                            controller.toggle()
                            delay(1000)
                            assertFalse(controller.isFullscreen.value)
                            assertEquals(placement,state.placement)
                            val after = DiagnosisRect().also { check(api.GetWindowRect(hwnd,it)) }
                            assertEquals(before.toString(),after.toString(),"Restore $placement")
                            assertTrue(window.insets.top > 0)
                            val restoredClient = DiagnosisRect().also { check(api.GetClientRect(hwnd,it)) }
                            println("RESTORED_VIEWPORT placement=$placement viewport=$viewport client=$restoredClient insets=${window.insets}")
                            assertEquals(restoredClient.bottom,viewport.height,"Compose must fit restored client")
                            println("NATIVE_FULLSCREEN_OK placement=$placement samePeer=true client=${client.right}x${client.bottom} focusPreserved=true restored=$after")
                        }
                    } catch (error: Throwable) { failure.set(error) }
                    finally { focus.dispose(); exitApplication() }
                }
            }
        }
        failure.get()?.let { throw it }
    }
}
