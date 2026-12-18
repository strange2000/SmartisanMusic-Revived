package com.smartisan.music.ui.online

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartisan.music.R
import com.smartisan.music.data.online.NeteaseComment
import com.smartisan.music.data.online.NeteaseRepository
import com.smartisan.music.ui.components.collectSmartisanPressedAsState
import com.smartisan.music.ui.components.rememberSmartisanDrawablePainter
import com.smartisan.music.ui.components.smartisanClick
import com.smartisan.music.ui.components.smartisanPainterBackground
import com.smartisan.music.ui.components.smartisanStateColor
import com.smartisan.music.ui.components.smartisanTextSize
import com.smartisan.music.ui.library.libraryTexture
import kotlinx.coroutines.launch

/** 歌曲评论页：热门评论 + 最新评论，可点赞、分页加载与发布新评论。 */
@Composable
internal fun OnlineCommentsPage(
    songId: Long,
    songTitle: String,
    artistText: String,
    coverUrl: String? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hot by remember(songId) { mutableStateOf<List<NeteaseComment>>(emptyList()) }
    var comments by remember(songId) { mutableStateOf<List<NeteaseComment>>(emptyList()) }
    var total by remember(songId) { mutableStateOf(0) }
    var hasMore by remember(songId) { mutableStateOf(false) }
    var loading by remember(songId) { mutableStateOf(true) }
    var loadingMore by remember(songId) { mutableStateOf(false) }
    var error by remember(songId) { mutableStateOf<String?>(null) }
    var reloadKey by remember(songId) { mutableStateOf(0) }
    var draft by remember(songId) { mutableStateOf("") }
    var sending by remember(songId) { mutableStateOf(false) }

    LaunchedEffect(songId, reloadKey) {
        loading = true
        error = null
        NeteaseRepository
            .comments(songId, 0, 20)
            .onSuccess {
                hot = it.hot
                comments = it.comments
                total = it.total
                hasMore = it.hasMore
            }
            .onFailure { error = it.message ?: "评论加载失败" }
        loading = false
    }

    fun loadMore() {
        if (loadingMore || !hasMore) return
        loadingMore = true
        scope.launch {
            NeteaseRepository
                .comments(songId, comments.size, 20)
                .onSuccess { page ->
                    comments = comments + page.comments
                    total = if (page.total > 0) page.total else total
                    hasMore = page.hasMore
                }
                .onFailure { showOnlineToast(context, it.message ?: "加载更多评论失败") }
            loadingMore = false
        }
    }

    fun toggleLike(comment: NeteaseComment) {
        val target = !comment.liked
        scope.launch {
            NeteaseRepository
                .likeComment(songId, comment.id, target)
                .onSuccess {
                    val transform: (NeteaseComment) -> NeteaseComment = { item ->
                        if (item.id != comment.id) {
                            item
                        } else {
                            item.copy(
                                liked = target,
                                likedCount =
                                    (item.likedCount + if (target) 1 else -1).coerceAtLeast(0),
                            )
                        }
                    }
                    hot = hot.map(transform)
                    comments = comments.map(transform)
                }
                .onFailure { showOnlineToast(context, it.message ?: "点赞失败") }
        }
    }

    fun send() {
        val content = draft.trim()
        if (content.isEmpty() || sending) return
        sending = true
        scope.launch {
            NeteaseRepository
                .postComment(songId, content)
                .onSuccess {
                    draft = ""
                    showOnlineToast(context, "评论已发布")
                    reloadKey += 1
                }
                .onFailure { showOnlineToast(context, it.message ?: "评论发送失败") }
            sending = false
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "song") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .libraryTexture(R.drawable.ablum_crosstexture_bg)
                        .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!coverUrl.isNullOrBlank()) {
                        Box(
                            Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(OnlineCoverCorner))
                        ) {
                            NeteaseCover(url = coverUrl, modifier = Modifier.fillMaxSize())
                            Image(
                                rememberSmartisanDrawablePainter(R.drawable.mask_albumcover),
                                null,
                                Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        OnlineText(
                            text = songTitle,
                            size = 17,
                            weight = FontWeight.Medium,
                            maxLines = 2,
                        )
                        if (artistText.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            OnlineText(
                                text = artistText,
                                size = 13,
                                color = colorResource(R.color.list_text_color_small),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        OnlineText(
                            text = if (total > 0) "评论（" + total + "）" else "评论",
                            size = 12,
                            color = colorResource(R.color.text_tertiary),
                        )
                    }
                }
            }
            when {
                loading && hot.isEmpty() && comments.isEmpty() ->
                    item(key = "loading") { OnlineStatusMessage(text = "正在加载评论…") }
                error != null ->
                    item(key = "error") {
                        OnlineStatusMessage(
                            text = error!!,
                            actionLabel = "重试",
                            onAction = { reloadKey += 1 },
                        )
                    }
                hot.isEmpty() && comments.isEmpty() ->
                    item(key = "empty") { OnlineStatusMessage(text = "还没有评论，快来抢沙发") }
                else -> {
                    if (hot.isNotEmpty()) {
                        item(key = "hot-title") { OnlineSectionTitle("热门评论") }
                        items(hot) { comment ->
                            CommentRow(comment = comment, onLike = { toggleLike(comment) })
                        }
                    }
                    if (comments.isNotEmpty()) {
                        item(key = "new-title") {
                            OnlineSectionTitle(if (hot.isNotEmpty()) "最新评论" else "全部评论")
                        }
                        items(comments) { comment ->
                            CommentRow(comment = comment, onLike = { toggleLike(comment) })
                        }
                    }
                    if (hasMore) {
                        item(key = "more") {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = smartisanClick { loadMore() },
                                    )
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OnlineText(
                                    text = if (loadingMore) "正在加载…" else "加载更多评论",
                                    size = 13,
                                    color = colorResource(R.color.panel_action_text),
                                )
                            }
                            OnlineDivider()
                        }
                    } else if (comments.isNotEmpty()) {
                        item(key = "end") {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OnlineText(
                                    text = "没有更多评论了",
                                    size = 12,
                                    color = colorResource(R.color.text_disabled_gray),
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
        OnlineDivider()
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(colorResource(R.color.surface_card))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .smartisanPainterBackground(
                        rememberSmartisanDrawablePainter(R.drawable.edit_text_bg)
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)) {
                    if (draft.isEmpty()) {
                        OnlineText(
                            text = "写评论…",
                            size = 14,
                            color = colorResource(R.color.text_placeholder),
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it.take(140) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle =
                            TextStyle(
                                color = colorResource(R.color.editor_text_color),
                                fontSize = 15.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = true),
                            ),
                        cursorBrush = SolidColor(colorResource(R.color.editor_text_color)),
                    )
                }
                if (draft.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = smartisanClick { draft = "" },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            rememberSmartisanDrawablePainter(R.drawable.quick_icon_delete),
                            contentDescription = "清空",
                            modifier = Modifier.size(22.dp),
                            contentScale = ContentScale.Inside,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            CommentSendButton(enabled = draft.isNotBlank() && !sending) { send() }
        }
    }
}

/** 发送按钮：原版小号红胶囊（与「播放列表 / 随机播放」同一套底图与文字色）。 */
@Composable
private fun CommentSendButton(enabled: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectSmartisanPressedAsState()
    Box(
        Modifier
            .height(30.dp)
            .smartisanPainterBackground(
                rememberSmartisanDrawablePainter(
                    R.drawable.btn_red_bg_selector,
                    enabled = enabled,
                    pressed = pressed,
                )
            )
            .clickable(
                interaction,
                null,
                enabled = enabled,
                role = Role.Button,
                onClick = smartisanClick(onClick),
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        OnlineText(
            text = "发送",
            modifier = Modifier.padding(bottom = .67.dp),
            color =
                smartisanStateColor(
                    R.color.red_btn_text_color_selector,
                    enabled = enabled,
                    pressed = pressed,
                ),
            size = 13,
            weight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CommentRow(comment: NeteaseComment, onLike: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = OnlineTextInset, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            NeteaseCover(
                url = comment.avatarUrl,
                modifier = Modifier.size(34.dp),
                cornerRadius = 17.dp,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                OnlineText(
                    text = comment.nickname.ifBlank { "网易云用户" },
                    size = 13,
                    color = colorResource(R.color.panel_action_text),
                )
                if (!comment.repliedNickname.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    OnlineText(
                        text =
                            "回复 " + comment.repliedNickname + "：" + comment.repliedContent.orEmpty(),
                        size = 12,
                        color = colorResource(R.color.text_tertiary),
                        maxLines = 2,
                    )
                }
                Spacer(Modifier.height(5.dp))
                OnlineText(text = comment.content, size = 15, maxLines = 60)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OnlineText(
                        text = formatCommentTime(comment.time),
                        size = 11,
                        color = colorResource(R.color.text_tertiary),
                        modifier = Modifier.weight(1f),
                    )
                    Row(
                        modifier =
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = smartisanClick(onLike),
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val likeColor =
                            if (comment.liked) colorResource(R.color.playing_red)
                            else colorResource(R.color.panel_action_text)
                        OnlineText(
                            text = if (comment.liked) "已赞" else "赞",
                            size = 12,
                            color = likeColor,
                        )
                        if (comment.likedCount > 0) {
                            Spacer(Modifier.width(3.dp))
                            OnlineText(
                                text = comment.likedCount.toString(),
                                size = 12,
                                color = likeColor,
                            )
                        }
                    }
                }
            }
        }
    }
    OnlineDivider()
}

private fun formatCommentTime(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = now - timeMs
    if (diff < 0L) return ""
    val minute = 60_000L
    val hour = 60 * minute
    val day = 24 * hour
    if (diff < minute) return "刚刚"
    if (diff < hour) return (diff / minute).toString() + "分钟前"
    if (diff < day) return (diff / hour).toString() + "小时前"
    val then = java.util.Calendar.getInstance().apply { timeInMillis = timeMs }
    val current = java.util.Calendar.getInstance()
    val sameYear = then.get(java.util.Calendar.YEAR) == current.get(java.util.Calendar.YEAR)
    val format = java.text.SimpleDateFormat(if (sameYear) "M月d日" else "yyyy年M月d日", java.util.Locale.CHINA)
    return format.format(java.util.Date(timeMs))
}
