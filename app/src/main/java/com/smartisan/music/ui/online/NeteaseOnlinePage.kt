package com.smartisan.music.ui.online

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaBrowser
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseAlbum
import com.smartisan.music.data.online.NeteasePlaylist
import com.smartisan.music.data.online.NeteaseRadio
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSearchResult
import com.smartisan.music.data.online.NeteaseSearchType
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.data.online.OnlineNeteaseMediaIdPrefix
import com.smartisan.music.data.online.toOnlineMediaItems
import com.smartisan.music.playback.LocalPlaybackBrowser
import com.smartisan.music.playback.replaceQueueAndPlay
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.library.libraryTexture
import com.smartisan.music.ui.songs.SongPlaybackState
import com.smartisan.music.ui.songs.rememberSongPlaybackState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** 在线模块内部的页面目标（不进入全局导航，独立栈管理）。 */
internal sealed interface OnlineTarget {
    data object Home : OnlineTarget

    data object Search : OnlineTarget

    data object Mine : OnlineTarget

    data object LikedSongs : OnlineTarget

    data object DailyRecommend : OnlineTarget

    data class PlaylistDetail(val playlistId: Long, val title: String) : OnlineTarget

    data class AlbumDetail(val albumId: Long, val title: String) : OnlineTarget

    data class ArtistDetail(val artistId: Long, val title: String) : OnlineTarget

    data class RadioDetail(val radioId: Long, val title: String) : OnlineTarget
}

internal fun playOnlineSongs(browser: MediaBrowser?, songs: List<NeteaseSong>, startIndex: Int = 0) {
    if (songs.isEmpty()) return
    val items = songs.toOnlineMediaItems()
    browser.replaceQueueAndPlay(items, startIndex)
}

internal fun onlineMediaId(songId: Long): String = OnlineNeteaseMediaIdPrefix + songId

@Composable
internal fun NeteaseOnlinePage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { NeteaseRepository.initialize(context) }

    val session by NeteaseRepository.session.collectAsState()
    val likedIds by NeteaseRepository.likedSongIds.collectAsState()
    val playbackState = rememberSongPlaybackState()
    val browser = LocalPlaybackBrowser.current
    val scope = rememberCoroutineScope()
    val stack = remember { mutableStateListOf<OnlineTarget>(OnlineTarget.Home) }
    var actionSong by remember { mutableStateOf<NeteaseSong?>(null) }

    val loginLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val cookie = NeteaseWebLoginActivity.cookieFromResult(result.data)
            if (result.resultCode == Activity.RESULT_OK && cookie != null) {
                scope.launch {
                    NeteaseRepository
                        .signInWithCookie(cookie)
                        .onSuccess { showOnlineToast(context, "已登录：" + it.nickname) }
                        .onFailure { showOnlineToast(context, "登录失败：" + (it.message ?: "未知错误")) }
                }
            }
        }

    fun open(target: OnlineTarget) {
        stack.add(target)
    }

    fun play(songs: List<NeteaseSong>, startIndex: Int = 0) {
        playOnlineSongs(browser, songs, startIndex)
    }

    BackHandler(enabled = stack.size > 1) {
        stack.removeAt(stack.lastIndex)
    }

    Column(modifier.fillMaxSize().libraryTexture()) {
        if (stack.size == 1) {
            OnlineTabsRow(
                selected = stack.last(),
                onSelect = {
                    if (stack.last() != it) {
                        stack.clear()
                        stack.add(it)
                    }
                },
            )
        } else {
            OnlineSubHeader(
                title = stack.last().let(::onlineTargetTitle),
                onBack = { stack.removeAt(stack.lastIndex) },
            )
        }
        when (val target = stack.last()) {
            OnlineTarget.Home ->
                OnlineHomeContent(
                    loggedIn = session.loggedIn,
                    nickname = session.profile?.nickname,
                    onLogin = { loginLauncher.launch(NeteaseWebLoginActivity.createIntent(context)) },
                    onOpen = ::open,
                )
            OnlineTarget.Search ->
                OnlineSearchContent(
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onTrackMore = { actionSong = it },
                    onOpen = ::open,
                )
            OnlineTarget.Mine ->
                OnlineMineContent(
                    loggedIn = session.loggedIn,
                    nickname = session.profile?.nickname,
                    avatarUrl = session.profile?.avatarUrl,
                    signature = session.profile?.signature.orEmpty(),
                    onLogin = { loginLauncher.launch(NeteaseWebLoginActivity.createIntent(context)) },
                    onLogout = {
                        scope.launch {
                            NeteaseRepository.signOut()
                            showOnlineToast(context, "已退出网易云账号")
                        }
                    },
                    onOpen = ::open,
                )
            OnlineTarget.LikedSongs ->
                OnlineSongListPage(
                    title = "我喜欢的音乐",
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                ) { NeteaseRepository.refreshLikes().thenLoadLikedSongs() }
            OnlineTarget.DailyRecommend ->
                OnlineSongListPage(
                    title = "每日推荐",
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                ) { NeteaseRepository.recommendSongs(50) }
            is OnlineTarget.PlaylistDetail ->
                OnlinePlaylistDetailPage(
                    playlistId = target.playlistId,
                    fallbackTitle = target.title,
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                    onOpen = ::open,
                )
            is OnlineTarget.AlbumDetail ->
                OnlineAlbumDetailPage(
                    albumId = target.albumId,
                    fallbackTitle = target.title,
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                    onOpen = ::open,
                )
            is OnlineTarget.ArtistDetail ->
                OnlineArtistDetailPage(
                    artistId = target.artistId,
                    fallbackTitle = target.title,
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                    onOpen = ::open,
                )
            is OnlineTarget.RadioDetail ->
                OnlineRadioDetailPage(
                    radioId = target.radioId,
                    fallbackTitle = target.title,
                    playbackState = playbackState,
                    onPlay = ::play,
                )
        }
    }

    actionSong?.let { song ->
        NeteaseSongActionSheet(
            song = song,
            liked = song.id in likedIds,
            onDismiss = { actionSong = null },
            onToast = { showOnlineToast(context, it) },
        )
    }
}

