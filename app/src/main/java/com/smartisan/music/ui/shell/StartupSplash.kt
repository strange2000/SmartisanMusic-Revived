package com.smartisan.music.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.smartisan.music.R

/**
 * Startup artwork drawn by the app itself.
 *
 * The platform splash icon is masked into a circle below Android 12, which crops the square
 * Smartisan launcher artwork, so the startup theme keeps only a plain background and this
 * composable paints the untouched square icon on top of it.
 */
@Composable
internal fun StartupSplash(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.mipmap.ic_launcher),
            contentDescription = null,
            modifier = Modifier.size(SplashIconSize),
        )
    }
}

private val SplashIconSize = 92.dp
