package com.smartisan.music.ui.online

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteasePlaylist
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.data.online.NeteaseSong
import com.smartisan.music.ui.components.SmartisanModal
import com.smartisan.music.ui.components.smartisanClick
import kotlinx.coroutines.launch

internal fun showOnlineToast(context: android.content.Context, message: String) {
    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

/** 底栏操作表：用于歌曲行右侧「···」。 */
@Composable
internal fun NeteaseSongActionSheet(
    song: NeteaseSong,
    liked: Boolean,
    removablePlaylistId: Long? = null,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pickerVisible by remember { mutableStateOf(false) }
    SmartisanModal(onDismiss = onDismiss, bottom = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(colorResource(R.color.surface_card))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OnlinePagePadding, vertical = 12.dp)
            ) {
                OnlineText(text = song.name, size = 15, weight = FontWeight.Medium)
            }
            OnlineDivider()
            SheetAction(if (liked) "取消喜欢" else "喜欢这首歌") {
                if (busy) return@SheetAction
                busy = true
                scope.launch {
                    NeteaseRepository.setSongLiked(song.id, !liked)
                        .onSuccess { onToast(if (liked) "已取消喜欢" else "已加入我喜欢的音乐") }
                        .onFailure { onToast(it.message ?: "操作失败") }
                    busy = false
                    onDismiss()
                }
            }
            SheetAction("加入歌单") { pickerVisible = true }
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
            SheetAction("取消") { onDismiss() }
            Spacer(Modifier.height(8.dp))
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
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = smartisanClick(onClick),
            )
            .padding(horizontal = OnlinePagePadding, vertical = 14.dp)
    ) {
        OnlineText(text = label, size = 15)
    }
    OnlineDivider()
}

/** 选择目标歌单（只列当前登录用户自己的歌单）。 */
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

    androidx.compose.runtime.LaunchedEffect(Unit) {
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

    SmartisanModal(onDismiss = onDismiss, bottom = true) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(colorResource(R.color.surface_card))
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = OnlinePagePadding, vertical = 12.dp)
            ) {
                OnlineText(text = "选择歌单", size = 15, weight = FontWeight.Medium)
            }
            OnlineDivider()
            SheetAction("新建歌单…") { creating = true }
            when {
                error != null -> OnlineStatusMessage(text = error!!)
                playlists == null -> OnlineStatusMessage(text = "正在加载歌单…")
                playlists!!.isEmpty() -> OnlineStatusMessage(text = "还没有歌单")
                else ->
                    LazyColumn(Modifier.heightIn(max = 400.dp)) {
                        items(playlists!!, key = { it.id }) { playlist ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick =
                                            smartisanClick {
                                                scope.launch {
                                                    NeteaseRepository
                                                        .updatePlaylistTracks(
                                                            playlist.id,
                                                            songIds,
                                                            add = true,
                                                        )
                                                        .onSuccess { onToast("已加入「" + playlist.name + "」") }
                                                        .onFailure { onToast(it.message ?: "加入歌单失败") }
                                                    onDismiss()
                                                }
                                            },
                                    )
                                    .padding(horizontal = OnlinePagePadding, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                NeteaseCover(
                                    url = playlist.coverUrl,
                                    modifier = Modifier.size(40.dp),
                                    cornerRadius = 4.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    OnlineText(text = playlist.name, size = 14)
                                    OnlineText(
                                        text = playlist.trackCount.toString() + " 首",
                                        size = 11,
                                        color = colorResource(R.color.text_tertiary),
                                    )
                                }
                            }
                        }
                    }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun NeteaseDeletePlaylistDialog(
    playlistName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    SmartisanModal(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colorResource(R.color.surface_card))
                .padding(18.dp)
        ) {
            OnlineText(text = "删除歌单", size = 16, weight = FontWeight.Medium)
            Spacer(Modifier.height(12.dp))
            OnlineText(
                text = "确定删除「" + playlistName + "」吗？此操作不可撤销。",
                size = 14,
                color = colorResource(R.color.text_tertiary),
                maxLines = 3,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick(onDismiss),
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OnlineText(text = "取消", size = 14, color = colorResource(R.color.text_tertiary))
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colorResource(R.color.highlight_red))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick(onConfirm),
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OnlineText(text = "删除", size = 14, color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}

@Composable
internal fun NeteaseCreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    SmartisanModal(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colorResource(R.color.surface_card))
                .padding(18.dp)
        ) {
            OnlineText(text = "新建歌单", size = 16, weight = FontWeight.Medium)
            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorResource(R.color.surface_raised))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (name.isEmpty()) {
                    OnlineText(text = "歌单名称", size = 14, color = colorResource(R.color.text_placeholder))
                }
                BasicTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    textStyle =
                        TextStyle(
                            color = colorResource(R.color.text_primary),
                            fontSize = 14.sp,
                        ),
                    cursorBrush = SolidColor(colorResource(R.color.highlight_red)),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick(onDismiss),
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OnlineText(text = "取消", size = 14, color = colorResource(R.color.text_tertiary))
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colorResource(R.color.highlight_red))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = smartisanClick { if (name.isNotBlank()) onCreated(name.trim()) },
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OnlineText(text = "创建", size = 14, color = androidx.compose.ui.graphics.Color.White)
                }
            }
        }
    }
}