private suspend fun Result<Set<Long>>.thenLoadLikedSongs(): Result<List<NeteaseSong>> {
    val ids = getOrElse { return Result.failure(it) }.toList()
    if (ids.isEmpty()) return Result.success(emptyList())
    return NeteaseRepository.songDetail(ids)
}

@Composable
private fun OnlineTabsRow(selected: OnlineTarget, onSelect: (OnlineTarget) -> Unit) {
    val tabs =
        listOf(
            Triple(OnlineTarget.Home, "推荐", 15),
            Triple(OnlineTarget.Search, "搜索", 15),
            Triple(OnlineTarget.Mine, "我的", 15),
        )
    Row(
        Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.page_background))
            .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { (target, label, size) ->
            val active = target == selected
            Box(
                Modifier
                    .padding(end = 18.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick { onSelect(target) },
                    )
                    .padding(vertical = 4.dp)
            ) {
                OnlineText(
                    text = label,
                    size = size,
                    weight = if (active) FontWeight.Medium else FontWeight.Normal,
                    color =
                        if (active) colorResource(R.color.text_emphasis)
                        else colorResource(R.color.text_tertiary),
                )
            }
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colorResource(R.color.divider_soft))
    )
}

@Composable
private fun OnlineSubHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(colorResource(R.color.page_background))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = smartisanClick(onBack),
                ),
            contentAlignment = Alignment.Center,
        ) {
            OnlineText(text = "‹", size = 24, color = colorResource(R.color.text_primary))
        }
        Spacer(Modifier.width(4.dp))
        OnlineText(text = title, size = 16, weight = FontWeight.Medium, modifier = Modifier.weight(1f))
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colorResource(R.color.divider_soft))
    )
}

internal fun onlineTargetTitle(target: OnlineTarget): String {
    return when (target) {
        OnlineTarget.Home -> "在线音乐"
        OnlineTarget.Search -> "搜索"
        OnlineTarget.Mine -> "我的"
        OnlineTarget.LikedSongs -> "我喜欢的音乐"
        OnlineTarget.DailyRecommend -> "每日推荐"
        is OnlineTarget.PlaylistDetail -> target.title
        is OnlineTarget.AlbumDetail -> target.title
        is OnlineTarget.ArtistDetail -> target.title
        is OnlineTarget.RadioDetail -> target.title
    }
}

@Composable
private fun OnlineLoginCard(onLogin: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OnlinePagePadding, vertical = 10.dp)
            .background(colorResource(R.color.surface_raised), RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onLogin),
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .background(colorResource(R.color.highlight_red), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            OnlineText(text = "♪", size = 18, color = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            OnlineText(text = "登录网易云音乐", size = 15, weight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            OnlineText(
                text = "登录后可同步每日推荐、我喜欢的音乐与自建歌单",
                size = 11,
                color = colorResource(R.color.text_tertiary),
            )
        }
        OnlineText(text = "登录", size = 13, color = colorResource(R.color.panel_action_text))
    }
}

