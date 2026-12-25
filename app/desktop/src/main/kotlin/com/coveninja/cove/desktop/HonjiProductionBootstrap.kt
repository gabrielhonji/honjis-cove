package com.coveninja.cove.desktop

import java.nio.file.Path
import java.nio.file.Files

/** Only enabled by the HONJI distribution. The upstream checkout keeps its defaults. */
internal object HonjiProductionBootstrap {
    fun configure(environment:Map<String,String> = System.getenv()) {
        if(System.getProperty("cove.honji.production")!="true") return
        val executable=System.getProperty("jpackage.app-path")?.let(Path::of)
        val nativeDirectory=executable?.parent ?: Path.of(System.getProperty("java.home")).parent
        if (Files.isRegularFile(nativeDirectory.resolve("honji-portable.mode"))) {
            val base = nativeDirectory.resolve("dados-portateis").toAbsolutePath().normalize()
            System.setProperty("cove.honji.portable", "true")
            System.setProperty("cove.data.dir", base.resolve("data").toString())
            System.setProperty("cove.env.file", base.resolve("tmdb.env").toString())
            System.setProperty("cove.mpv.library.dir", nativeDirectory.toString())
            return
        }
        val configOverride=environment["HONJI_CONFIG_FILE"] ?: environment["COVE_ENV_FILE"]
        val base=if(configOverride!=null && Path.of(configOverride).fileName.toString()=="tmdb.env") Path.of(configOverride).toAbsolutePath().parent
            else Path.of(requireNotNull(environment["LOCALAPPDATA"]){"Windows LocalAppData is unavailable"},"HONJI-Cove")
        System.setProperty("cove.data.dir",environment["HONJI_DATA_DIR"] ?: base.resolve("data").toString())
        System.setProperty("cove.env.file",configOverride ?: base.resolve("tmdb.env").toString())
        System.setProperty("cove.mpv.library.dir",environment["COVE_MPV_LIBRARY_DIR"] ?: nativeDirectory.toString())
    }
}
