package com.smartisan.music.ui.online

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.session.MediaBrowser
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseAlbum
import com.smartisan.music.data.online.NeteaseArtist
import com.smartisan.music.data.online.NeteaseBanner
import com.smartisan.music.data.online.NeteasePlaylist
import com.smartisan.music.data.online.NeteaseProgram
import com.smartisan.music.data.online.NeteaseRadio
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSearchType
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.data.online.OnlineNeteaseMediaIdPrefix
import com.smartisan.music.data.online.toOnlineMediaItems
import com.smartisan.music.playback.LocalPlaybackBrowser
import com.smartisan.music.playback.replaceQueueAndPlay
import com.smartisan.music.ui.components.SmartisanTitleBar
import com.smartisan.music.ui.components.SmartisanTitleBarAction
import com.smartisan.music.ui.components.rememberSmartisanDrawablePainter
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.components.smartisanPainterBackground
import com.smartisan.music.ui.library.LibraryDivider
import com.smartisan.music.ui.library.LibrarySummaryRow
import com.smartisan.music.ui.library.libraryTexture
import com.smartisan.music.ui.songs.SongPlaybackState
import com.smartisan.music.ui.songs.rememberSongPlaybackState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 在线模块内部的页面目标（不进入全局导航，独立栈管理）。 */
internal sealed interface OnlineTarget {
    data object LikedSongs : OnlineTarget

    data object DailyRecommend : OnlineTarget

    data class PlaylistDetail(val playlistId: Long, val title: String) : OnlineTarget

    data class AlbumDetail(val albumId: Long, val title: String) : OnlineTarget

    data class ArtistDetail(val artistId: Long, val title: String) : OnlineTarget

    data class RadioDetail(val radioId: Long, val title: String) : OnlineTarget

    data object Fm : OnlineTarget

    data class Comments(
        val songId: Long,
        val title: String,
        val artist: String,
        val coverUrl: String? = null,
    ) : OnlineTarget
}

internal fun playOnlineSongs(browser: MediaBrowser?, songs: List<NeteaseSong>, startIndex: Int = 0) {
    if (songs.isEmpty()) return
    val items = songs.toOnlineMediaItems()
    browser.replaceQueueAndPlay(items, startIndex)
}

internal fun onlineMediaId(songId: Long): String = OnlineNeteaseMediaIdPrefix + songId

internal fun onlineTargetTitle(target: OnlineTarget): String {
    return when (target) {
        OnlineTarget.LikedSongs -> "我喜欢的音乐"
        OnlineTarget.DailyRecommend -> "每日推荐"
        is OnlineTarget.PlaylistDetail -> target.title
        is OnlineTarget.AlbumDetail -> target.title
        is OnlineTarget.ArtistDetail -> target.title
        is OnlineTarget.RadioDetail -> target.title
        OnlineTarget.Fm -> "私人FM"
        is OnlineTarget.Comments -> "评论"
    }
}

private val OnlineTabLabels = listOf("我的", "推荐", "电台", "歌单", "艺术家")

private const val TabMine = 0
private const val TabRecommend = 1
private const val TabRadio = 2
private const val TabPlaylist = 3
private const val TabArtist = 4

