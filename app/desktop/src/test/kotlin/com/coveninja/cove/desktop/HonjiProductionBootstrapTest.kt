package com.coveninja.cove.desktop
import java.nio.file.Path
import kotlin.test.*
class HonjiProductionBootstrapTest {
 @Test fun `portable marker isolates even when personal overrides exist`() {
  val root=java.nio.file.Files.createTempDirectory("honji-portable-test")
  val keys=listOf("cove.honji.production","cove.honji.portable","cove.data.dir","cove.env.file","cove.mpv.library.dir","jpackage.app-path")
  val old=keys.associateWith(System::getProperty)
  try {
   java.nio.file.Files.createFile(root.resolve("honji-portable.mode"))
   System.setProperty("cove.honji.production","true")
   System.setProperty("jpackage.app-path",root.resolve("Cove.exe").toString())
   HonjiProductionBootstrap.configure(mapOf("LOCALAPPDATA" to "C:/personal", "HONJI_DATA_DIR" to "C:/personal/data", "HONJI_CONFIG_FILE" to "C:/personal/tmdb.env"))
   assertEquals(root.resolve("dados-portateis/data"),Path.of(System.getProperty("cove.data.dir")))
   assertEquals(root.resolve("dados-portateis/tmdb.env"),Path.of(System.getProperty("cove.env.file")))
   assertEquals("true",System.getProperty("cove.honji.portable"))
  } finally {
   old.forEach{(k,v)->if(v==null)System.clearProperty(k) else System.setProperty(k,v)}
   java.nio.file.Files.deleteIfExists(root.resolve("honji-portable.mode"));java.nio.file.Files.deleteIfExists(root)
  }
 }
 @Test fun `direct executable selects external stable data config and native libraries without inherited launch variables`() {
  val keys=listOf("cove.honji.production","cove.data.dir","cove.env.file","cove.mpv.library.dir","jpackage.app-path")
  val old=keys.associateWith(System::getProperty)
  try {
   System.setProperty("cove.honji.production","true")
   System.setProperty("jpackage.app-path","C:/synthetic/candidate/Cove.exe")
   HonjiProductionBootstrap.configure(mapOf("LOCALAPPDATA" to "C:/synthetic/local"))
   assertEquals(Path.of("C:/synthetic/local/HONJI-Cove/data"),Path.of(System.getProperty("cove.data.dir")))
   assertEquals(Path.of("C:/synthetic/local/HONJI-Cove/tmdb.env"),Path.of(System.getProperty("cove.env.file")))
   assertEquals(Path.of("C:/synthetic/candidate"),Path.of(System.getProperty("cove.mpv.library.dir")))
  } finally {old.forEach{(k,v)->if(v==null)System.clearProperty(k) else System.setProperty(k,v)}}
 }
}
