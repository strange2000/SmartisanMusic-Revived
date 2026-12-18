@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.smartisan.music.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.smartisan.music.MainActivity
import com.smartisan.music.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Flyme 状态栏歌词。
 *
 * Flyme 把通知的 tickerText 当作状态栏歌词显示：通知带上 FLAG_ALWAYS_SHOW_TICKER /
 * FLAG_ONLY_UPDATE_TICKER（android.app.Notification 的私有常量 0x1000000 / 0x2000000）后，
 * 系统会把 ticker 一直留在状态栏，而不是像 AOSP 那样滚动一次就消失。这里用一条与播放会话
 * 共享 MediaSession、低优先级的通知承载当前歌词行，随播放进度更新 ticker。
 *
 * 私有常量通过反射读取，非 Flyme 系统读不到字段，整个功能自动关闭。
 */
internal class FlymeStatusBarLyrics(
    context: Context,
    private val player: Player,
    private val mediaSession: MediaSession,
    private val scope: CoroutineScope,
) {
    private val appContext = context.applicationContext
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)
    private val contentIntent: PendingIntent = PendingIntent.getActivity(
        appContext,
        NotificationRequestCode,
        MainActivity.createOpenPlaybackIntent(appContext),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    private val tickerFlags: Int? by lazy {
        runCatching {
            val clazz = Class.forName("android.app.Notification")
            val alwaysShow =
                clazz.getDeclaredField("FLAG_ALWAYS_SHOW_TICKER").getInt(null)
            val onlyUpdate =
                clazz.getDeclaredField("FLAG_ONLY_UPDATE_TICKER").getInt(null)
            alwaysShow or onlyUpdate
        }.getOrNull()
    }

    private var pollJob: Job? = null
    private var activeMediaId: String? = null
    private var lyrics: EmbeddedLyrics? = null
    private var notificationVisible = false
    private var postedLine: String? = null
    private var postedTitle: String? = null
    private var postedAtElapsedMs = 0L

    fun start() {
        val flags = tickerFlags ?: return
        Log.i(Tag, "Flyme status bar lyrics enabled, ticker flags=0x${flags.toString(16)}")
        ensureChannel()
        pollJob = scope.launch {
            while (isActive) {
                try {
                    tick()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    Log.w(Tag, "tick failed", error)
                }
                delay(if (player.isPlaying) PlayingPollIntervalMs else PausedPollIntervalMs)
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        dismissNotification()
        activeMediaId = null
        lyrics = null
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            ChannelId,
            ChannelName,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            enableLights(false)
        }
        notificationManager?.createNotificationChannel(channel)
    }

    private suspend fun tick() {
        val item = player.currentMediaItem
        val playbackState = player.playbackState
        if (
            item == null ||
            playbackState == Player.STATE_IDLE ||
            playbackState == Player.STATE_ENDED
        ) {
            activeMediaId = null
            lyrics = null
            dismissNotification()
            return
        }

        val mediaId = item.mediaId
        if (mediaId != activeMediaId) {
            activeMediaId = mediaId
            lyrics = NowPlayingLyricsRepository.peek(item)
            dismissNotification()
        }

        var currentLyrics = lyrics
        if (currentLyrics == null) {
            currentLyrics = NowPlayingLyricsRepository.load(appContext, item)
            if (player.currentMediaItem?.mediaId != mediaId) {
                return
            }
            lyrics = currentLyrics
        }
        if (currentLyrics == null || !currentLyrics.isTimeSynced) {
            dismissNotification()
            return
        }

        val line = currentLyrics.lineAt(player.currentPosition)
        if (line == null) {
            dismissNotification()
            return
        }

        val title = item.notificationTitle()
        val now = SystemClock.elapsedRealtime()
        val changed = line != postedLine || title != postedTitle || !notificationVisible
        if (changed || (player.isPlaying && now - postedAtElapsedMs >= RefreshIntervalMs)) {
            postNotification(line, title, now)
        }
    }

    private fun EmbeddedLyrics.lineAt(positionMs: Long): String? {
        val activeIndex =
            lines.indexOfLast { (it.timestampMs ?: Long.MAX_VALUE) <= positionMs }
        if (activeIndex < 0) return null
        for (index in activeIndex downTo 0) {
            val text = lines[index].text.trim()
            if (text.isNotEmpty()) return text
        }
        return null
    }

    private fun MediaItem.notificationTitle(): String {
        val track = mediaMetadata.title?.toString()?.trim().orEmpty()
        val artist = mediaMetadata.artist?.toString()?.trim().orEmpty()
        return when {
            track.isNotEmpty() && artist.isNotEmpty() -> "$track - $artist"
            track.isNotEmpty() -> track
            artist.isNotEmpty() -> artist
            else -> "音乐"
        }
    }

    private fun postNotification(line: String, title: String, now: Long) {
        val ticker = tickerFlags ?: return
        val notification = NotificationCompat.Builder(appContext, ChannelId)
            .setSmallIcon(R.drawable.ic_status_bar_lyric)
            .setContentTitle(title)
            .setContentText(line)
            .setTicker(line)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent)
            .setStyle(MediaStyleNotificationHelper.MediaStyle(mediaSession))
            .build()
        notification.flags =
            notification.flags or Notification.FLAG_NO_CLEAR or ticker
        val extras = notification.extras ?: Bundle().also { notification.extras = it }
        extras.putInt(TickerIconExtraKey, R.drawable.ic_status_bar_lyric)
        extras.putBoolean(TickerIconSwitchExtraKey, true)
        try {
            notificationManager?.notify(NotificationId, notification)
            notificationVisible = true
            postedLine = line
            postedTitle = title
            postedAtElapsedMs = now
        } catch (error: RuntimeException) {
            Log.w(Tag, "notify failed", error)
        }
    }

    private fun dismissNotification() {
        if (notificationVisible) {
            notificationManager?.cancel(NotificationId)
        }
        notificationVisible = false
        postedLine = null
        postedTitle = null
        postedAtElapsedMs = 0L
    }

    private companion object {
        const val Tag = "FlymeStatusBarLyrics"
        const val ChannelId = "status_bar_lyrics"
        const val ChannelName = "状态栏歌词"
        const val NotificationId = 0x4C595249
        const val NotificationRequestCode = 0x4C59
        const val TickerIconExtraKey = "ticker_icon"
        const val TickerIconSwitchExtraKey = "ticker_icon_switch"
        const val PlayingPollIntervalMs = 250L
        const val PausedPollIntervalMs = 1_000L
        const val RefreshIntervalMs = 20_000L
    }
}
