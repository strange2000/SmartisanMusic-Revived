package com.smartisan.music.ui.online

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** 在线封面缓存：网易云封面是普通 https 图片，仓库没有引入图片库，这里自己抓字节解码。 */
internal object NeteaseCoverCache {
    private const val MaxCacheKb = 16 * 1024
    private const val MaxPixelSize = 720

    private val memoryCache =
        object : LruCache<String, Bitmap>(MaxCacheKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
        }

    private val failedUrls = HashSet<String>()

    suspend fun loadBitmap(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        memoryCache.get(url)?.let { return it }
        if (syncLocked(url)) return null
        val bitmap =
            withContext(Dispatchers.IO) {
                runCatching {
                        val connection = URL(url).openConnection() as HttpURLConnection
                        connection.connectTimeout = 12_000
                        connection.readTimeout = 20_000
                        connection.setRequestProperty("User-Agent", NeteaseCrypto.UserAgent)
                        connection.setRequestProperty("Referer", "https://music.163.com/")
                        connection.inputStream.use { stream ->
                            val bytes = stream.readBytes()
                            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                            var sampleSize = 1
                            while (
                                options.outWidth / (sampleSize * 2) >= MaxPixelSize ||
                                    options.outHeight / (sampleSize * 2) >= MaxPixelSize
                            ) {
                                sampleSize *= 2
                            }
                            BitmapFactory.decodeByteArray(
                                bytes,
                                0,
                                bytes.size,
                                BitmapFactory.Options().apply { inSampleSize = sampleSize },
                            )
                        }
                    }
                    .getOrNull()
            }
        if (bitmap == null) {
            synchronized(failedUrls) { failedUrls += url }
            return null
        }
        memoryCache.put(url, bitmap)
        return bitmap
    }

    suspend fun loadImage(url: String?): ImageBitmap? = loadBitmap(url)?.asImageBitmap()

    fun prefetch(urls: List<String?>) = Unit

    private fun syncLocked(url: String): Boolean = synchronized(failedUrls) { url in failedUrls }
}

/** 在线内容封面统一圆角（与歌曲页浅红按钮的 6dp 圆角保持一致）。 */
internal val OnlineCoverCorner = 6.dp

@Composable
internal fun NeteaseCover(
    url: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = OnlineCoverCorner,
) {
    val image by
        produceState<ImageBitmap?>(initialValue = null, key1 = url) {
            value = NeteaseCoverCache.loadImage(url)
        }
    Box(modifier.clip(RoundedCornerShape(cornerRadius)).background(colorResource(R.color.surface_raised))) {
        image?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
