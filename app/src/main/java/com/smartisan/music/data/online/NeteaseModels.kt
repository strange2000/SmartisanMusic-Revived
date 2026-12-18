package com.smartisan.music.data.online

/** 在线歌曲。durationMs 为毫秒，coverUrl 已带 `?param=` 缩放参数。 */
data class NeteaseSong(
    val id: Long,
    val name: String,
    val artistText: String,
    val artistIds: List<Long> = emptyList(),
    val albumId: Long = 0L,
    val albumName: String = "",
    val coverUrl: String? = null,
    val durationMs: Long = 0L,
    val fee: Int = 0,
    val noCopyright: Boolean = false,
)

data class NeteasePlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val creatorName: String = "",
    val description: String = "",
    val playCount: Long = 0L,
    val subscribed: Boolean = false,
)

data class NeteasePlaylistDetail(
    val playlist: NeteasePlaylist,
    val songs: List<NeteaseSong>,
)

data class NeteaseArtist(
    val id: Long,
    val name: String,
    val coverUrl: String? = null,
    val albumSize: Int = 0,
    val fansCount: Long = 0L,
    val briefDescription: String = "",
    val aliases: List<String> = emptyList(),
    val musicSize: Int = 0,
)

data class NeteaseAlbum(
    val id: Long,
    val name: String,
    val coverUrl: String? = null,
    val artistName: String = "",
    val artistId: Long = 0L,
    val publishTime: Long = 0L,
    val trackCount: Int = 0,
)

data class NeteaseAlbumDetail(
    val album: NeteaseAlbum,
    val description: String = "",
    val songs: List<NeteaseSong> = emptyList(),
)

data class NeteaseBanner(
    val id: Long,
    val imageUrl: String,
    val title: String,
    val targetId: Long = 0L,
    val targetType: Int = 0,
)

/** 播客（电台）与单集节目。 */
data class NeteaseRadio(
    val id: Long,
    val name: String,
    val coverUrl: String? = null,
    val description: String = "",
    val programCount: Int = 0,
    val djName: String = "",
)

data class NeteaseProgram(
    val id: Long,
    val name: String,
    val coverUrl: String? = null,
    val durationMs: Long = 0L,
    val radioId: Long = 0L,
    val radioName: String = "",
    val djName: String = "",
    val mainSongId: Long = 0L,
)

data class NeteaseProfile(
    val userId: Long,
    val nickname: String,
    val avatarUrl: String? = null,
    val signature: String = "",
    val vipType: Int = 0,
)

data class NeteaseSession(
    val loggedIn: Boolean = false,
    val profile: NeteaseProfile? = null,
)

/** 歌曲评论。time 为毫秒时间戳；回复某条评论时 repliedNickname / repliedContent 有值。 */
data class NeteaseComment(
    val id: Long,
    val userId: Long = 0L,
    val nickname: String = "",
    val avatarUrl: String? = null,
    val content: String = "",
    val time: Long = 0L,
    val likedCount: Int = 0,
    val liked: Boolean = false,
    val repliedNickname: String? = null,
    val repliedContent: String? = null,
)

data class NeteaseCommentPage(
    val hot: List<NeteaseComment> = emptyList(),
    val comments: List<NeteaseComment> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
)

/** 搜索类型，与网易云 `type` 参数一致。 */
enum class NeteaseSearchType(val value: Int) {
    Song(1),
    Album(10),
    Artist(100),
    Playlist(1000),
    Radio(1009),
}

data class NeteaseSearchResult(
    val songs: List<NeteaseSong> = emptyList(),
    val artists: List<NeteaseArtist> = emptyList(),
    val albums: List<NeteaseAlbum> = emptyList(),
    val playlists: List<NeteasePlaylist> = emptyList(),
    val radios: List<NeteaseRadio> = emptyList(),
    val hasMore: Boolean = false,
)
