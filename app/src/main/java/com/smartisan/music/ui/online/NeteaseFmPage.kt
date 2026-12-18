package com.smartisan.music.ui.online

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.ui.songs.SongPlaybackState

/** 私人FM：一次取一批推荐歌曲，播放后可用「换一批」继续要歌。 */
@Composable
internal fun OnlineFmPage(
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
) {
    var songs by remember { mutableStateOf<List<NeteaseSong>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        songs = null
        error = null
        NeteaseRepository
            .fmSongs()
            .onSuccess { songs = it }
            .onFailure {
                error = it.message ?: "私人FM加载失败"
                songs = emptyList()
            }
    }

    when {
        error != null ->
            OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { reloadKey += 1 },
            )
        songs == null -> OnlineStatusMessage(text = "正在为你挑选歌曲…")
        songs!!.isEmpty() ->
            OnlineStatusMessage(
                text = "暂时没有推荐的歌曲",
                actionLabel = "换一批",
                onAction = { reloadKey += 1 },
            )
        else -> {
            val list = songs!!
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "header") {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = OnlinePagePadding, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeteaseCover(
                                url = list.first().coverUrl,
                                modifier = Modifier.size(64.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                OnlineText(text = "私人FM", size = 18, weight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                OnlineText(
                                    text = "根据你的口味，一首接一首地播放",
                                    size = 12,
                                    color = colorResource(R.color.text_tertiary),
                                )
                            }
                        }
                        OnlinePlayAllBar(
                            label = "播放私人FM",
                            enabled = list.isNotEmpty(),
                            onPlayAll = { onPlay(list, 0) },
                            onShuffle = { onPlay(list, (0 until list.size).random()) },
                        )
                    }
                    OnlineSectionTitle(
                        title = "为你推荐",
                        action = "换一批",
                        onActionClick = { reloadKey += 1 },
                    )
                }
                itemsIndexed(list, key = { index, song -> "fm-" + song.id + "-" + index }) { index, song ->
                    OnlineTrackRow(
                        index = index,
                        song = song,
                        playing = playbackState.mediaId == onlineMediaId(song.id),
                        liked = song.id in likedIds,
                        onClick = { onPlay(list, index) },
                        onMoreClick = { onTrackMore(song) },
                    )
                    if (index < list.lastIndex) OnlineDivider()
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
