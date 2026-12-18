package com.smartisan.music.data.online

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/** 在线歌曲的 mediaId 前缀，播放会话据此把这类条目视为可直接播放的 URL 条目。 */
const val OnlineNeteaseMediaIdPrefix: String = "online-netease-"

/** 标记在线条目的 Bundle key，避免只靠字符串前缀判断。 */
const val OnlineNeteaseExtraKey: String = "com.smartisan.music.extra.ONLINE_NETEASE"

const val OnlineNeteaseSongIdKey: String = "com.smartisan.music.extra.ONLINE_NETEASE_SONG_ID"

fun isOnlineNeteaseMediaItem(item: MediaItem): Boolean {
    if (item.mediaId.startsWith(OnlineNeteaseMediaIdPrefix)) return true
    return item.requestMetadata.extras?.getBoolean(OnlineNeteaseExtraKey, false) == true
}

fun onlineNeteaseSongId(item: MediaItem): Long? {
    val direct = item.requestMetadata.extras?.getLong(OnlineNeteaseSongIdKey) ?: 0L
    if (direct > 0L) return direct
    return item.mediaId.removePrefix(OnlineNeteaseMediaIdPrefix).toLongOrNull()
}

/** 把在线歌曲转成可直接交给 Media3 的条目：媒体地址用网易云外链，封面走 CDN。 */
fun NeteaseSong.toOnlineMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putBoolean(OnlineNeteaseExtraKey, true)
        putLong(OnlineNeteaseSongIdKey, id)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(name)
        .setArtist(artistText)
        .setAlbumTitle(albumName)
        .setArtworkUri(coverUrl?.let(android.net.Uri::parse))
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .build()
    return MediaItem.Builder()
        .setMediaId(OnlineNeteaseMediaIdPrefix + id)
        .setUri(NeteaseApi.songUrl(id))
        .setMediaMetadata(metadata)
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder()
                .setMediaUri(android.net.Uri.parse(NeteaseApi.songUrl(id)))
                .setExtras(extras)
                .build(),
        )
        .build()
}

fun List<NeteaseSong>.toOnlineMediaItems(): List<MediaItem> = map(NeteaseSong::toOnlineMediaItem)
