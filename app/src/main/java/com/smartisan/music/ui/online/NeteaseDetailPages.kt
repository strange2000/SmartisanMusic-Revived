package com.smartisan.music.ui.online

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseAlbum
import com.smartisan.music.data.online.NeteaseAlbumDetail
import com.smartisan.music.data.online.NeteaseArtist
import com.smartisan.music.data.online.NeteasePlaylistDetail
import com.smartisan.music.data.online.NeteaseProgram
import com.smartisan.music.data.online.NeteaseRadio
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.songs.SongPlaybackState

@Composable
private fun OnlinePlayAllBar(
    label: String,
    enabled: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OnlinePagePadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .background(
                    if (enabled) colorResource(R.color.highlight_red)
                    else colorResource(R.color.surface_raised),
                    RoundedCornerShape(18.dp),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = smartisanClick { if (enabled) onPlayAll() },
                )
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            OnlineText(text = label, size = 14, color = if (enabled) Color.White else colorResource(R.color.text_tertiary))
        }
        Box(
            Modifier
                .weight(1f)
                .background(colorResource(R.color.surface_raised), RoundedCornerShape(18.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = smartisanClick { if (enabled) onShuffle() },
                )
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            OnlineText(text = "随机播放", size = 14, color = colorResource(R.color.text_primary))
        }
    }
}

