package com.lanileigh.astrbotchat.ui

import androidx.compose.runtime.mutableStateListOf

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * 按 QQ/微信习惯分 8 组（对齐 docs/matrix/08 §10.2）。
 * 用纵向滚动网格，所有表情完整可见，不再横向裁切。
 */
private val EMOJI_GROUPS = listOf(
    "常用" to listOf(
        "😀","😂","🥰","😍","😭","😎","🤔","😅","🙂","😉","😊","😘",
        "👍","👏","🙏","💪","❤️","✨","🔥","🎉","🌸","🐱","🍀","☀️"
    ),
    "表情" to listOf(
        "😀","😃","😄","😁","😆","😅","😂","🤣","😊","😇","🙂","🙃",
        "😉","😌","😍","🥰","😘","😗","😙","😚","😋","😛","😝","😜",
        "🤪","🤨","🧐","🤓","😎","🥳","😏","😒","😞","😔","😟","😕",
        "🙁","😣","😖","😫","😩","🥺","😢","😭","😤","😠","😡","🤬",
        "😱","😨","😰","😥","😓","🤗","🤩","🤭","🥴","😵","🤯","🥶"
    ),
    "手势" to listOf(
        "👍","👎","👌","✌️","🤞","🤟","🤘","🤙","👈","👉","👆","👇",
        "☝️","✋","🤚","🖐️","🖖","👋","🤝","🙏","💪","👏","🙌","👐"
    ),
    "爱心" to listOf(
        "❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕",
        "💞","💓","💗","💖","💘","💝","💟","♥️","💯","💢","💥","✨"
    ),
    "动物" to listOf(
        "🐱","🐶","🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸",
        "🐵","🐔","🐧","🦄","🐝","🦋","🐢","🐬","🐳","🦈","🐙","🦀"
    ),
    "食物" to listOf(
        "🍎","🍊","🍋","🍉","🍇","🍓","🍑","🥝","🍅","🥑","🌽","🥕",
        "🍞","🧀","🍔","🍟","🍕","🌮","🍣","🍜","🍲","🍰","🎂","🍦",
        "☕","🍵","🧋","🍺","🍻","🥂"
    ),
    "天气" to listOf(
        "☀️","🌤️","⛅","🌥️","☁️","🌧️","⛈️","🌩️","❄️","🌨️","🌈","🌦️",
        "🌙","🌛","🌜","⭐","🌟","✨","⚡","🔥","💧","🌊","🌪️","🌫️"
    ),
    "符号" to listOf(
        "❤️","✳️","✴️","❇️","💠","🔱","⚜️","♻️","✅","❌","❗","❓",
        "💤","💫","💥","💯","🔔","🎵","🎶","🏳️","🏁","🚩","🎯","🔒"
    ),
)

private val KAOMOJI_GROUPS = listOf(
    "开心" to listOf("(๑•̀ㅂ•́)و✧", "(*^▽^*)", "(≧▽≦)", "ヽ(✿ﾟ▽ﾟ)ノ", "(◕‿◕)", "(*'s excited* )"),
    "难过" to listOf("(｡•́︿•̀｡)", "(╥﹏╥)", "(´;ω;`)", "(っ˘̩╭╮˘̩)っ", "(つ﹏⊂)", "QAQ"),
    "生气" to listOf("(╬▔皿▔)╯", "(＃`Д´)", "ヽ(｀⌒´メ)ノ", "(ง °ل͜ °)ง", "😠", "qwq"),
    "害羞" to listOf("(*/ω＼*)", "(⁄ ⁄•⁄ω⁄•⁄ ⁄)", "(๑////๑)", "(◕ᴗ◕✿)", "(๑>ᴗ<๑)", "ฅ(＾・ω・＾)ฅ"),
    "无语" to listOf("(・_・;)", "(ーー;)", "(￣▽￣)*", "(-_-;)", "¯\\_(ツ)_/¯", "Orz"),
    "可爱" to listOf("(=^･ω･^=)", "(￣ω￣)", "owo", "qwq", "ლ(´ڡ`ლ)", "(っ˘ω˘ς)"),
)

