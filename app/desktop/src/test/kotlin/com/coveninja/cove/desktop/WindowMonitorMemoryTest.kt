package com.coveninja.cove.desktop
import kotlin.test.*
class WindowMonitorMemoryTest {
 @Test fun `missing or removed monitor falls back to visible primary`() {
  assertEquals("main",chooseStartupMonitor(null,listOf("main","second"),"main"))
  assertEquals("second",chooseStartupMonitor("second",listOf("main","second"),"main"))
  assertEquals("main",chooseStartupMonitor("removed",listOf("main"),"main"))
 }
 @Test fun `actual available monitor is persisted and reopens within its work area`() {
  org.junit.Assume.assumeTrue(System.getenv("HONJI_WINDOW_TEST")=="1")
  val previous=System.getProperty("cove.data.dir")
  val directory=java.nio.file.Files.createTempDirectory("honji-monitor-memory")
  System.setProperty("cove.data.dir",directory.toString())
  try {
   java.awt.EventQueue.invokeAndWait {
    val devices=java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
    val target=devices.last().defaultConfiguration.bounds
    val frame=java.awt.Frame("HONJI isolated monitor memory test")
    try {
     frame.setBounds(target.x+40,target.y+40,400,300)
     frame.isVisible=true
     WindowMonitorMemory(frame).close()
     val restored=requireNotNull(startupWorkArea())
     assertTrue(target.contains(restored))
     assertTrue(restored.width>0 && restored.height>0)
     println("MONITOR_MEMORY available=${devices.size}; saved monitor work area restored")
    } finally {frame.dispose()}
   }
  } finally {if(previous==null)System.clearProperty("cove.data.dir") else System.setProperty("cove.data.dir",previous)}
 }
}