@Composable
private fun OnlineHomeContent(
    loggedIn: Boolean,
    nickname: String?,
    onLogin: () -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var personalized by remember { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var albums by remember { mutableStateOf<List<NeteaseAlbum>?>(null) }
    var topLists by remember { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var radios by remember { mutableStateOf<List<NeteaseRadio>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(loggedIn, reloadKey) {
        failed = false
        coroutineScope {
            launch {
                NeteaseRepository.personalizedPlaylists(9).onSuccess { personalized = it }
            }
            launch { NeteaseRepository.newAlbums().onSuccess { albums = it } }
            launch { NeteaseRepository.topLists().onSuccess { topLists = it } }
            launch { NeteaseRepository.radioRecommend(9).onSuccess { radios = it } }
        }
        failed =
            personalized == null && albums == null && topLists == null && radios == null
    }

    LazyColumn(Modifier.fillMaxSize()) {
        if (!loggedIn) {
            item { OnlineLoginCard(onLogin) }
        } else if (!nickname.isNullOrBlank()) {
            item {
                Box(Modifier.padding(horizontal = OnlinePagePadding, vertical = 8.dp)) {
                    OnlineText(
                        text = "你好，" + nickname,
                        size = 13,
                        color = colorResource(R.color.text_tertiary),
                    )
                }
            }
        }
        if (loggedIn) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OnlinePagePadding, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OnlineShortcut("每日推荐", Modifier.weight(1f)) {
                        onOpen(OnlineTarget.DailyRecommend)
                    }
                    OnlineShortcut("我喜欢的音乐", Modifier.weight(1f)) {
                        onOpen(OnlineTarget.LikedSongs)
                    }
                }
            }
        }
        val playlistItems = personalized.orEmpty()
        if (playlistItems.isNotEmpty()) {
            item { OnlineSectionTitle("推荐歌单") }
            item {
                LazyRow(
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(horizontal = OnlinePagePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(playlistItems, key = { it.id }) { playlist ->
                        OnlineCell(
                            coverUrl = playlist.coverUrl,
                            title = playlist.name,
                            subtitle =
                                if (playlist.playCount > 0L) formatPlayCount(playlist.playCount) + " 播放"
                                else null,
                        ) {
                            onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name))
                        }
                    }
                }
            }
        }
        val albumItems = albums.orEmpty()
        if (albumItems.isNotEmpty()) {
            item { OnlineSectionTitle("新碟上架") }
            item {
                LazyRow(
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(horizontal = OnlinePagePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(albumItems, key = { it.id }) { album ->
                        OnlineCell(
                            coverUrl = album.coverUrl,
                            title = album.name,
                            subtitle = album.artistName,
                        ) {
                            onOpen(OnlineTarget.AlbumDetail(album.id, album.name))
                        }
                    }
                }
            }
        }
        val topItems = topLists.orEmpty()
        if (topItems.isNotEmpty()) {
            item { OnlineSectionTitle("排行榜") }
            item {
                LazyRow(
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(horizontal = OnlinePagePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(topItems, key = { it.id }) { playlist ->
                        OnlineCell(
                            coverUrl = playlist.coverUrl,
                            title = playlist.name,
                            subtitle = "更新中",
                        ) {
                            onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name))
                        }
                    }
                }
            }
        }
        val radioItems = radios.orEmpty()
        if (radioItems.isNotEmpty()) {
            item { OnlineSectionTitle("播客推荐") }
            item {
                LazyRow(
                    contentPadding =
                        androidx.compose.foundation.layout.PaddingValues(horizontal = OnlinePagePadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(radioItems, key = { it.id }) { radio ->
                        OnlineCell(
                            coverUrl = radio.coverUrl,
                            title = radio.name,
                            subtitle = radio.djName.takeIf { it.isNotBlank() },
                        ) {
                            onOpen(OnlineTarget.RadioDetail(radio.id, radio.name))
                        }
                    }
                }
            }
        }
        if (failed) {
            item {
                OnlineStatusMessage(
                    text = "在线内容加载失败，请检查网络或稍后重试",
                    actionLabel = "重试",
                    onAction = { reloadKey += 1 },
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OnlineShortcut(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .background(colorResource(R.color.surface_raised), RoundedCornerShape(8.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onClick),
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        OnlineText(text = label, size = 14)
    }
}

@Composable
private fun OnlineMineContent(
    loggedIn: Boolean,
    nickname: String?,
    avatarUrl: String?,
    signature: String,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var playlists by remember { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(loggedIn) {
        if (!loggedIn) {
            playlists = null
            return@LaunchedEffect
        }
        NeteaseRepository
            .userPlaylists()
            .onSuccess { playlists = it }
            .onFailure { error = it.message ?: "歌单加载失败" }
        NeteaseRepository.refreshLikes()
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OnlinePagePadding, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeteaseCover(url = avatarUrl, modifier = Modifier.size(56.dp), cornerRadius = 28.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    OnlineText(
                        text = if (loggedIn) (nickname ?: "网易云用户") else "未登录",
                        size = 17,
                        weight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(3.dp))
                    OnlineText(
                        text = if (loggedIn) signature.ifBlank { "网易云音乐账号已连接" } else "登录后可管理歌单与喜欢的音乐",
                        size = 11,
                        color = colorResource(R.color.text_tertiary),
                        maxLines = 2,
                    )
                }
                if (!loggedIn) {
                    Box(
                        Modifier
                            .background(colorResource(R.color.highlight_red), CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = smartisanClick(onLogin),
                            )
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        OnlineText(text = "登录", size = 13, color = Color.White)
                    }
                }
            }
        }
        if (loggedIn) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OnlinePagePadding, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OnlineShortcut("我喜欢的音乐", Modifier.weight(1f)) {
                        onOpen(OnlineTarget.LikedSongs)
                    }
                    OnlineShortcut("新建歌单", Modifier.weight(1f)) { creating = true }
                }
            }
            item { OnlineSectionTitle("我的歌单") }
            when {
                error != null ->
                    item {
                        OnlineStatusMessage(
                            text = error!!,
                            actionLabel = "重试",
                            onAction = {
                                error = null
                                scope.launch {
                                    NeteaseRepository
                                        .userPlaylists()
                                        .onSuccess { playlists = it }
                                        .onFailure { error = it.message }
                                }
                            },
                        )
                    }
                playlists == null -> item { OnlineStatusMessage(text = "正在加载歌单…") }
                playlists!!.isEmpty() -> item { OnlineStatusMessage(text = "还没有歌单") }
                else ->
                    items(playlists!!, key = { it.id }) { playlist ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick =
                                        smartisanClick {
                                            onOpen(
                                                OnlineTarget.PlaylistDetail(playlist.id, playlist.name)
                                            )
                                        },
                                )
                                .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NeteaseCover(
                                url = playlist.coverUrl,
                                modifier = Modifier.size(48.dp),
                                cornerRadius = 5.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                OnlineText(text = playlist.name, size = 15)
                                Spacer(Modifier.height(2.dp))
                                OnlineText(
                                    text = playlist.trackCount.toString() + " 首",
                                    size = 11,
                                    color = colorResource(R.color.text_tertiary),
                                )
                            }
                            OnlineText(text = "›", size = 18, color = colorResource(R.color.text_disabled_gray))
                        }
                        OnlineDivider()
                    }
            }
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = OnlinePagePadding, vertical = 20.dp)
                        .border(1.dp, colorResource(R.color.input_border), RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick(onLogout),
                        )
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OnlineText(text = "退出网易云账号", size = 14, color = colorResource(R.color.text_tertiary))
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (creating) {
        NeteaseCreatePlaylistDialog(
            onDismiss = { creating = false },
            onCreated = { name ->
                creating = false
                scope.launch {
                    NeteaseRepository
                        .createPlaylist(name)
                        .onSuccess { newName ->
                            playlists = null
                            NeteaseRepository.userPlaylists().onSuccess { playlists = it }
                        }
                        .onFailure { error = it.message ?: "新建歌单失败" }
                }
            },
        )
    }
}

