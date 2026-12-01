package com.smartisan.music.ui.shell

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.settings.SplashStyle

/**
 * Startup artwork drawn by the app itself.
 *
 * The platform splash icon is masked into a circle below Android 12, which crops the square
 * launcher artwork, so the startup theme keeps only a plain background and this composable paints
 * the chosen artwork itself. Full-bleed artwork is cropped to the screen aspect ratio so images
 * of any size fill the display without stretching or letterboxing.
 */
@Composable
internal fun StartupSplash(
    style: SplashStyle,
    customUri: Uri?,
    modifier: Modifier = Modifier,
) {
    when (style) {
        SplashStyle.Classic ->
            FullBleedBox(modifier, backgroundColor = Color.White) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

        SplashStyle.Vinyl ->
            FullBleedBox(modifier, backgroundColor = VinylBackground) {
                Image(
                    painter = painterResource(R.drawable.startup_vinyl_art),
                    contentDescription = null,
                    modifier = Modifier.size(VinylIconSize),
                )
            }

        SplashStyle.Anime ->
            FullBleedBox(modifier) {
                Image(
                    painter = painterResource(R.drawable.startup_anime),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

        SplashStyle.Custom -> {
            val context = LocalContext.current
            val bitmap =
                remember(customUri) {
                    customUri?.let { loadStartupBitmap(context, it) }
                }
            if (bitmap != null) {
                FullBleedBox(modifier) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                FullBleedBox(modifier, backgroundColor = Color.White) {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FullBleedBox(
    modifier: Modifier,
    backgroundColor: Color = Color.White,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize().background(backgroundColor), contentAlignment = Alignment.Center) {
        content()
    }
}

/** Decode a user-provided image, honoring EXIF rotation and downsampling huge pictures. */
private fun loadStartupBitmap(context: Context, uri: Uri): Bitmap? =
    runCatching {
        val source =
            if (uri.scheme == "file" && uri.path != null) {
                ImageDecoder.createSource(java.io.File(uri.path!!))
            } else {
                ImageDecoder.createSource(context.contentResolver, uri)
            }
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val maxDimension = 2048
            val longest = maxOf(info.size.width, info.size.height)
            if (longest > maxDimension) {
                val scale = maxDimension.toDouble() / longest
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
        }
    }.getOrNull()

private val VinylIconSize = 260.dp
private val VinylBackground = Color(0xFFFFC100)

