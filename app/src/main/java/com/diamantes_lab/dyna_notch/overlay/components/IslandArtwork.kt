package com.diamantes_lab.dyna_notch.overlay.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import java.net.URL
import java.util.concurrent.Executors

/**
 * Loads album art for any URI an app may provide (content://, file://, android.resource://,
 * http(s)://). ImageView.setImageURI only handles local URIs and blocks the UI thread,
 * which is why art silently failed for apps that publish https artwork.
 * NOTE: http(s) art needs android.permission.INTERNET in the manifest.
 */
internal object ArtworkLoader {
    const val SAMPLE_URI = "sample:art"

    private const val TARGET_PX = 256
    private const val MAX_BYTES = 4 * 1024 * 1024

    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Returns true if art was set immediately (cache); otherwise loads async and sets later. */
    fun load(context: Context, view: ImageView, uri: String?, onLoaded: () -> Unit = {}): Boolean {
        if (uri.isNullOrBlank()) return false
        view.tag = uri

        cache.get(uri)?.takeIf { !it.isRecycled }?.let {
            view.setImageBitmap(it)
            onLoaded()
            return true
        }

        val appContext = context.applicationContext
        executor.execute {
            val bitmap = try {
                if (uri == SAMPLE_URI) sampleBitmap() else decode(appContext, uri)
            } catch (e: Throwable) {
                android.util.Log.w("DynaNotch", "Album art load failed: \$uri", e)
                null
            }
            if (bitmap != null) {
                cache.put(uri, bitmap)
                main.post {
                    if (view.tag == uri) {
                        view.setImageBitmap(bitmap)
                        onLoaded()
                    }
                }
            }
        }
        return false
    }

    private fun decode(context: Context, uriString: String): Bitmap? {
        val uri = Uri.parse(uriString)
        val bytes = when (uri.scheme?.lowercase()) {
            "http", "https" -> URL(uriString).openConnection().run {
                connectTimeout = 4000
                readTimeout = 4000
                getInputStream().use { it.readBytes() }
            }
            "content", "file", "android.resource" ->
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            else -> null
        } ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= TARGET_PX && bounds.outHeight / (sample * 2) >= TARGET_PX) {
            sample *= 2
        }
        return BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    /** Procedural gradient used by previews so album art is visible without a real track. */
    private fun sampleBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                0xFFFF5F6D.toInt(), 0xFF6A3DE8.toInt(), Shader.TileMode.CLAMP
            )
        }
        Canvas(bmp).drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        return bmp
    }
}
