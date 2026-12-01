package com.example.athena.util

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import com.example.athena.data.api.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * Cargador ligero y seguro de imágenes académicas desde Question Bank (/api/v1/media?path=...).
 * - Reutiliza el OkHttpClient de ApiClient (incluyendo cabecera Authorization cuando existe sesión).
 * - Decodifica fuera del hilo principal con subsampling para evitar OutOfMemoryError.
 * - Mantiene caché LRU en memoria y permite ampliar diagramas, caricaturas o tablas al tocarlos.
 */
object AthenaImageLoader {

    private val memoryCache: LruCache<String, Bitmap> by lazy {
        val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
        val cacheSizeKb = (maxMemoryKb / 8).coerceAtLeast(4 * 1024)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int {
                return bitmap.byteCount / 1024
            }
        }
    }

    fun renderMediaAssetsIntoContainer(
        context: Context,
        scope: CoroutineScope,
        container: LinearLayout,
        rawPaths: List<String>,
        captionPrefix: String? = null
    ) {
        container.removeAllViews()
        val validUrls = rawPaths.mapNotNull { ApiClient.buildMediaUrl(context, it) }.distinct()
        if (validUrls.isEmpty()) {
            container.visibility = View.GONE
            return
        }

        container.visibility = View.VISIBLE
        val density = context.resources.displayMetrics.density

        validUrls.forEachIndexed { idx, url ->
            val wrapper = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = (10 * density).toInt()
                }
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setBackgroundColor(Color.parseColor("#0F172A"))
                val pad = (8 * density).toInt()
                setPadding(pad, pad, pad, pad)
            }

            val spinner = ProgressBar(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    (32 * density).toInt(),
                    (32 * density).toInt()
                ).apply {
                    topMargin = (12 * density).toInt()
                    bottomMargin = (12 * density).toInt()
                }
            }

            val imageView = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                adjustViewBounds = true
                maxHeight = (360 * density).toInt()
                scaleType = ImageView.ScaleType.FIT_CENTER
                visibility = View.GONE
            }

            val statusText = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (4 * density).toInt()
                }
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                text = "Toca la imagen para ampliar 🔍"
                visibility = View.GONE
            }

            wrapper.addView(spinner)
            wrapper.addView(imageView)
            wrapper.addView(statusText)
            container.addView(wrapper)

            val caption = if (validUrls.size > 1 && !captionPrefix.isNullOrBlank()) {
                "$captionPrefix (${idx + 1}/${validUrls.size})"
            } else {
                captionPrefix ?: "Recurso gráfico oficial ICFES"
            }

            imageView.tag = url
            val cached = memoryCache.get(url)
            if (cached != null && !cached.isRecycled) {
                spinner.visibility = View.GONE
                imageView.setImageBitmap(cached)
                imageView.visibility = View.VISIBLE
                statusText.visibility = View.VISIBLE
                imageView.setOnClickListener { showZoomDialog(context, cached, caption) }
                return@forEachIndexed
            }

            scope.launch(Dispatchers.IO) {
                val bitmap = fetchBitmap(context, url, maxDimensionPx = 1600)
                withContext(Dispatchers.Main) {
                    if (imageView.tag != url) return@withContext
                    spinner.visibility = View.GONE
                    if (bitmap != null) {
                        memoryCache.put(url, bitmap)
                        imageView.setImageBitmap(bitmap)
                        imageView.visibility = View.VISIBLE
                        statusText.visibility = View.VISIBLE
                        imageView.setOnClickListener { showZoomDialog(context, bitmap, caption) }
                    } else {
                        statusText.text = "⚠️ No fue posible cargar el recurso gráfico. Toca para reintentar."
                        statusText.setTextColor(Color.parseColor("#F87171"))
                        statusText.visibility = View.VISIBLE
                        wrapper.setOnClickListener {
                            wrapper.setOnClickListener(null)
                            renderMediaAssetsIntoContainer(
                                context,
                                scope,
                                container,
                                rawPaths,
                                captionPrefix
                            )
                        }
                    }
                }
            }
        }
    }

    private fun fetchBitmap(context: Context, url: String, maxDimensionPx: Int): Bitmap? {
        return try {
            val client = ApiClient.getHttpClient(context)
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                if (bytes.isEmpty()) return null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

                var sampleSize = 1
                while (
                    (bounds.outWidth / sampleSize) > maxDimensionPx ||
                    (bounds.outHeight / sampleSize) > maxDimensionPx
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun showZoomDialog(context: Context, bitmap: Bitmap, caption: String?) {
        val density = context.resources.displayMetrics.density
        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#050A18"))
            val pad = (16 * density).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val header = LinearLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = (12 * density).toInt() }
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            text = caption ?: "Vista ampliada"
            setTextColor(Color.WHITE)
            textSize = 15f
        }

        val closeBtn = TextView(context).apply {
            text = "✕ Cerrar"
            setTextColor(Color.parseColor("#F6AD55"))
            textSize = 14f
            val hPad = (12 * density).toInt()
            val vPad = (8 * density).toInt()
            setPadding(hPad, vPad, hPad, vPad)
            setOnClickListener { dialog.dismiss() }
        }

        header.addView(titleView)
        header.addView(closeBtn)

        val vScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isFillViewport = true
        }

        val hScroll = HorizontalScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isFillViewport = true
        }

        val screenWidth = context.resources.displayMetrics.widthPixels
        val zoomedWidth = (screenWidth * 1.6f).toInt().coerceAtLeast(bitmap.width)
        val zoomedHeight = if (bitmap.width > 0) {
            (zoomedWidth.toFloat() * bitmap.height / bitmap.width).toInt()
        } else {
            ViewGroup.LayoutParams.WRAP_CONTENT
        }

        val fullImage = ImageView(context).apply {
            layoutParams = ViewGroup.LayoutParams(zoomedWidth, zoomedHeight)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageBitmap(bitmap)
        }

        hScroll.addView(fullImage)
        vScroll.addView(hScroll)

        val hint = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (8 * density).toInt() }
            gravity = Gravity.CENTER
            text = "Desliza horizontal o verticalmente para explorar todos los detalles"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
        }

        root.addView(header)
        root.addView(vScroll)
        root.addView(hint)

        dialog.setContentView(root)
        dialog.show()
    }
}