@Composable
internal fun NeteaseOnlinePage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { NeteaseRepository.initialize(context) }

    val session by NeteaseRepository.session.collectAsState()
    val likedIds by NeteaseRepository.likedSongIds.collectAsState()
    val playbackState = rememberSongPlaybackState()
    val browser = LocalPlaybackBrowser.current
    val scope = rememberCoroutineScope()
    val stack = remember { mutableStateListOf<OnlineTarget>() }
    var tab by remember { mutableStateOf(TabRecommend) }
    var searchOpen by remember { mutableStateOf(false) }
    var actionSong by remember { mutableStateOf<NeteaseSong?>(null) }
    var pendingDelete by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var mineReloadKey by remember { mutableStateOf(0) }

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
        searchOpen = false
        stack.add(target)
    }

    fun play(songs: List<NeteaseSong>, startIndex: Int = 0) {
        playOnlineSongs(browser, songs, startIndex)
    }

    fun confirmDeletePlaylist(playlistId: Long, playlistName: String) {
        pendingDelete = playlistId to playlistName
    }

    fun deletePlaylist() {
        val target = pendingDelete ?: return
        pendingDelete = null
        scope.launch {
            NeteaseRepository
                .deletePlaylist(target.first)
                .onSuccess {
                    showOnlineToast(context, "已删除歌单：" + target.second)
                    mineReloadKey++
                    if (stack.lastOrNull() is OnlineTarget.PlaylistDetail &&
                        (stack.last() as OnlineTarget.PlaylistDetail).playlistId == target.first
                    ) {
                        stack.removeAt(stack.lastIndex)
                    }
                }
                .onFailure { showOnlineToast(context, "删除失败：" + (it.message ?: "未知错误")) }
        }
    }

    val login: () -> Unit = {
        loginLauncher.launch(NeteaseWebLoginActivity.createIntent(context))
    }

    BackHandler(enabled = stack.isNotEmpty() || searchOpen) {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) else searchOpen = false
    }

    Column(modifier.fillMaxSize().libraryTexture()) {
        val resources = LocalResources.current
        val titleText =
            when {
                searchOpen -> resources.getString(R.string.tab_local_search)
                stack.isNotEmpty() -> onlineTargetTitle(stack.last())
                else -> resources.getString(R.string.netease_title)
            }
        SmartisanTitleBar(
            title = titleText,
            navigationIcon =
                if (searchOpen || stack.isNotEmpty()) {
                    SmartisanTitleBarAction(
                        iconRes = R.drawable.standard_icon_back_selector,
                        contentDescription = resources.getString(R.string.back),
                        onClick = {
                            if (searchOpen) {
                                searchOpen = false
                            } else if (stack.isNotEmpty()) {
                                stack.removeAt(stack.lastIndex)
                            }
                        },
                    )
                } else {
                    null
                },
            action =
                if (!searchOpen && stack.isEmpty()) {
                    SmartisanTitleBarAction(
                        iconRes = R.drawable.search_btn_selector,
                        contentDescription = resources.getString(R.string.tab_local_search),
                        onClick = { searchOpen = true },
                    )
                } else {
                    null
                },
        )
        if (stack.isNotEmpty()) {
            OnlineTargetBody(
                target = stack.last(),
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = ::play,
                onTrackMore = { actionSong = it },
                onOpen = ::open,
                onRequestDeletePlaylist = ::confirmDeletePlaylist,
            )
        } else {
            OnlinePillTabs(
                labels = OnlineTabLabels,
                icons =
                    listOf(
                        R.drawable.net_icon_my_music,
                        R.drawable.net_icon_recommend,
                        R.drawable.net_icon_radio,
                        R.drawable.net_icon_collection,
                        R.drawable.net_icon_artist,
                    ),
                selected = tab,
                onSelected = {
                    tab = it
                    searchOpen = false
                },
            )
            LibraryDivider()

            if (searchOpen) {
                OnlineSearchContent(
                    likedIds = likedIds,
                    playbackState = playbackState,
                    onPlay = ::play,
                    onTrackMore = { actionSong = it },
                    onOpen = ::open,
                )
            } else {
                when (tab) {
                    TabMine ->
                        OnlineMineContent(
                            reloadKey = mineReloadKey,
                            loggedIn = session.loggedIn,
                            nickname = session.profile?.nickname,
                            avatarUrl = session.profile?.avatarUrl,
                            signature = session.profile?.signature.orEmpty(),
                            onLogin = login,
                            onLogout = {
                                scope.launch {
                                    NeteaseRepository.signOut()
                                    showOnlineToast(context, "已退出网易云账号")
                                }
                            },
                            onOpen = ::open,
                            onRequestDeletePlaylist = ::confirmDeletePlaylist,
                        )
                    TabRecommend -> OnlineRecommendContent(loggedIn = session.loggedIn, onOpen = ::open)
                    TabRadio -> OnlineRadioContent(onOpen = ::open)
                    TabPlaylist -> OnlinePlaylistTabContent(onOpen = ::open)
                    else -> OnlineArtistTabContent(onOpen = ::open)
                }
            }
        }
    }

    pendingDelete?.let { (playlistId, playlistName) ->
        NeteaseDeletePlaylistDialog(
            playlistName = playlistName,
            onDismiss = { pendingDelete = null },
            onConfirm = ::deletePlaylist,
        )
    }

    actionSong?.let { song ->
        NeteaseSongActionSheet(
            song = song,
            liked = song.id in likedIds,
            onDismiss = { actionSong = null },
            onToast = { showOnlineToast(context, it) },
            onOpenComments = {
                actionSong = null
                open(
                    OnlineTarget.Comments(
                        songId = song.id,
                        title = song.name,
                        artist = song.artistText,
                        coverUrl = song.coverUrl,
                    )
                )
            },
        )
    }
}

