package io.github.andru1001.centi.centi

import android.content.res.Resources
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource

/** Los 29 sprites de Centi, decodificados una sola vez y compartidos por todas las instancias. */
object CentiSpriteCache {
    @Volatile
    private var cache: List<ImageBitmap>? = null

    fun get(res: Resources): List<ImageBitmap> =
        cache ?: synchronized(this) {
            cache ?: CENTI_DRAWABLES.map { ImageBitmap.imageResource(res, it) }.also { cache = it }
        }
}
