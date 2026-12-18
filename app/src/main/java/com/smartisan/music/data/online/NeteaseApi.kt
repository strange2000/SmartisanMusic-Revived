package com.smartisan.music.data.online

import org.json.JSONArray
import org.json.JSONObject

/**
 * 网易云接口映射。接口路径与参数取自 3.0.1 版本 APK 的实际调用，配合 [NeteaseHttp] 的 weapi/eapi 封装。
 */
internal object NeteaseApi {

    private const val InterfaceHost = "interface.music.163.com"
    private const val CoverSize = 500

    fun account(): NeteaseProfile? {
        val json = NeteaseHttp.postWeapi("/api/nuser/account/get", JSONObject())
        val profile = json.optJSONObject("profile") ?: return null
        return parseProfile(profile)
    }

    fun recommendSongs(limit: Int = 30): List<NeteaseSong> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("total", true)
            .put("n", 1000)
        val json = NeteaseHttp.postEapi(InterfaceHost, "/v3/discovery/recommend/songs", payload)
        val data = json.optJSONObject("data") ?: return emptyList()
        return parseSongArray(data.optJSONArray("dailySongs"))
    }

    fun songDetail(ids: List<Long>): List<NeteaseSong> {
        if (ids.isEmpty()) return emptyList()
        val array = JSONArray()
        ids.forEach { array.put(JSONObject().put("id", it)) }
        val payload = JSONObject().put("c", array.toString())
        val json = NeteaseHttp.postEapi(InterfaceHost, "/v3/song/detail", payload)
        return parseSongArray(json.optJSONArray("songs"))
    }

    private fun songDetailPaged(ids: List<Long>): List<NeteaseSong> = buildList {
        for (chunk in ids.chunked(400)) {
            addAll(songDetail(chunk))
        }
    }

    fun songUrl(songId: Long): String = "https://music.163.com/song/media/outer/url?id=$songId"

    fun lyric(songId: Long): String {
        val payload = JSONObject()
            .put("id", songId)
            .put("cp", false)
            .put("lv", 1)
            .put("kv", 1)
            .put("tv", 1)
            .put("rv", 1)
        val json = NeteaseHttp.postWeapi("/api/song/lyric", payload)
        return json.optJSONObject("lrc")?.optString("lyric").orEmpty()
    }

    fun banners(): List<NeteaseBanner> {
        val payload = JSONObject().put("clientType", "pc")
        val json = NeteaseHttp.postWeapi("/api/v2/banner/get", payload)
        val array = json.optJSONArray("banners") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val image = item.optString("imageUrl").ifBlank { item.optString("pic") }
                if (image.isBlank()) continue
                add(
                    NeteaseBanner(
                        id = item.optLong("bannerId"),
                        imageUrl = artwork(image, CoverSize) ?: image,
                        title = item.optString("typeTitle"),
                        targetId = item.optLong("targetId"),
                        targetType = item.optInt("targetType"),
                    ),
                )
            }
        }
    }

    fun personalizedPlaylists(limit: Int = 12): List<NeteasePlaylist> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("total", true)
            .put("n", 1000)
        val json = NeteaseHttp.postWeapi("/api/personalized/playlist", payload)
        return parsePlaylistArray(json.optJSONArray("result"))
    }

    fun newAlbums(): List<NeteaseAlbum> {
        val payload = JSONObject()
            .put("area", "ALL")
            .put("limit", 20)
            .put("offset", 0)
            .put("total", true)
        val json = NeteaseHttp.postWeapi("/api/album/new", payload)
        return parseAlbumArray(json.optJSONArray("albums"))
    }

    fun topLists(): List<NeteasePlaylist> {
        val json = NeteaseHttp.postWeapi("/api/toplist/detail", JSONObject())
        return parsePlaylistArray(json.optJSONArray("list"))
    }

    fun topArtists(limit: Int = 30): List<NeteaseArtist> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("offset", 0)
            .put("total", true)
        val json = NeteaseHttp.postWeapi("/api/artist/top", payload)
        val artists = json.optJSONArray("artists") ?: return emptyList()
        return buildList {
            for (index in 0 until artists.length()) {
                val item = artists.optJSONObject(index) ?: continue
                val name = item.optString("name")
                if (name.isBlank()) continue
                val aliasArray = item.optJSONArray("alias")
                val aliases =
                    buildList {
                        if (aliasArray != null) {
                            for (i in 0 until aliasArray.length()) {
                                val alias = aliasArray.optString(i)
                                if (alias.isNotBlank()) add(alias)
                            }
                        }
                    }
                add(
                    NeteaseArtist(
                        id = item.optLong("id"),
                        name = name,
                        coverUrl = artwork(item.optString("picUrl"), CoverSize),
                        albumSize = item.optInt("albumSize"),
                        aliases = aliases,
                        musicSize = item.optInt("musicSize"),
                    )
                )
            }
        }
    }

    fun search(keyword: String, type: NeteaseSearchType, limit: Int, offset: Int): NeteaseSearchResult {
        val payload = JSONObject()
            .put("s", keyword)
            .put("type", type.value)
            .put("limit", limit)
            .put("offset", offset)
            .put("total", true)
        val json = NeteaseHttp.postWeapi("/api/cloudsearch/pc", payload)
        val result = json.optJSONObject("result") ?: return NeteaseSearchResult()
        return NeteaseSearchResult(
            songs = parseSongArray(result.optJSONArray("songs")),
            artists = parseArtistArray(result.optJSONArray("artists")),
            albums = parseAlbumArray(result.optJSONArray("albums")),
            playlists = parsePlaylistArray(result.optJSONArray("playlists")),
            radios = parseRadioArray(result.optJSONArray("djRadios")),
            hasMore = result.optBoolean("more"),
        )
    }

    fun likedSongIds(): List<Long> {
        val json = NeteaseHttp.postWeapi("/api/song/like/get", JSONObject())
        val ids = json.optJSONArray("ids") ?: return emptyList()
        return buildList {
            for (index in 0 until ids.length()) {
                val value = ids.optLong(index)
                if (value > 0) add(value)
            }
        }
    }

    fun setSongLiked(songId: Long, liked: Boolean): Boolean {
        val payload = JSONObject()
            .put("trackId", songId)
            .put("like", liked)
            .put("timestamp", System.currentTimeMillis())
        val json = NeteaseHttp.postWeapi("/api/song/like", payload)
        return json.optInt("code") == 200
    }

    fun userPlaylists(userId: Long): List<NeteasePlaylist> {
        val payload = JSONObject()
            .put("uid", userId)
            .put("limit", 1000)
            .put("offset", 0)
            .put("includeVideo", false)
        val json = NeteaseHttp.postWeapi("/api/user/playlist", payload)
        return parsePlaylistArray(json.optJSONArray("playlist"))
    }

    fun playlistDetail(playlistId: Long): NeteasePlaylistDetail? {
        val payload = JSONObject()
            .put("id", playlistId)
            .put("n", 1000)
            .put("s", 8)
        val json = NeteaseHttp.postWeapi("/api/v6/playlist/detail", payload)
        val playlist = json.optJSONObject("playlist") ?: return null
        val tracks = parseSongArray(playlist.optJSONArray("tracks")).toMutableList()
        val expectedCount = playlist.optInt("trackCount")
        if (expectedCount > tracks.size) {
            val ids = playlist.optJSONArray("trackIds")
            val allIds = buildList {
                if (ids != null) {
                    for (index in 0 until ids.length()) {
                        val id = ids.optJSONObject(index)?.optLong("id") ?: 0L
                        if (id > 0L) add(id)
                    }
                }
            }
            if (allIds.isNotEmpty()) {
                val full = songDetailPaged(allIds)
                if (full.size > tracks.size) return NeteasePlaylistDetail(
                    playlist = parsePlaylist(playlist),
                    songs = full,
                )
            }
        }
        return NeteasePlaylistDetail(
            playlist = parsePlaylist(playlist),
            songs = parseSongArray(playlist.optJSONArray("tracks")),
        )
    }

    fun createPlaylist(name: String): Long? {
        val payload = JSONObject().put("name", name)
        val json = NeteaseHttp.postWeapi("/api/playlist/create", payload)
        return json.optJSONObject("playlist")?.optLong("id")?.takeIf { it > 0 }
    }

    fun deletePlaylist(playlistId: Long): Boolean {
        val payload = JSONObject().put("ids", "[$playlistId]")
        val json = NeteaseHttp.postWeapi("/api/playlist/remove", payload)
        return json.optInt("code") == 200
    }

    fun manipulatePlaylistTracks(playlistId: Long, songIds: List<Long>, add: Boolean): Boolean {
        if (songIds.isEmpty()) return false
        val payload = JSONObject()
            .put("op", if (add) "add" else "del")
            .put("pid", playlistId)
            .put("trackIds", songIds.joinToString(prefix = "[", postfix = "]"))
            .put("imme", true)
        val json = NeteaseHttp.postWeapi("/api/playlist/manipulate/tracks", payload)
        return json.optInt("code") == 200 ||
            json.optInt("status") == 200
    }

    fun artistDetail(artistId: Long): NeteaseArtist? {
        val payload = JSONObject().put("id", artistId)
        val json = NeteaseHttp.postWeapi("/api/artist/head/info/get", payload)
        val artist = json.optJSONObject("data") ?: return null
        val brief = artist.optJSONObject("briefDesc")
        return NeteaseArtist(
            id = artist.optLong("id", artistId),
            name = artist.optString("name"),
            coverUrl = artwork(
                artist.optString("cover").ifBlank { artist.optString("avatar") },
                CoverSize,
            ),
            albumSize = artist.optInt("albumSize"),
            fansCount = artist.optLong("fansCount"),
            briefDescription = brief?.textOrEmpty("briefDesc").orEmpty(),
        )
    }

    fun artistAlbums(artistId: Long, limit: Int = 30, offset: Int = 0): List<NeteaseAlbum> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("offset", offset)
            .put("total", true)
        val json = NeteaseHttp.postWeapi("/api/artist/albums/$artistId", payload)
        return parseAlbumArray(json.optJSONArray("hotAlbums"))
    }

    fun albumDetail(albumId: Long): NeteaseAlbumDetail? {
        val json = NeteaseHttp.postWeapi("/api/v1/album/$albumId", JSONObject())
        val album = json.optJSONObject("album") ?: return null
        return NeteaseAlbumDetail(
            album = parseAlbum(album),
            description = album.textOrEmpty("description"),
            songs = parseSongArray(json.optJSONArray("songs")),
        )
    }

    fun radioRecommend(limit: Int = 12): List<NeteaseRadio> {
        val payload = JSONObject()
            .put("limit", limit)
            .put("offset", 0)
        val json = NeteaseHttp.postWeapi("/api/djradio/recommend/v1", payload)
        return parseRadioArray(json.optJSONArray("djRadios"))
    }

    /** 私人FM：一次性返回若干首推荐歌曲。 */
    fun fmSongs(): List<NeteaseSong> {
        val json = NeteaseHttp.postWeapi("/api/v1/radio/get", JSONObject())
        val code = json.optInt("code")
        if (code != 200) {
            throw IllegalStateException(if (code == 301) "请先登录网易云账号" else "私人FM获取失败（code=$code）")
        }
        return parseSongArray(json.optJSONArray("data"))
    }

    fun renamePlaylist(playlistId: Long, name: String): Boolean {
        val payload = JSONObject()
            .put("id", playlistId)
            .put("name", name)
        val json = NeteaseHttp.postWeapi("/api/playlist/update/name", payload)
        val code = json.optInt("code")
        if (code != 200) {
            throw IllegalStateException(if (code == 301) "请先登录网易云账号" else "歌单重命名失败（code=$code）")
        }
        return true
    }

    // ---- 歌曲评论（贴吧/云村）----

    fun comments(songId: Long, offset: Int = 0, limit: Int = 20): NeteaseCommentPage {
        val threadId = "R_SO_4_$songId"
        val payload = JSONObject()
            .put("rid", threadId)
            .put("offset", offset)
            .put("total", true)
            .put("limit", limit)
            .put("csrf_token", "")
        val json = NeteaseHttp.postWeapi("/api/v1/resource/comments/$threadId", payload)
        return NeteaseCommentPage(
            hot = parseCommentArray(json.optJSONArray("hotComments")),
            comments = parseCommentArray(json.optJSONArray("comments")),
            total = json.optInt("total"),
            hasMore = json.optBoolean("more"),
        )
    }

    fun postComment(songId: Long, content: String): Boolean {
        val payload = JSONObject()
            .put("threadId", "R_SO_4_$songId")
            .put("content", content)
        val json = NeteaseHttp.postWeapi("/api/resource/comments/add", payload)
        val code = json.optInt("code")
        if (code != 200) {
            throw IllegalStateException(if (code == 301) "请先登录网易云账号" else "评论发送失败（code=$code）")
        }
        return true
    }

    /** 点赞/取消点赞评论：接口要求同时带 threadId，否则返回 400 参数错误。 */
    fun likeComment(songId: Long, commentId: Long, like: Boolean): Boolean {
        val payload = JSONObject()
            .put("threadId", "R_SO_4_$songId")
            .put("commentId", commentId)
            .put("like", like)
        val json = NeteaseHttp.postWeapi("/api/v1/comment/like", payload)
        val code = json.optInt("code")
        if (code != 200) {
            throw IllegalStateException(if (code == 301) "请先登录网易云账号" else "评论点赞失败（code=$code）")
        }
        return true
    }

    private fun parseCommentArray(array: JSONArray?): List<NeteaseComment> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val comment = parseComment(item) ?: continue
                add(comment)
            }
        }
    }

    private fun parseComment(json: JSONObject): NeteaseComment? {
        val id = json.optLong("commentId")
        if (id <= 0L) return null
        val user = json.optJSONObject("user")
        val replied = json.optJSONArray("beReplied")?.optJSONObject(0)
        return NeteaseComment(
            id = id,
            userId = user?.optLong("userId") ?: 0L,
            nickname = user?.optString("nickname").orEmpty(),
            avatarUrl = artwork(user?.optString("avatarUrl"), 120),
            content = json.textOrEmpty("content"),
            time = json.optLong("time"),
            likedCount = json.optInt("likedCount"),
            liked = json.optBoolean("liked"),
            repliedNickname =
                replied?.optJSONObject("user")?.optString("nickname").orEmpty().ifBlank { null },
            repliedContent = replied?.optString("content").orEmpty().ifBlank { null },
        )
    }

    fun djPrograms(radioId: Long, limit: Int = 50): List<NeteaseProgram> {
        val payload = JSONObject()
            .put("radioId", radioId)
            .put("limit", limit)
            .put("offset", 0)
            .put("asc", false)
        val json = NeteaseHttp.postWeapi("/api/dj/program/byradio", payload)
        val array = json.optJSONArray("programs") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val mainSong = item.optJSONObject("mainSong")
                add(
                    NeteaseProgram(
                        id = item.optLong("id"),
                        name = item.optString("name"),
                        coverUrl = artwork(item.optString("coverUrl"), CoverSize),
                        durationMs = item.optLong("duration"),
                        radioId = item.optJSONObject("radio")?.optLong("id") ?: radioId,
                        radioName = item.optJSONObject("radio")?.optString("name").orEmpty(),
                        djName = item.optJSONObject("dj")?.optString("nickname").orEmpty(),
                        mainSongId = mainSong?.optLong("id") ?: 0L,
                    ),
                )
            }
        }
    }

    // ---- 解析辅助 ----

    private fun parseProfile(json: JSONObject): NeteaseProfile = NeteaseProfile(
        userId = json.optLong("userId"),
        nickname = json.optString("nickname"),
        avatarUrl = artwork(json.optString("avatarUrl"), 200),
        signature = json.optString("signature"),
        vipType = json.optInt("vipType"),
    )

    private fun parseSongArray(array: JSONArray?): List<NeteaseSong> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val song = parseSong(item) ?: continue
                add(song)
            }
        }
    }

    private fun parseSong(json: JSONObject): NeteaseSong? {
        val id = json.optLong("id")
        if (id <= 0L) return null
        val artists = json.optJSONArray("ar") ?: json.optJSONArray("artists")
        val album = json.optJSONObject("al") ?: json.optJSONObject("album")
        val artistIds = mutableListOf<Long>()
        val artistNames = mutableListOf<String>()
        if (artists != null) {
            for (index in 0 until artists.length()) {
                val artist = artists.optJSONObject(index) ?: continue
                artist.optLong("id").takeIf { it > 0 }?.let(artistIds::add)
                artist.optString("name").takeIf(String::isNotBlank)?.let(artistNames::add)
            }
        }
        val cover = album?.optString("picUrl").orEmpty()
        return NeteaseSong(
            id = id,
            name = json.optString("name"),
            artistText = artistNames.joinToString("/"),
            artistIds = artistIds,
            albumId = album?.optLong("id") ?: 0L,
            albumName = album?.optString("name").orEmpty(),
            coverUrl = artwork(cover, CoverSize),
            durationMs = json.optLong("dt").takeIf { it > 0 } ?: json.optLong("duration"),
            fee = json.optInt("fee"),
            noCopyright = json.optJSONObject("noCopyrightRcmd") != null,
        )
    }

    /** org.json reports a JSON null as the literal text "null"; those fields are absent text. */
    private fun JSONObject.textOrEmpty(key: String): String =
        if (isNull(key)) "" else optString(key)

    private fun parsePlaylistArray(array: JSONArray?): List<NeteasePlaylist> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(parsePlaylist(item))
            }
        }
    }

    private fun parsePlaylist(json: JSONObject): NeteasePlaylist = NeteasePlaylist(
        id = json.optLong("id"),
        name = json.optString("name"),
        coverUrl = artwork(
            json.optString("coverImgUrl").ifBlank { json.optString("picUrl") },
            CoverSize,
        ),
        trackCount = json.optInt("trackCount"),
        creatorName = json.optJSONObject("creator")?.optString("nickname").orEmpty(),
        description = json.textOrEmpty("description"),
        playCount = json.optLong("playCount"),
        subscribed = json.optBoolean("subscribed"),
    )

    private fun parseAlbumArray(array: JSONArray?): List<NeteaseAlbum> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(parseAlbum(item))
            }
        }
    }

    private fun parseRadioArray(array: JSONArray?): List<NeteaseRadio> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                add(
                    NeteaseRadio(
                        id = item.optLong("id"),
                        name = item.optString("name"),
                        coverUrl = artwork(item.optString("picUrl"), CoverSize),
                        description = item.textOrEmpty("desc"),
                        programCount = item.optInt("programCount"),
                        djName = item.optJSONObject("dj")?.optString("nickname").orEmpty(),
                    ),
                )
            }
        }
    }

    private fun parseAlbum(json: JSONObject): NeteaseAlbum {
        val artist = json.optJSONObject("artist")
            ?: json.optJSONArray("artists")?.optJSONObject(0)
        return NeteaseAlbum(
            id = json.optLong("id"),
            name = json.optString("name"),
            coverUrl = artwork(json.optString("picUrl"), CoverSize),
            artistName = artist?.optString("name").orEmpty(),
            artistId = artist?.optLong("id") ?: 0L,
            publishTime = json.optLong("publishTime"),
            trackCount = json.optInt("size").takeIf { it > 0 } ?: json.optInt("trackCount"),
        )
    }

    private fun parseArtistArray(array: JSONArray?): List<NeteaseArtist> {
        if (array == null) return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optLong("id")
                if (id <= 0) continue
                add(
                    NeteaseArtist(
                        id = id,
                        name = item.optString("name"),
                        coverUrl = artwork(
                            item.optString("picUrl").ifBlank { item.optString("img1v1Url") },
                            CoverSize,
                        ),
                        albumSize = item.optInt("albumSize"),
                        fansCount = item.optLong("fansCount"),
                    ),
                )
            }
        }
    }

    fun artwork(url: String?, size: Int): String? {
        val raw = url?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (!raw.startsWith("http")) return null
        return if (raw.contains('?')) "$raw&param=${size}y$size" else "$raw?param=${size}y$size"
    }
}