@Composable
private fun OnlineTargetBody(
    target: OnlineTarget,
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
    onRequestDeletePlaylist: (Long, String) -> Unit,
) {
    when (target) {
        OnlineTarget.LikedSongs ->
            OnlineSongListPage(
                title = "我喜欢的音乐",
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
            ) { NeteaseRepository.refreshLikes().thenLoadLikedSongs() }
        OnlineTarget.DailyRecommend ->
            OnlineSongListPage(
                title = "每日推荐",
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
            ) { NeteaseRepository.recommendSongs(50) }
        is OnlineTarget.PlaylistDetail ->
            OnlinePlaylistDetailPage(
                playlistId = target.playlistId,
                fallbackTitle = target.title,
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
                onOpen = onOpen,
                onRequestDeletePlaylist = onRequestDeletePlaylist,
            )
        is OnlineTarget.AlbumDetail ->
            OnlineAlbumDetailPage(
                albumId = target.albumId,
                fallbackTitle = target.title,
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
                onOpen = onOpen,
            )
        is OnlineTarget.ArtistDetail ->
            OnlineArtistDetailPage(
                artistId = target.artistId,
                fallbackTitle = target.title,
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
                onOpen = onOpen,
            )
        is OnlineTarget.RadioDetail ->
            OnlineRadioDetailPage(
                radioId = target.radioId,
                fallbackTitle = target.title,
                playbackState = playbackState,
                onPlay = onPlay,
            )
        OnlineTarget.Fm ->
            OnlineFmPage(
                likedIds = likedIds,
                playbackState = playbackState,
                onPlay = onPlay,
                onTrackMore = onTrackMore,
            )
        is OnlineTarget.Comments ->
            OnlineCommentsPage(
                songId = target.songId,
                songTitle = target.title,
                artistText = target.artist,
                coverUrl = target.coverUrl,
            )
    }
}

private suspend fun Result<Set<Long>>.thenLoadLikedSongs(): Result<List<NeteaseSong>> {
    val ids = getOrElse { return Result.failure(it) }.toList()
    if (ids.isEmpty()) return Result.success(emptyList())
    return NeteaseRepository.songDetail(ids)
}

private fun weekdayLabel(): String {
    val labels = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
    val index = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7
    return labels[index]
}

