// Probe: copy into composeApp/src/jvmTest/kotlin/org/bytefred/pocoview/ui/, run with --tests '*SquaredHortonShotProbe', delete again.
package org.bytefred.pocoview.ui

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.pocoview.core.SquaredHortonFamily
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

class SquaredHortonShotProbe {
    private val out = File(System.getProperty("shotDir") ?: System.getenv("SHOT_DIR") ?: "/tmp")

    private fun shot(name: String, s: AppState, dialog: DialogKind, w: Int = 1200, h: Int = 800) {
        val scene = ImageComposeScene(w, h, Density(1f)) { App(s, dialog) }
        try {
            for (t in 0L until 5L) scene.render(t * 50_000_000L).close()
            runBlocking { s.awaitIdle() }
            val img = scene.render(400_000_000L)
            File(out, "$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        } finally {
            scene.close()
        }
    }

    @Test
    fun shots() {
        clearInMemoryPrefs()
        val s = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))
        s.examples.toggle("Families")
        s.examples.selected = ExampleChoice.Family(SquaredHortonFamily)
        shot("sqh_dialog", s, DialogKind.EXAMPLES)
        for (n in listOf(16, 64)) {
            s.loadPoints("sqh$n", SquaredHortonFamily.generate(n))
            shot("sqh_$n", s, DialogKind.NONE)
        }
    }
}