@Composable
private fun OnlineSearchContent(
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    val browser = LocalPlaybackBrowser.current
    var keyword by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NeteaseSearchType.Song) }
    var result by remember { mutableStateOf<NeteaseSearchResult?>(null) }
    var searching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit(text: String) {
        if (text.isBlank() || searching) return
        searching = true
        error = null
        scope.launch {
            NeteaseRepository
                .search(text.trim(), type, limit = 40)
                .onSuccess { result = it }
                .onFailure {
                    result = null
                    error = it.message ?: "搜索失败"
                }
            searching = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .background(colorResource(R.color.surface_raised), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OnlineText(text = "搜索", size = 12, color = colorResource(R.color.text_tertiary))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (keyword.isEmpty()) {
                        OnlineText(
                            text = "歌曲、歌手、专辑、歌单",
                            size = 14,
                            color = colorResource(R.color.text_placeholder),
                        )
                    }
                    BasicTextField(
                        value = keyword,
                        onValueChange = { keyword = it },
                        textStyle =
                            TextStyle(color = colorResource(R.color.text_primary), fontSize = 14.sp),
                        cursorBrush = SolidColor(colorResource(R.color.highlight_red)),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submit(keyword) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick { submit(keyword) },
                    )
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                OnlineText(text = "搜索", size = 14, color = colorResource(R.color.panel_action_text))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = OnlinePagePadding, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchTypeChip("单曲", type == NeteaseSearchType.Song) {
                type = NeteaseSearchType.Song
                if (keyword.isNotBlank()) submit(keyword)
            }
            SearchTypeChip("歌手", type == NeteaseSearchType.Artist) {
                type = NeteaseSearchType.Artist
                if (keyword.isNotBlank()) submit(keyword)
            }
            SearchTypeChip("专辑", type == NeteaseSearchType.Album) {
                type = NeteaseSearchType.Album
                if (keyword.isNotBlank()) submit(keyword)
            }
            SearchTypeChip("歌单", type == NeteaseSearchType.Playlist) {
                type = NeteaseSearchType.Playlist
                if (keyword.isNotBlank()) submit(keyword)
            }
        }
        when {
            searching -> OnlineStatusMessage(text = "正在搜索…")
            error != null -> OnlineStatusMessage(
                text = error!!,
                actionLabel = "重试",
                onAction = { submit(keyword) },
            )
            result == null -> OnlineStatusMessage(text = "输入关键词后回车搜索")
            else -> {
                val current = result!!
                LazyColumn(Modifier.fillMaxSize()) {
                    val songs = current.songs
                    if (songs.isNotEmpty()) {
                        items(songs, key = { "song-" + it.id }) { song ->
                            val index = songs.indexOf(song)
                            OnlineTrackRow(
                                index = index,
                                song = song,
                                playing = playbackState.mediaId == onlineMediaId(song.id),
                                liked = song.id in likedIds,
                                showCover = true,
                                onClick = { playOnlineSongs(browser, songs, index) },
                                onMoreClick = { onTrackMore(song) },
                            )
                        }
                    }
                    val artists = current.artists
                    if (artists.isNotEmpty()) {
                        item(key = "artist-title") { OnlineSectionTitle("歌手") }
                        items(artists, key = { "artist-" + it.id }) { artist ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick =
                                            smartisanClick {
                                                onOpen(OnlineTarget.ArtistDetail(artist.id, artist.name))
                                            },
                                    )
                                    .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NeteaseCover(
                                    url = artist.coverUrl,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 22.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                OnlineText(text = artist.name, size = 15, modifier = Modifier.weight(1f))
                                OnlineText(
                                    text = "›",
                                    size = 18,
                                    color = colorResource(R.color.text_disabled_gray),
                                )
                            }
                        }
                    }
                    val albums = current.albums
                    if (albums.isNotEmpty()) {
                        item(key = "album-title") { OnlineSectionTitle("专辑") }
                        items(albums, key = { "album-" + it.id }) { album ->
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
                                NeteaseCover(url = album.coverUrl, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    OnlineText(text = album.name, size = 15)
                                    OnlineText(
                                        text = album.artistName,
                                        size = 11,
                                        color = colorResource(R.color.text_tertiary),
                                    )
                                }
                            }
                        }
                    }
                    val playlists = current.playlists
                    if (playlists.isNotEmpty()) {
                        item(key = "playlist-title") { OnlineSectionTitle("歌单") }
                        items(playlists, key = { "playlist-" + it.id }) { playlist ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick =
                                            smartisanClick {
                                                onOpen(
                                                    OnlineTarget.PlaylistDetail(playlist.id, playlist.name)
                                                )
                                            },
                                    )
                                    .padding(horizontal = OnlinePagePadding, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NeteaseCover(url = playlist.coverUrl, modifier = Modifier.size(44.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    OnlineText(text = playlist.name, size = 15)
                                    OnlineText(
                                        text = playlist.trackCount.toString() + " 首 · " + playlist.creatorName,
                                        size = 11,
                                        color = colorResource(R.color.text_tertiary),
                                    )
                                }
                            }
                        }
                    }
                    if (
                        songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()
                    ) {
                        item { OnlineStatusMessage(text = "没有找到相关内容") }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SearchTypeChip(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(
                if (active) colorResource(R.color.highlight_red).copy(alpha = 0.12f)
                else colorResource(R.color.surface_raised),
                RoundedCornerShape(14.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onClick),
            )
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        OnlineText(
            text = label,
            size = 12,
            color = if (active) colorResource(R.color.highlight_red) else colorResource(R.color.text_tertiary),
        )
    }
}

