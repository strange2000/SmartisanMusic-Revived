package com.smartisan.music.ui.online

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteasePlaylist
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.ui.components.SmartisanDeleteConfirmation
import com.smartisan.music.ui.components.SmartisanMenuTitleBar
import com.smartisan.music.ui.components.SmartisanModal
import com.smartisan.music.ui.library.LibraryDivider
import com.smartisan.music.ui.library.LibrarySummaryRow
import com.smartisan.music.ui.playlist.PlaylistNameDialogOverlay
import com.smartisan.music.ui.playlist.PlaylistNameDialogRequest
import kotlinx.coroutines.launch

internal fun showOnlineToast(context: Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/** 底栏操作表：复用仓库的底栏标题条 + 60dp 列表行（listview_selector）。 */
@Composable
internal fun NeteaseSongActionSheet(
    song: NeteaseSong,
    liked: Boolean,
    removablePlaylistId: Long? = null,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onOpenComments: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pickerVisible by remember { mutableStateOf(false) }

    SmartisanModal(onDismiss = onDismiss, modifier = Modifier.fillMaxWidth(), bottom = true) {
        SmartisanMenuTitleBar(song.name, onDismiss)
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .background(colorResource(R.color.surface_card))
        ) {
            val meta =
                song.artistText + if (song.albumName.isNotBlank()) " · " + song.albumName else ""
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OnlineTextInset, vertical = 10.dp)
            ) {
                OnlineText(
                    text = meta,
                    size = 12,
                    color = colorResource(R.color.text_tertiary),
                )
            }
            LibraryDivider()
            SheetAction(if (liked) "取消喜欢" else "喜欢这首歌") {
                if (busy) return@SheetAction
                busy = true
                scope.launch {
                    NeteaseRepository
                        .setSongLiked(song.id, !liked)
                        .onSuccess { onToast(if (liked) "已取消喜欢" else "已加入我喜欢的音乐") }
                        .onFailure { onToast(it.message ?: "操作失败") }
                    busy = false
                    onDismiss()
                }
            }
            SheetAction("加入歌单") { pickerVisible = true }
            if (onOpenComments != null) {
                SheetAction("查看评论") {
                    onDismiss()
                    onOpenComments()
                }
            }
            if (removablePlaylistId != null && removablePlaylistId > 0L) {
                SheetAction("从本歌单移除") {
                    if (busy) return@SheetAction
                    busy = true
                    scope.launch {
                        NeteaseRepository
                            .updatePlaylistTracks(removablePlaylistId, listOf(song.id), add = false)
                            .onSuccess { onToast("已从歌单移除") }
                            .onFailure { onToast(it.message ?: "移除失败") }
                        busy = false
                        onDismiss()
                    }
                }
            }
        }
    }
    if (pickerVisible) {
        NeteasePlaylistPickerDialog(
            songIds = listOf(song.id),
            onDismiss = {
                pickerVisible = false
                onDismiss()
            },
            onToast = onToast,
        )
    }
}

@Composable
private fun SheetAction(label: String, onClick: () -> Unit) {
    LibrarySummaryRow(title = label, subtitle = "", onClick = onClick)
    LibraryDivider()
}

/** 选择目标歌单（只列当前登录用户自己的歌单），列表行复用在线列表行样式。 */
@Composable
internal fun NeteasePlaylistPickerDialog(
    songIds: List<Long>,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    var playlists by remember { mutableStateOf<List<NeteasePlaylist>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        NeteaseRepository.userPlaylists()
            .onSuccess { playlists = it }
            .onFailure { error = it.message ?: "歌单加载失败" }
    }

    if (creating) {
        NeteaseCreatePlaylistDialog(
            onDismiss = {
                creating = false
                onDismiss()
            },
            onCreated = { name ->
                creating = false
                playlists = null
                scope.launch {
                    NeteaseRepository
                        .createPlaylist(name)
                        .onSuccess { onToast("已新建歌单：" + name) }
                        .onFailure { onToast(it.message ?: "新建歌单失败") }
                    NeteaseRepository.userPlaylists().onSuccess { playlists = it }
                }
            },
        )
        return
    }

    SmartisanModal(onDismiss = onDismiss, modifier = Modifier.fillMaxWidth(), bottom = true) {
        SmartisanMenuTitleBar("选择歌单", onDismiss)
        when {
            error != null -> OnlineStatusMessage(text = error!!)
            playlists == null -> OnlineStatusMessage(text = "正在加载歌单…")
            else -> {
                val list = playlists!!
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .background(colorResource(R.color.surface_card))
                ) {
                    item(key = "create") {
                        OnlineCellRow(
                            coverUrl = null,
                            title = "新建歌单…",
                            subtitle = null,
                            onClick = { creating = true },
                        )
                    }
                    if (list.isEmpty()) {
                        item(key = "empty") { OnlineStatusMessage(text = "还没有歌单") }
                    } else {
                        items(list, key = { it.id }) { playlist ->
                            OnlineCellRow(
                                coverUrl = playlist.coverUrl,
                                title = playlist.name,
                                subtitle = playlist.trackCount.toString() + " 首",
                                onClick = {
                                    scope.launch {
                                        NeteaseRepository
                                            .updatePlaylistTracks(
                                                playlist.id,
                                                songIds,
                                                add = true,
                                            )
                                            .onSuccess { onToast("已加入「" + playlist.name + "」") }
                                            .onFailure { onToast(it.message ?: "加入歌单失败") }
                                    }
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun NeteaseDeletePlaylistDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SmartisanDeleteConfirmation(
        title = "删除歌单「" + playlistName + "」？",
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

/** 新建 / 重命名歌单：直接复用仓库标准改名对话框，样式与本地歌单完全一致。 */
@Composable
internal fun NeteaseCreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
) {
    PlaylistNameDialogOverlay(
        request = PlaylistNameDialogRequest.Create(initialName = ""),
        onDismiss = onDismiss,
        onConfirm = { _, name -> onCreated(name.trim()) },
    )
}

@Composable
internal fun NeteaseRenamePlaylistDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    PlaylistNameDialogOverlay(
        request =
            PlaylistNameDialogRequest.Rename(
                playlistId = "online",
                initialName = initialName,
            ),
        onDismiss = onDismiss,
        onConfirm = { _, name -> onConfirm(name.trim()) },
    )
}
