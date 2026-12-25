package com.coveninja.cove.desktop

import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.nio.file.Files
import java.nio.file.Path

internal fun chooseStartupMonitor(saved:String?,available:List<String>,primary:String):String = saved?.takeIf {it in available} ?: primary
private fun monitorPreference():Path = Path.of(System.getProperty("cove.data.dir") ?: System.getenv("COVE_DATA_DIR") ?: System.getProperty("java.io.tmpdir")).resolve("window-monitor.txt")
internal fun startupWorkArea():java.awt.Rectangle? {
    if(!System.getProperty("os.name").startsWith("Windows")) return null
    val env=GraphicsEnvironment.getLocalGraphicsEnvironment()
    val screens=env.screenDevices
    val saved=runCatching {Files.readString(monitorPreference()).trim()}.getOrNull()
    val id=chooseStartupMonitor(saved,screens.map{it.iDstring},env.defaultScreenDevice.iDstring)
    val gc=screens.first{it.iDstring==id}.defaultConfiguration
    val bounds=java.awt.Rectangle(gc.bounds);val insets=Toolkit.getDefaultToolkit().getScreenInsets(gc)
    bounds.x+=insets.left;bounds.y+=insets.top;bounds.width-=insets.left+insets.right;bounds.height-=insets.top+insets.bottom
    return bounds
}
internal class WindowMonitorMemory(private val window:Frame):AutoCloseable {
    private var last:String?=null
    private val listener=object:ComponentAdapter(){override fun componentMoved(e:ComponentEvent){save()}}
    init{window.addComponentListener(listener)}
    private fun save(){
        if(!window.isShowing)return
        runCatching {
            val screen=GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.maxBy {gc ->
                val area=gc.defaultConfiguration.bounds.intersection(window.bounds);area.width.coerceAtLeast(0).toLong()*area.height.coerceAtLeast(0)
            }.iDstring
            if(screen!=last){val file=monitorPreference();file.parent?.let(Files::createDirectories);Files.writeString(file,screen);last=screen}
        }
    }
    override fun close(){save();window.removeComponentListener(listener)}
}