/** 表情面板：底部弹出，点表情回调 [onPick] 插入输入框。 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun EmojiPanel(
    modifier: Modifier = Modifier,
    recent: List<String> = emptyList(),
    custom: List<java.io.File> = emptyList(),
    onPick: (String) -> Unit,
    onAddCustom: () -> Unit = {},
    onSendCustom: (java.io.File) -> Unit = {},
    onDeleteCustom: (java.io.File) -> Unit = {},
) {
    val pages = listOf("Emoji", "颜文字", "收藏", "自定义")
    var previewEmoji by remember { mutableStateOf<String?>(null) }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Column(modifier.fillMaxWidth().background(CreamCard)) {
        TabRow(
            selectedTabIndex = pagerState.currentPage,
            containerColor = CreamCard,
            contentColor = InkPrimary
        ) {
            pages.forEachIndexed { index, label ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(label, fontWeight = FontWeight.Medium) }
                )
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.height(260.dp)) { page ->
            if (page == 0) {
                // 每个分组一个可纵向滚动的网格，8 列完整铺开，不再横向裁切
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                ) {
                    EMOJI_GROUPS.forEach { (group, emojis) ->
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(8) }) {
                            Text(
                                group,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 2.dp)
                            )
                        }
                        items(emojis.size) { i ->
                            EmojiCell(emojis[i], onPick, onPreview = { previewEmoji = it })
                        }
                    }
                }
            } else if (page == 2) {
                // 收藏：最近使用过的 emoji / 颜文字
                if (recent.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        Text("用过的表情会出现在这里", color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(6.dp)
                    ) {
                        items(recent.size) { i -> EmojiCell(recent[i], onPick) }
                    }
                }
            } else if (page == 3) {
                // 自定义表情：图片存本地，点发送给回调，长按删除
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item {
                        Box(
                            Modifier.height(72.dp).fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MilkTea)
                                .clickable { onAddCustom() },
                            contentAlignment = Alignment.Center
                        ) { Text("＋ 添加", color = InkPrimary, style = MaterialTheme.typography.labelSmall) }
                    }
                    items(custom.size) { i ->
                        val file = custom[i]
                        var confirmDelete by remember(file.absolutePath) { mutableStateOf(false) }
                        Box(Modifier.height(72.dp)) {
                            // 自定义表情格子高 72dp，按 2 倍解码足够清晰。
                            // 放 IO 后台解码（旧实现在 remember 里主线程同步解码，滚动会卡）
                            val bmpState = androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                                initialValue = null, file.absolutePath, file.lastModified()
                            ) {
                                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    ImageDecode.fromFile(file.absolutePath, 160)
                                }
                            }
                            val bmp = bmpState.value
                            if (bmp != null) {
                                Image(
                                    bmp, contentDescription = null,
                                    Modifier.fillMaxWidth().height(72.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .combinedClickable(
                                            onClick = { onSendCustom(file) },
                                            onLongClick = { confirmDelete = true }
                                        ),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            if (confirmDelete) {
                                AlertDialog(
                                    onDismissRequest = { confirmDelete = false },
                                    title = { Text("删除表情") },
                                    text = { Text("从自定义表情中移除这张图片？") },
                                    confirmButton = {
                                        TextButton(onClick = { confirmDelete = false; onDeleteCustom(file) }) {
                                            Text("删除", color = Danger)
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { confirmDelete = false }) { Text("取消") }
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    KAOMOJI_GROUPS.forEach { (group, items) ->
                        item {
                            Text(
                                group,
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                                modifier = Modifier.padding(start = 6.dp, top = 6.dp)
                            )
                        }
                        items(items.chunked(2).size) { idx ->
                            val row = items.chunked(2)[idx]
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { k ->
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onPick(k) }
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(k, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                    }
                                }
                                if (row.size == 1) Spacer1(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        previewEmoji?.let { big ->
            Box(
                Modifier.fillMaxWidth().height(260.dp)
                    .clickable { previewEmoji = null },
                contentAlignment = Alignment.Center
            ) {
                Text(big, style = MaterialTheme.typography.displayMedium)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun EmojiCell(
    emoji: String,
    onPick: (String) -> Unit,
    onPreview: (String) -> Unit = {},
) {
    Box(
        Modifier
            .height(44.dp)
            .combinedClickable(onClick = { onPick(emoji) }, onLongClick = { onPreview(emoji) }),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun Spacer1(modifier: Modifier) {
    Box(modifier)
}
