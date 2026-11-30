package com.smartisan.music.ui.online

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.ui.components.smartisanClick

internal val OnlinePagePadding = 16.dp

@Composable
internal fun OnlineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = colorResource(R.color.text_primary),
    size: Int = 14,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1,
    align: androidx.compose.ui.text.style.TextAlign = androidx.compose.ui.text.style.TextAlign.Start,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style =
            TextStyle(
                color = color,
                fontSize = size.sp,
                fontWeight = weight,
                textAlign = align,
            ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
internal fun OnlineSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OnlinePagePadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OnlineText(
            text = title,
            size = 16,
            weight = FontWeight.Medium,
            color = colorResource(R.color.text_emphasis),
            modifier = Modifier.weight(1f),
        )
        if (action != null && onActionClick != null) {
            OnlineText(
                text = action,
                size = 13,
                color = colorResource(R.color.text_tertiary),
                modifier =
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick(onActionClick),
                    ),
            )
        }
    }
}

@Composable
internal fun OnlineCell(
    coverUrl: String?,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    coverSize: Dp = 108.dp,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .width(coverSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onClick),
            )
    ) {
        NeteaseCover(
            url = coverUrl,
            modifier = Modifier.size(coverSize),
            cornerRadius = 6.dp,
        )
        Spacer(Modifier.height(6.dp))
        OnlineText(text = title, size = 13, maxLines = 2)
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            OnlineText(text = subtitle, size = 11, color = colorResource(R.color.text_tertiary))
        }
    }
}

@Composable
internal fun OnlineCellRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = OnlinePagePadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { content() }
    }
}

@Composable
internal fun OnlineStatusMessage(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnlineText(
            text = text,
            size = 13,
            color = colorResource(R.color.text_tertiary),
            maxLines = 4,
            align = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(colorResource(R.color.surface_raised))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick(onAction),
                    )
                    .padding(horizontal = 18.dp, vertical = 7.dp)
            ) {
                OnlineText(text = actionLabel, size = 13, color = colorResource(R.color.panel_action_text))
            }
        }
    }
}

@Composable
internal fun OnlineTrackRow(
    index: Int,
    song: NeteaseSong,
    playing: Boolean,
    liked: Boolean,
    showCover: Boolean = false,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onClick),
            )
            .padding(horizontal = OnlinePagePadding, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showCover) {
            NeteaseCover(url = song.coverUrl, modifier = Modifier.size(44.dp), cornerRadius = 4.dp)
            Spacer(Modifier.width(10.dp))
        } else {
            Box(Modifier.width(26.dp), contentAlignment = Alignment.Center) {
                OnlineText(
                    text = (index + 1).toString(),
                    size = 12,
                    color =
                        if (playing) colorResource(R.color.playing_red)
                        else colorResource(R.color.text_disabled_gray),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            OnlineText(
                text = song.name,
                size = 15,
                color =
                    if (playing) colorResource(R.color.highlight_red)
                    else colorResource(R.color.text_primary),
            )
            Spacer(Modifier.height(2.dp))
            OnlineText(
                text = song.artistText.ifBlank { "未知歌手" } + if (song.albumName.isBlank()) "" else " · " + song.albumName,
                size = 11,
                color = colorResource(R.color.text_tertiary),
            )
        }
        OnlineText(
            text = if (liked) "♥" else "",
            size = 13,
            color = colorResource(R.color.playing_red),
            modifier = Modifier.padding(end = 10.dp),
        )
        Box(
            Modifier
                .size(width = 34.dp, height = 34.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = smartisanClick(onMoreClick),
                ),
            contentAlignment = Alignment.Center,
        ) {
            OnlineText(text = "···", size = 15, color = colorResource(R.color.text_tertiary))
        }
    }
}

@Composable
internal fun OnlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = OnlinePagePadding)
            .height(1.dp)
            .background(colorResource(R.color.divider_soft))
    )
}

internal fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "--:--"
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return minutes.toString().padStart(2, '0') + ":" + seconds.toString().padStart(2, '0')
}

internal fun formatPlayCount(count: Long): String {
    return when {
        count >= 100_000_000L -> String.format("%.1f亿", count / 100_000_000.0)
        count >= 10_000L -> String.format("%.1f万", count / 10_000.0)
        else -> count.toString()
    }
}
