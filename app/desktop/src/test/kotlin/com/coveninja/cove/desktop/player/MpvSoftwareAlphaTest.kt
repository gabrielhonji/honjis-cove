package com.coveninja.cove.desktop.player

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MpvSoftwareAlphaTest {
    @Test
    fun `decoded video remains opaque when drawn by Compose`() {
        val fixture = System.getenv("COVE_TEST_VIDEO")?.let(Path::of)
        assumeTrue("Set COVE_TEST_VIDEO to a local synthetic video", fixture != null && Files.isRegularFile(fixture))
        val result = AtomicReference<Result<Pair<Int, Int>>>()
        val ready = CountDownLatch(1)
        lateinit var player: MpvSoftwarePlayer
        player = MpvSoftwarePlayer { frame ->
            if (result.get() == null && player.snapshot.value.positionSeconds > 1.0) {
                val inspected = runCatching {
                    val field = frame.javaClass.getDeclaredField("surface").apply { isAccessible = true }
                    val video = field.get(frame) as SoftwareVideoSurface
                    val size = video.contentSize
                    val x = size.width / 2
                    val y = size.height / 2
                    val original = video.colorAt(x, y)
                    val composed = Surface.makeRasterN32Premul(size.width, size.height).use { output ->
                        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, output.canvas.asComposeCanvas(), Size(size.width.toFloat(), size.height.toFloat())) {
                            video.draw(this, size)
                        }
                        output.makeImageSnapshot().use { image ->
                            requireNotNull(image.encodeToData(EncodedImageFormat.PNG)).use { data ->
                                ImageIO.read(ByteArrayInputStream(data.bytes)).getRGB(x, y)
                            }
                        }
                    }
                    original to composed
                }
                if (result.compareAndSet(null, inspected)) ready.countDown()
            }
        }
        try {
            player.start()
            player.setVolume(0.0)
            player.resize(640, 360)
            player.load(fixture.toString())
            assertTrue(ready.await(20, TimeUnit.SECONDS), "No decoded frame: ${player.snapshot.value.error}")
            val (original, composed) = result.get().getOrThrow()
            assertEquals(255, original ushr 24, "Decoded frame must be opaque")
            assertEquals(original, composed, "Compose must preserve the decoded pixel")
        } finally {
            player.close()
        }
    }
}