@Composable
private fun OnlineRecommendContent(loggedIn: Boolean, onOpen: (OnlineTarget) -> Unit) {
    @Suppress("UNUSED_EXPRESSION")
    loggedIn
    var banners by remember { mutableStateOf<List<NeteaseBanner>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var topLists by remember { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var daily by remember { mutableStateOf<List<NeteaseSong>>(emptyList()) }
    var fm by remember { mutableStateOf<List<NeteaseSong>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        failed = false
        coroutineScope {
            launch {
                NeteaseRepository.banners().onSuccess { banners = it }.onFailure { failed = true }
            }
            launch {
                NeteaseRepository
                    .recommendSongs(50)
                    .onSuccess { daily = it }
                    .onFailure { failed = true }
            }
            launch {
                NeteaseRepository
                    .personalizedPlaylists(9)
                    .onSuccess { playlists = it }
                    .onFailure { failed = true }
            }
            launch {
                NeteaseRepository.topLists().onSuccess { topLists = it }.onFailure { failed = true }
            }
            launch {
                NeteaseRepository
                    .fmSongs()
                    .onSuccess { fm = it }
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        if (banners.isNotEmpty()) {
            item(key = "banner") {
                OnlineBannerPager(banners = banners, onOpen = onOpen)
            }
        }
        item(key = "jingxuan") { OnlineSectionTitle("网易云精选") }
        item(key = "daily") {
            OnlineFeatureCard(
                label = weekdayLabel(),
                title = "今日推荐歌曲",
                subtitle = if (daily.isEmpty()) "每日 6:00 更新" else daily.size.toString() + " 首歌曲",
                covers = daily.take(3).map { it.coverUrl },
                onClick = { onOpen(OnlineTarget.DailyRecommend) },
            )
        }
        item(key = "fm") {
            OnlineFmCard(
                coverUrl = fm.firstOrNull()?.coverUrl ?: daily.firstOrNull()?.coverUrl,
                onClick = { onOpen(OnlineTarget.Fm) },
            )
        }
        if (playlists.isNotEmpty()) {
            item(key = "playlist-title") {
                OnlineSectionTitle(
                    title = "热门推荐精选集",
                    action = "全部",
                    onActionClick = { onOpen(OnlineTarget.PlaylistDetail(playlists.first().id, playlists.first().name)) },
                )
            }
            item(key = "playlist-row") {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(playlists, key = { "pl-" + it.id }) { playlist ->
                        OnlineCoverCard(
                            coverUrl = playlist.coverUrl,
                            title = playlist.name,
                            subtitle = if (playlist.trackCount > 0) playlist.trackCount.toString() + " 首歌曲" else null,
                            onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
                        )
                    }
                }
            }
        }
        if (topLists.isNotEmpty()) {
            item(key = "toplist-title") { OnlineSectionTitle("热歌人气榜") }
            items(topLists.take(6), key = { "top-" + it.id }) { playlist ->
                OnlineCellRow(
                    coverUrl = playlist.coverUrl,
                    title = playlist.name,
                    subtitle = formatPlayCount(playlist.playCount) + " 播放",
                    onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
                )
            }
        }
        if (failed && banners.isEmpty() && playlists.isEmpty()) {
            item(key = "failed") {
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
private fun OnlineBannerPager(banners: List<NeteaseBanner>, onOpen: (OnlineTarget) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { banners.size })
    LaunchedEffect(banners.size) {
        if (banners.size <= 1) return@LaunchedEffect
        while (true) {
            delay(4500L)
            val next = (pagerState.currentPage + 1) % banners.size
            pagerState.animateScrollToPage(next)
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        HorizontalPager(state = pagerState, pageSpacing = 8.dp) { page ->
            val banner = banners[page]
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick {
                            when (banner.targetType) {
                                1000 ->
                                    onOpen(
                                        OnlineTarget.PlaylistDetail(banner.targetId, banner.title.ifBlank { "歌单" })
                                    )
                                10 ->
                                    onOpen(OnlineTarget.AlbumDetail(banner.targetId, banner.title.ifBlank { "专辑" }))
                                else -> Unit
                            }
                        },
                    )
            ) {
                NeteaseCover(
                    url = banner.imageUrl,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 8.dp,
                )
            }
        }
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(banners.size) { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .size(if (active) 6.dp else 5.dp)
                        .background(
                            if (active) Color.White else Color.White.copy(alpha = 0.55f),
                            RoundedCornerShape(1.dp),
                        )
                )
            }
        }
    }
}

@Composable
private fun OnlinePlaylistTabContent(onOpen: (OnlineTarget) -> Unit) {
    var playlists by remember { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var topLists by remember { mutableStateOf<List<NeteasePlaylist>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        failed = false
        coroutineScope {
            launch {
                NeteaseRepository
                    .personalizedPlaylists(18)
                    .onSuccess { playlists = it }
                    .onFailure { failed = true }
            }
            launch {
                NeteaseRepository.topLists().onSuccess { topLists = it }.onFailure { failed = true }
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "hot") { OnlineSectionTitle("热门推荐精选集") }
        items(playlists, key = { "pl-" + it.id }) { playlist ->
            OnlineCellRow(
                coverUrl = playlist.coverUrl,
                title = playlist.name,
                subtitle =
                    if (playlist.trackCount > 0) playlist.trackCount.toString() + " 首歌曲"
                    else playlist.creatorName,
                onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
            )
        }
        if (topLists.isNotEmpty()) {
            item(key = "top") { OnlineSectionTitle("排行榜") }
            items(topLists, key = { "top-" + it.id }) { playlist ->
                OnlineCellRow(
                    coverUrl = playlist.coverUrl,
                    title = playlist.name,
                    subtitle = formatPlayCount(playlist.playCount) + " 播放",
                    onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
                )
            }
        }
        if (failed && playlists.isEmpty()) {
            item {
                OnlineStatusMessage(
                    text = "歌单加载失败，请检查网络或稍后重试",
                    actionLabel = "重试",
                    onAction = { reloadKey += 1 },
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OnlineArtistTabContent(onOpen: (OnlineTarget) -> Unit) {
    var artists by remember { mutableStateOf<List<NeteaseArtist>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        failed = false
        NeteaseRepository
            .topArtists(30)
            .onSuccess { artists = it }
            .onFailure { failed = true }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "title") { OnlineSectionTitle("热门艺术家") }
        items(artists, key = { "ar-" + it.id }) { artist ->
            val parts = buildList {
                if (artist.aliases.isNotEmpty()) add(artist.aliases.joinToString("/"))
                if (artist.musicSize > 0) add(artist.musicSize.toString() + " 首歌曲")
                if (artist.albumSize > 0) add(artist.albumSize.toString() + " 张专辑")
            }
            OnlineCellRow(
                coverUrl = artist.coverUrl,
                title = artist.name,
                subtitle = parts.joinToString(" · "),
                onClick = { onOpen(OnlineTarget.ArtistDetail(artist.id, artist.name)) },
            )
        }
        if (failed && artists.isEmpty()) {
            item {
                OnlineStatusMessage(
                    text = "艺术家加载失败，请检查网络或稍后重试",
                    actionLabel = "重试",
                    onAction = { reloadKey += 1 },
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OnlineRadioContent(onOpen: (OnlineTarget) -> Unit) {
    var radios by remember { mutableStateOf<List<NeteaseRadio>>(emptyList()) }
    var programs by remember { mutableStateOf<List<NeteaseProgram>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(reloadKey) {
        failed = false
        NeteaseRepository
            .radioRecommend(9)
            .onSuccess { list ->
                radios = list
                val first = list.firstOrNull()
                if (first != null) {
                    NeteaseRepository.djPrograms(first.id, 6).onSuccess { programs = it }
                }
            }
            .onFailure { failed = true }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "radio") { OnlineSectionTitle("网易云电台") }
        item(key = "program") {
            OnlineFeatureCard(
                label = weekdayLabel(),
                title = "今日推荐节目",
                subtitle = if (programs.isEmpty()) "为你挑选的播客节目" else programs.size.toString() + " 期节目",
                covers = programs.take(3).map { it.coverUrl },
                onClick = {
                    radios.firstOrNull()?.let { onOpen(OnlineTarget.RadioDetail(it.id, it.name)) }
                },
            )
        }
        if (radios.isNotEmpty()) {
            item(key = "hot-radio") {
                OnlineSectionTitle(
                    title = "热门播客",
                    action = "全部",
                    onActionClick = { radios.firstOrNull()?.let { onOpen(OnlineTarget.RadioDetail(it.id, it.name)) } },
                )
            }
            item(key = "radio-row") {
                LazyRow(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(radios, key = { "rd-" + it.id }) { radio ->
                        OnlineCoverCard(
                            coverUrl = radio.coverUrl,
                            title = radio.name,
                            subtitle = if (radio.djName.isNotBlank()) radio.djName else null,
                            onClick = { onOpen(OnlineTarget.RadioDetail(radio.id, radio.name)) },
                        )
                    }
                }
            }
        }
        if (failed) {
            item {
                OnlineStatusMessage(
                    text = "电台加载失败，请检查网络或稍后重试",
                    actionLabel = "重试",
                    onAction = { reloadKey += 1 },
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OnlineMineContent(
    reloadKey: Int,
    loggedIn: Boolean,
    nickname: String?,
    avatarUrl: String?,
    signature: String,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpen: (OnlineTarget) -> Unit,
    onRequestDeletePlaylist: (Long, String) -> Unit,
) {
    var playlists by remember { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf(0) }
    var likedCount by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(loggedIn, reloadKey) {
        if (!loggedIn) {
            playlists = null
            return@LaunchedEffect
        }
        NeteaseRepository
            .userPlaylists()
            .onSuccess { playlists = it }
            .onFailure { error = it.message ?: "歌单加载失败" }
        NeteaseRepository.refreshLikes().onSuccess { likedCount = it.size }
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "profile") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = smartisanClick { if (!loggedIn) onLogin() },
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (loggedIn) NeteaseCover(url = avatarUrl, modifier = Modifier.size(48.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    OnlineText(
                        text = if (loggedIn) (nickname ?: "网易云用户") else "未登录",
                        size = 17,
                        weight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(3.dp))
                    OnlineText(
                        text =
                            if (loggedIn) signature.ifBlank { "网易云音乐账号已连接" }
                            else "登录后可同步每日推荐与自建歌单",
                        size = 12,
                        color = colorResource(R.color.text_tertiary),
                        maxLines = 2,
                    )
                }
                if (!loggedIn) {
                    OnlineText(text = "登录", size = 13, color = colorResource(R.color.panel_action_text))
                }
            }
            LibraryDivider()
        }
        item(key = "mine-title") { OnlineSectionTitle("我的音乐") }
        item(key = "filter") {
            OnlineSegmentedBar(
                labels = listOf("全部", "歌单", "专辑", "播客"),
                selected = filter,
                onSelected = { filter = it },
            )
        }
        item(key = "liked") {
            LibrarySummaryRow(
                title = "我喜欢的音乐",
                subtitle =
                    if (loggedIn) "歌单 · " + likedCount.toString() + " 首歌曲" else "登录后同步你标记红心的歌曲",
                onClick = {
                    if (loggedIn) onOpen(OnlineTarget.LikedSongs) else onLogin()
                },
                showArrow = true,
            )
            LibraryDivider()
        }
        item(key = "create") {
            LibrarySummaryRow(
                title = "新建歌单",
                subtitle = "创建一个新的网易云歌单",
                onClick = {
                    if (loggedIn) creating = true else onLogin()
                },
                showArrow = true,
            )
            LibraryDivider()
        }
        when (filter) {
            1, 0 -> {
                val list = playlists.orEmpty()
                items(list, key = { "mine-" + it.id }) { playlist ->
                    OnlineCellRow(
                        coverUrl = playlist.coverUrl,
                        title = playlist.name,
                        subtitle = "歌单 · " + playlist.trackCount.toString() + " 首歌曲",
                        onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
                        onLongClick = { onRequestDeletePlaylist(playlist.id, playlist.name) },
                    )
                }
                if (loggedIn && playlists != null && list.isEmpty()) {
                    item { OnlineStatusMessage(text = "还没有自建歌单") }
                }
            }
            else -> {
                item { OnlineStatusMessage(text = if (loggedIn) "暂无内容" else "登录后可查看") }
            }
        }
        if (error != null) {
            item { OnlineStatusMessage(text = error ?: "") }
        }
        if (loggedIn) {
            item(key = "logout-spacer") { Spacer(Modifier.height(20.dp)) }
            item(key = "logout") {
                LibrarySummaryRow(
                    title = "退出登录",
                    subtitle = "",
                    onClick = onLogout,
                    titleColor = colorResource(R.color.panel_action_text),
                )
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (creating) {
        NeteaseCreatePlaylistDialog(
            onDismiss = { creating = false },
            onCreated = { name ->
                creating = false
                scope.launch {
                    NeteaseRepository
                        .createPlaylist(name)
                        .onSuccess {
                            showOnlineToast(context, "已创建歌单：" + name)
                            NeteaseRepository.userPlaylists().onSuccess { playlists = it }
                        }
                        .onFailure { showOnlineToast(context, "创建失败：" + (it.message ?: "未知错误")) }
                }
            },
        )
    }
}

@Composable
private fun OnlineSearchContent(
    likedIds: Set<Long>,
    playbackState: SongPlaybackState,
    onPlay: (List<NeteaseSong>, Int) -> Unit,
    onTrackMore: (NeteaseSong) -> Unit,
    onOpen: (OnlineTarget) -> Unit,
) {
    var keyword by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(NeteaseSearchType.Song) }
    var result by remember { mutableStateOf<com.smartisan.music.data.online.NeteaseSearchResult?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        keyword = trimmed
        scope.launch {
            loading = true
            failed = false
            NeteaseRepository
                .search(trimmed, type, 30, 0)
                .onSuccess { result = it }
                .onFailure {
                    failed = true
                    result = null
                }
            loading = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .smartisanPainterBackground(
                        rememberSmartisanDrawablePainter(R.drawable.search_field)
                    )
                    .padding(start = 30.dp, end = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Image(
                    rememberSmartisanDrawablePainter(R.drawable.search_bar_left_icon),
                    null,
                    Modifier.size(15.dp),
                )
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle =
                        TextStyle(
                            color = colorResource(R.color.setting_item_text_color),
                            fontSize = 13.5.sp,
                        ),
                    cursorBrush = SolidColor(colorResource(R.color.playing_red)),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit(keyword) }),
                    decorationBox = { inner ->
                        Box {
                            if (keyword.isEmpty()) {
                                OnlineText(
                                    text = "搜索 歌曲、歌手、专辑、歌单、播客",
                                    size = 13,
                                    color = colorResource(R.color.text_placeholder),
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            OnlineText(
                text = "搜索",
                size = 14,
                color = colorResource(R.color.panel_action_text),
                modifier =
                    Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick { submit(keyword) },
                        )
                        .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        OnlineSegmentedBar(
            labels = listOf("单曲", "歌手", "专辑", "歌单", "播客"),
            selected =
                when (type) {
                    NeteaseSearchType.Song -> 0
                    NeteaseSearchType.Artist -> 1
                    NeteaseSearchType.Album -> 2
                    NeteaseSearchType.Playlist -> 3
                    NeteaseSearchType.Radio -> 4
                },
            onSelected = { index ->
                type =
                    when (index) {
                        0 -> NeteaseSearchType.Song
                        1 -> NeteaseSearchType.Artist
                        2 -> NeteaseSearchType.Album
                        3 -> NeteaseSearchType.Playlist
                        else -> NeteaseSearchType.Radio
                    }
                if (keyword.isNotBlank()) submit(keyword)
            },
        )

        val current = result
        LazyColumn(Modifier.fillMaxSize()) {
            if (loading) {
                item { OnlineStatusMessage(text = "正在搜索…") }
            } else if (failed) {
                item {
                    OnlineStatusMessage(
                        text = "搜索失败，请稍后重试",
                        actionLabel = "重试",
                        onAction = { submit(keyword) },
                    )
                }
            } else if (current == null) {
                item { OnlineStatusMessage(text = "输入关键词后回车搜索") }
            } else {
                val songs = current.songs
                val artists = current.artists
                val albums = current.albums
                val playlists = current.playlists
                val radios = current.radios
                if (songs.isNotEmpty()) {
                    item(key = "song-title") { OnlineSectionTitle("单曲") }
                    itemsIndexed(songs, key = { _, song -> "s-" + song.id }) { index, song ->
                        OnlineTrackRow(
                            index = index,
                            song = song,
                            playing = playbackState.mediaId == onlineMediaId(song.id) && playbackState.playing,
                            liked = song.id in likedIds,
                            onClick = { onPlay(songs, index) },
                            onMoreClick = { onTrackMore(song) },
                        )
                    }
                }
                if (artists.isNotEmpty()) {
                    item(key = "artist-title") { OnlineSectionTitle("歌手") }
                    items(artists, key = { "ar-" + it.id }) { artist ->
                        OnlineCellRow(
                            coverUrl = artist.coverUrl,
                            title = artist.name,
                            subtitle = if (artist.albumSize > 0) artist.albumSize.toString() + " 张专辑" else null,
                            onClick = { onOpen(OnlineTarget.ArtistDetail(artist.id, artist.name)) },
                        )
                    }
                }
                if (albums.isNotEmpty()) {
                    item(key = "album-title") { OnlineSectionTitle("专辑") }
                    items(albums, key = { "al-" + it.id }) { album ->
                        OnlineCellRow(
                            coverUrl = album.coverUrl,
                            title = album.name,
                            subtitle = album.artistName,
                            onClick = { onOpen(OnlineTarget.AlbumDetail(album.id, album.name)) },
                        )
                    }
                }
                if (playlists.isNotEmpty()) {
                    item(key = "playlist-title") { OnlineSectionTitle("歌单") }
                    items(playlists, key = { "pl-" + it.id }) { playlist ->
                        OnlineCellRow(
                            coverUrl = playlist.coverUrl,
                            title = playlist.name,
                            subtitle = playlist.trackCount.toString() + " 首 · " + playlist.creatorName,
                            onClick = { onOpen(OnlineTarget.PlaylistDetail(playlist.id, playlist.name)) },
                        )
                    }
                }
                if (radios.isNotEmpty()) {
                    item(key = "radio-title") { OnlineSectionTitle("播客") }
                    items(radios, key = { "rd-" + it.id }) { radio ->
                        OnlineCellRow(
                            coverUrl = radio.coverUrl,
                            title = radio.name,
                            subtitle =
                                buildList {
                                    if (radio.djName.isNotBlank()) add(radio.djName)
                                    if (radio.programCount > 0) add(radio.programCount.toString() + " 期")
                                }.joinToString(" · "),
                            onClick = { onOpen(OnlineTarget.RadioDetail(radio.id, radio.name)) },
                        )
                    }
                }
                if (songs.isEmpty() && artists.isEmpty() && albums.isEmpty() &&
                    playlists.isEmpty() && radios.isEmpty()
                ) {
                    item { OnlineStatusMessage(text = "没有找到相关内容") }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}
