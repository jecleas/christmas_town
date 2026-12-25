package com.lexi.christmastown

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** The painted chibi art in assets/art/<name>.webp. A picture with the same name as a pixel sprite replaces it everywhere. */
object Art {
    private var assets: AssetManager? = null
    private var names: Set<String> = emptySet()

    fun load(a: AssetManager) {
        assets = a
        names = a.list("art").orEmpty().map { it.removeSuffix(".webp") }.toSet()
    }

    fun has(name: String) = name in names

    fun image(name: String): ImageBitmap? {
        if (name !in names) return null
        return assets?.open("art/$name.webp")?.use { BitmapFactory.decodeStream(it) }?.apply { setHasMipMap(true) }?.asImageBitmap()
    }
}
