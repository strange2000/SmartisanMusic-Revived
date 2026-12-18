package com.smartisan.music.data.online

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 网易云仓库：会话状态 + 所有接口调用。
 *
 * 全部方法在 IO 线程执行，失败以 [Result] 返回，调用方负责展示错误。
 */
object NeteaseRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var store: NeteaseStore? = null

    private val _session = MutableStateFlow(NeteaseSession())
    val session: StateFlow<NeteaseSession> = _session.asStateFlow()

    private val _likedSongIds = MutableStateFlow<Set<Long>>(emptySet())
    val likedSongIds: StateFlow<Set<Long>> = _likedSongIds.asStateFlow()

    private val _profile = MutableStateFlow<NeteaseProfile?>(null)
    val profile: StateFlow<NeteaseProfile?> = _profile.asStateFlow()

    fun initialize(context: Context) {
        if (store != null) return
        val created = NeteaseStore(context.applicationContext)
        store = created
        scope.launch {
            created.cookie.collect { cookie ->
                if (cookie.isBlank()) {
                    NeteaseHttp.clearCookie()
                } else {
                    NeteaseHttp.replaceCookie(cookie)
                }
                _session.value = NeteaseSession(
                    loggedIn = cookie.isNotBlank(),
                    profile = _profile.value,
                )
            }
        }
        scope.launch {
            created.profile.collect { cached ->
                _profile.value = cached
                _session.value = _session.value.copy(profile = cached)
            }
        }
        scope.launch {
            created.likedSongIds.collect { _likedSongIds.value = it }
        }
    }

    val isLoggedIn: Boolean
        get() = NeteaseHttp.cookie().isNotBlank()

    suspend fun signInWithCookie(cookie: String): Result<NeteaseProfile> = runCatchingIo {
        val normalized = cookie.trim()
        require(normalized.isNotEmpty()) { "登录信息为空" }
        NeteaseHttp.replaceCookie(normalized)
        val fetched = NeteaseApi.account() ?: error("登录信息已失效，请重新登录")
        store?.commitCookie(NeteaseHttp.cookie())
        store?.commitProfile(fetched)
        _profile.value = fetched
        _session.value = NeteaseSession(loggedIn = true, profile = fetched)
        refreshLikedIds()
        fetched
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        NeteaseHttp.clearCookie()
        store?.clear()
        _profile.value = null
        _likedSongIds.value = emptySet()
        _session.value = NeteaseSession()
    }

    suspend fun refreshProfile(): NeteaseProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val fetched = NeteaseApi.account() ?: return@runCatching null
            store?.commitProfile(fetched)
            _profile.value = fetched
            _session.value = _session.value.copy(loggedIn = true, profile = fetched)
            fetched
        }.getOrNull()
    }

    private suspend fun refreshLikedIds() {
        runCatching { NeteaseApi.likedSongIds().toSet() }
            .onSuccess { ids ->
                _likedSongIds.value = ids
                store?.commitLikedIds(ids)
            }
    }

    suspend fun recommendSongs(limit: Int = 30): Result<List<NeteaseSong>> =
        runCatchingIo { NeteaseApi.recommendSongs(limit) }

    suspend fun banners(): Result<List<NeteaseBanner>> = runCatchingIo { NeteaseApi.banners() }

    suspend fun personalizedPlaylists(limit: Int = 12): Result<List<NeteasePlaylist>> =
        runCatchingIo { NeteaseApi.personalizedPlaylists(limit) }

    suspend fun newAlbums(): Result<List<NeteaseAlbum>> = runCatchingIo { NeteaseApi.newAlbums() }

    suspend fun topLists(): Result<List<NeteasePlaylist>> = runCatchingIo { NeteaseApi.topLists() }

    suspend fun topArtists(limit: Int = 30): Result<List<NeteaseArtist>> =
        runCatchingIo { NeteaseApi.topArtists(limit) }

    suspend fun search(
        keyword: String,
        type: NeteaseSearchType,
        limit: Int = 30,
        offset: Int = 0,
    ): Result<NeteaseSearchResult> = runCatchingIo {
        NeteaseApi.search(keyword, type, limit, offset)
    }

    suspend fun songDetail(ids: List<Long>): Result<List<NeteaseSong>> =
        runCatchingIo { NeteaseApi.songDetail(ids) }

    suspend fun lyric(songId: Long): Result<String> = runCatchingIo { NeteaseApi.lyric(songId) }

    suspend fun refreshLikes(): Result<Set<Long>> = runCatchingIo {
        val ids = NeteaseApi.likedSongIds().toSet()
        _likedSongIds.value = ids
        store?.commitLikedIds(ids)
        ids
    }

    suspend fun setSongLiked(songId: Long, liked: Boolean): Result<Boolean> = runCatchingIo {
        val ok = NeteaseApi.setSongLiked(songId, liked)
        if (ok) {
            val updated = if (liked) _likedSongIds.value + songId else _likedSongIds.value - songId
            _likedSongIds.value = updated
            store?.commitLikedIds(updated)
        }
        ok
    }

    suspend fun userPlaylists(): Result<List<NeteasePlaylist>> = runCatchingIo {
        val userId = _profile.value?.userId ?: error("请先登录网易云账号")
        NeteaseApi.userPlaylists(userId)
    }

    suspend fun playlistDetail(playlistId: Long): Result<NeteasePlaylistDetail> =
        runCatchingIo { NeteaseApi.playlistDetail(playlistId) ?: error("歌单不存在") }

    suspend fun createPlaylist(name: String): Result<Long> =
        runCatchingIo { NeteaseApi.createPlaylist(name) ?: error("创建歌单失败") }

    suspend fun deletePlaylist(playlistId: Long): Result<Boolean> =
        runCatchingIo { NeteaseApi.deletePlaylist(playlistId) }

    suspend fun updatePlaylistTracks(
        playlistId: Long,
        songIds: List<Long>,
        add: Boolean,
    ): Result<Boolean> = runCatchingIo {
        NeteaseApi.manipulatePlaylistTracks(playlistId, songIds, add)
    }

    suspend fun artistDetail(artistId: Long): Result<NeteaseArtist> =
        runCatchingIo { NeteaseApi.artistDetail(artistId) ?: error("歌手不存在") }

    suspend fun artistAlbums(artistId: Long, limit: Int = 30, offset: Int = 0): Result<List<NeteaseAlbum>> =
        runCatchingIo { NeteaseApi.artistAlbums(artistId, limit, offset) }

    suspend fun albumDetail(albumId: Long): Result<NeteaseAlbumDetail> =
        runCatchingIo { NeteaseApi.albumDetail(albumId) ?: error("专辑不存在") }

    suspend fun radioRecommend(limit: Int = 12): Result<List<NeteaseRadio>> =
        runCatchingIo { NeteaseApi.radioRecommend(limit) }

    suspend fun djPrograms(radioId: Long, limit: Int = 50): Result<List<NeteaseProgram>> =
        runCatchingIo { NeteaseApi.djPrograms(radioId, limit) }

    suspend fun comments(songId: Long, offset: Int = 0, limit: Int = 20): Result<NeteaseCommentPage> =
        runCatchingIo { NeteaseApi.comments(songId, offset, limit) }

    suspend fun postComment(songId: Long, content: String): Result<Boolean> =
        runCatchingIo { NeteaseApi.postComment(songId, content) }

    suspend fun likeComment(songId: Long, commentId: Long, like: Boolean): Result<Boolean> =
        runCatchingIo { NeteaseApi.likeComment(songId, commentId, like) }

    suspend fun fmSongs(): Result<List<NeteaseSong>> = runCatchingIo { NeteaseApi.fmSongs() }

    suspend fun renamePlaylist(playlistId: Long, name: String): Result<Boolean> =
        runCatchingIo { NeteaseApi.renamePlaylist(playlistId, name) }

    private suspend fun <T> runCatchingIo(block: suspend () -> T): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching { block() }
                .onFailure { error ->
                    android.util.Log.e("NeteaseRepo", "request failed: " + error.javaClass.name + " / " + error.message, error)
                }
        }
}