@Composable
internal fun OnlineSongListPage(
    title: String,
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    loader: suspend () -> Result<List<NeteaseSong>>,
) {
    var songs by remember { mutableStateOf<List<NeteaseSong>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(title, reloadKey) {
        error = null
        songs = null
        loader()
            .onSuccess { songs = it }
            .onFailure {
                error = it.message ?: "加载失败"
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
        songs == null -> OnlineStatusMessage(text = "正在加载" + title + "…")
        songs!!.isEmpty() -> OnlineStatusMessage(text = "这里还没有内容")
        else -> {
            val list = songs!!
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "bar") {
                    OnlinePlayAllBar(
                        label = "播放全部（" + list.size + " 首）",
                        enabled = list.isNotEmpty(),
                        onPlayAll = { onPlay(list, 0) },
                        onShuffle = { onPlay(list, (0 until list.size).random()) },
                    )
                }
                itemsIndexed(list, key = { index, song -> "song-" + song.id + "-" + index }) { index, song ->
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

@Composable
internal fun OnlinePlaylistDetailPage(
    playlistId: Long,
    fallbackTitle: String,
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var detail by remember { mutableStateOf<NeteasePlaylistDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(playlistId, reloadKey) {
        detail = null
        error = null
        NeteaseRepository
            .playlistDetail(playlistId)
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "歌单加载失败" }
    }

    val current = detail
    when {
        error != null ->
            OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { reloadKey += 1 },
            )
        current == null -> OnlineStatusMessage(text = "正在加载" + fallbackTitle + "…")
        else -> {
            val playlist = current.playlist
            val songs = current.songs
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OnlinePagePadding, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeteaseCover(
                            url = playlist.coverUrl,
                            modifier = Modifier.size(96.dp),
                            cornerRadius = 6.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            OnlineText(
                                text = playlist.name.ifBlank { fallbackTitle },
                                size = 16,
                                weight = FontWeight.Medium,
                                maxLines = 2,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (playlist.creatorName.isNotBlank()) {
                                OnlineText(
                                    text = "by " + playlist.creatorName,
                                    size = 11,
                                    color = colorResource(R.color.text_tertiary),
                                )
                                Spacer(Modifier.height(2.dp))
                            }
                            OnlineText(
                                text =
                                    playlist.trackCount.toString() + " 首" +
                                        if (playlist.playCount > 0L) " · " + formatPlayCount(playlist.playCount) + " 播放" else "",
                                size = 11,
                                color = colorResource(R.color.text_tertiary),
                            )
                        }
                    }
                    if (playlist.description.isNotBlank()) {
                        OnlineText(
                            text = playlist.description,
                            size = 12,
                            color = colorResource(R.color.text_tertiary),
                            maxLines = 3,
                            modifier = Modifier.padding(horizontal = OnlinePagePadding, vertical = 4.dp),
                        )
                    }
                    OnlinePlayAllBar(
                        label = "播放全部（" + songs.size + " 首）",
                        enabled = songs.isNotEmpty(),
                        onPlayAll = { onPlay(songs, 0) },
                        onShuffle = { onPlay(songs, (0 until songs.size).random()) },
                    )
                    OnlineSectionTitle("歌曲列表")
                }
                itemsIndexed(songs, key = { index, song -> "song-" + song.id + "-" + index }) { index, song ->
                    OnlineTrackRow(
                        index = index,
                        song = song,
                        playing = playbackState.mediaId == onlineMediaId(song.id),
                        liked = song.id in likedIds,
                        onClick = { onPlay(songs, index) },
                        onMoreClick = { onTrackMore(song) },
                    )
                    if (index < songs.lastIndex) OnlineDivider()
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
internal fun OnlineAlbumDetailPage(
    albumId: Long,
    fallbackTitle: String,
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var detail by remember { mutableStateOf<NeteaseAlbumDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(albumId, reloadKey) {
        detail = null
        error = null
        NeteaseRepository
            .albumDetail(albumId)
            .onSuccess { detail = it }
            .onFailure { error = it.message ?: "专辑加载失败" }
    }

    val current = detail
    when {
        error != null ->
            OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { reloadKey += 1 },
            )
        current == null -> OnlineStatusMessage(text = "正在加载" + fallbackTitle + "…")
        else -> {
            val album = current.album
            val songs = current.songs
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OnlinePagePadding, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeteaseCover(url = album.coverUrl, modifier = Modifier.size(96.dp), cornerRadius = 6.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            OnlineText(
                                text = album.name.ifBlank { fallbackTitle },
                                size = 16,
                                weight = FontWeight.Medium,
                                maxLines = 2,
                            )
                            Spacer(Modifier.height(4.dp))
                            OnlineText(
                                text = album.artistName.ifBlank { "未知歌手" },
                                size = 12,
                                color = colorResource(R.color.panel_action_text),
                                modifier =
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick =
                                            smartisanClick {
                                                if (album.artistId > 0L) {
                                                    onOpen(
                                                        OnlineTarget.ArtistDetail(
                                                            album.artistId,
                                                            album.artistName,
                                                        )
                                                    )
                                                }
                                            },
                                    ),
                            )
                            Spacer(Modifier.height(2.dp))
                            OnlineText(
                                text = album.trackCount.toString() + " 首",
                                size = 11,
                                color = colorResource(R.color.text_tertiary),
                            )
                        }
                    }
                    if (current.description.isNotBlank()) {
                        OnlineText(
                            text = current.description,
                            size = 12,
                            color = colorResource(R.color.text_tertiary),
                            maxLines = 4,
                            modifier = Modifier.padding(horizontal = OnlinePagePadding, vertical = 4.dp),
                        )
                    }
                    OnlinePlayAllBar(
                        label = "播放全部（" + songs.size + " 首）",
                        enabled = songs.isNotEmpty(),
                        onPlayAll = { onPlay(songs, 0) },
                        onShuffle = { onPlay(songs, (0 until songs.size).random()) },
                    )
                }
                itemsIndexed(songs, key = { index, song -> "song-" + song.id + "-" + index }) { index, song ->
                    OnlineTrackRow(
                        index = index,
                        song = song,
                        playing = playbackState.mediaId == onlineMediaId(song.id),
                        liked = song.id in likedIds,
                        onClick = { onPlay(songs, index) },
                        onMoreClick = { onTrackMore(song) },
                    )
                    if (index < songs.lastIndex) OnlineDivider()
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
internal fun OnlineArtistDetailPage(
    artistId: Long,
    fallbackTitle: String,
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var artist by remember { mutableStateOf<NeteaseArtist?>(null) }
    var albums by remember { mutableStateOf<List<NeteaseAlbum>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(artistId, reloadKey) {
        artist = null
        albums = null
        error = null
        NeteaseRepository
            .artistDetail(artistId)
            .onSuccess { artist = it }
            .onFailure {
                error = it.message ?: "歌手加载失败"
                return@LaunchedEffect
            }
        NeteaseRepository.artistAlbums(artistId, limit = 30).onSuccess { albums = it }
    }

    when {
        error != null ->
            OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { reloadKey += 1 },
            )
        artist == null -> OnlineStatusMessage(text = "正在加载" + fallbackTitle + "…")
        else -> {
            val currentArtist = artist!!
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "header") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = OnlinePagePadding, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NeteaseCover(
                            url = currentArtist.coverUrl,
                            modifier = Modifier.size(84.dp),
                            cornerRadius = 42.dp,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            OnlineText(
                                text = currentArtist.name.ifBlank { fallbackTitle },
                                size = 18,
                                weight = FontWeight.Medium,
                            )
                            Spacer(Modifier.height(4.dp))
                            OnlineText(
                                text =
                                    currentArtist.albumSize.toString() + " 张专辑" +
                                        if (currentArtist.fansCount > 0L) " · " + formatPlayCount(currentArtist.fansCount) + " 粉丝" else "",
                                size = 11,
                                color = colorResource(R.color.text_tertiary),
                            )
                        }
                    }
                    if (currentArtist.briefDescription.isNotBlank()) {
                        OnlineText(
                            text = currentArtist.briefDescription,
                            size = 12,
                            color = colorResource(R.color.text_tertiary),
                            maxLines = 4,
                            modifier = Modifier.padding(horizontal = OnlinePagePadding, vertical = 4.dp),
                        )
                    }
                    OnlineSectionTitle("专辑")
                }
                val albumList = albums.orEmpty()
                if (albumList.isEmpty()) {
                    item { OnlineStatusMessage(text = "暂无专辑信息") }
                } else {
                    items(albumList, key = { "album-" + it.id }) { album ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick =
                                        smartisanClick {
                                            onOpen(OnlineTarget.AlbumDetail(album.id, album.name))
                                        },
                                )
                                .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeteaseCover(url = album.coverUrl, modifier = Modifier.size(52.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                OnlineText(text = album.name, size = 14)
                                Spacer(Modifier.height(2.dp))
                                OnlineText(
                                    text = album.trackCount.toString() + " 首",
                                    size = 11,
                                    color = colorResource(R.color.text_tertiary),
                                )
                            }
                            OnlineText(text = "›", size = 18, color = colorResource(R.color.text_disabled_gray))
                        }
                        OnlineDivider()
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
internal fun OnlineRadioDetailPage(
    radioId: Long,
    fallbackTitle: String,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
) {
    var programs by remember { mutableStateOf<List<NeteaseProgram>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(radioId, reloadKey) {
        programs = null
        error = null
        NeteaseRepository
            .djPrograms(radioId, limit = 100)
            .onSuccess { programs = it }
            .onFailure {
                error = it.message ?: "播客加载失败"
                programs = emptyList()
            }
    }

    when {
        error != null ->
            OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { reloadKey += 1 },
            )
        programs == null -> OnlineStatusMessage(text = "正在加载" + fallbackTitle + "…")
        else -> {
            val list = programs!!
            val songs =
                remember(list) {
                    list.mapNotNull { program ->
                        val songId = if (program.mainSongId > 0L) program.mainSongId else program.id
                        NeteaseSong(
                            id = songId,
                            name = program.name,
                            artistText = program.djName.ifBlank { program.radioName },
                            albumName = program.radioName,
                            coverUrl = program.coverUrl,
                            durationMs = program.durationMs,
                        )
                    }
                }
            LazyColumn(Modifier.fillMaxSize()) {
                item(key = "bar") {
                    OnlinePlayAllBar(
                        label = "播放全部（" + songs.size + " 集）",
                        enabled = songs.isNotEmpty(),
                        onPlayAll = { onPlay(songs, 0) },
                        onShuffle = { onPlay(songs, (0 until songs.size).random()) },
                    )
                }
                itemsIndexed(songs, key = { index, song -> "program-" + song.id + "-" + index }) { index, song ->
                    OnlineTrackRow(
                        index = index,
                        song = song,
                        playing = playbackState.mediaId == onlineMediaId(song.id),
                        liked = false,
                        showCover = true,
                        onClick = { onPlay(songs, index) },
                        onMoreClick = {},
                    )
                    if (index < songs.lastIndex) OnlineDivider()
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
