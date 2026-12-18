package com.smartisan.music.playback

import android.content.Context
import android.os.SystemClock
import android.util.LruCache
import androidx.media3.common.MediaItem
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.isOnlineNeteaseMediaItem
import com.smartisan.music.data.online.onlineNeteaseSongId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

internal object NowPlayingLyricsRepository {
    private val cache = object : LruCache<LyricsRequestKey, EmbeddedLyrics>(MaxCachedLyricsLines) {
        override fun sizeOf(key: LyricsRequestKey, value: EmbeddedLyrics): Int {
            return value.lines.size.coerceAtLeast(1)
        }
    }
    private val missingKeys = LruCache<LyricsRequestKey, Long>(MissingLyricsCacheSize)
    private val inFlightLoads = ConcurrentHashMap<LyricsRequestKey, Deferred<EmbeddedLyrics?>>()
    private val loadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun peek(mediaItem: MediaItem): EmbeddedLyrics? {
        return cache.get(mediaItem.lyricsRequestKey())
    }

    suspend fun load(
        context: Context,
        mediaItem: MediaItem,
        rememberMissing: Boolean = true,
    ): EmbeddedLyrics? {
        val appContext = context.applicationContext
        val key = mediaItem.lyricsRequestKey()
        cache.get(key)?.let { return it }
        if (isRecentlyMissing(key)) {
            return null
        }

        val lyrics = loadCoalesced(key) {
            if (isOnlineNeteaseMediaItem(mediaItem)) {
                loadOnlineLyrics(appContext, mediaItem)
            } else {
                loadEmbeddedLyrics(appContext, mediaItem)
            }
        }
        if (lyrics != null) {
            cache.put(key, lyrics)
            missingKeys.remove(key)
        } else if (rememberMissing) {
            missingKeys.put(key, SystemClock.elapsedRealtime())
        }
        return lyrics
    }

    private fun isRecentlyMissing(key: LyricsRequestKey): Boolean {
        val missingAtMs = missingKeys.get(key) ?: return false
        return SystemClock.elapsedRealtime() - missingAtMs < MissingLyricsCooldownMs
    }

    private suspend fun loadCoalesced(
        key: LyricsRequestKey,
        loader: suspend () -> EmbeddedLyrics?,
    ): EmbeddedLyrics? {
        val newLoad = loadScope.async(start = CoroutineStart.LAZY) {
            cache.get(key) ?: loader()
        }
        val activeLoad = inFlightLoads.putIfAbsent(key, newLoad)
        val load = activeLoad ?: newLoad.also { pendingLoad ->
            pendingLoad.invokeOnCompletion {
                inFlightLoads.remove(key, pendingLoad)
            }
            pendingLoad.start()
        }
        if (activeLoad != null) {
            newLoad.cancel()
        }
        return load.await()
    }

    /** 云歌曲：从网络取 LRC 文本，复用本地那套解析器转成同一模型。 */
    private suspend fun loadOnlineLyrics(
        context: Context,
        mediaItem: MediaItem,
    ): EmbeddedLyrics? {
        val songId = onlineNeteaseSongId(mediaItem) ?: return null
        NeteaseRepository.initialize(context)
        val raw = NeteaseRepository.lyric(songId).getOrNull() ?: return null
        if (raw.isBlank()) return null
        return parseEmbeddedLyricsText(raw, hintedByKey = true)
    }
}

private data class LyricsRequestKey(
    val mediaId: String?,
    val mediaUri: String?,
)

private fun MediaItem.lyricsRequestKey(): LyricsRequestKey {
    return LyricsRequestKey(
        mediaId = mediaId.trim().takeIf(String::isNotEmpty),
        mediaUri = localConfiguration?.uri?.toString(),
    )
}

private const val MaxCachedLyricsLines = 8_000
private const val MissingLyricsCacheSize = 128
private const val MissingLyricsCooldownMs = 5 * 60 * 1000L
