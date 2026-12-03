package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** 表情分组：第 0 页 Emoji，第 1 页颜文字。 */
private val EMOJI_GROUPS = listOf(
    "笑脸" to listOf(
        "😀","😃","😄","😁","😆","😅","😂","🤣","😊","😇","🙂","🙃",
        "😉","😌","😍","🥰","😘","😗","😙","😚","😋","😛","😝","😜",
        "🤪","🤨","🧐","🤓","😎","🥳","😏","😒","😞","😔","😟","😕",
        "🙁","😣","😖","😫","😩","🥺","😢","😭","😤","😠","😡","🤬"
    ),
    "手势" to listOf(
        "👍","👎","👌","✌️","🤞","🤟","🤘","🤙","👈","👉","👆","👇",
        "☝️","✋","🤚","🖐️","🖖","👋","🤝","🙏","💪","👏","🙌","👐"
    ),
    "爱心" to listOf(
        "❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕",
        "💞","💓","💗","💖","💘","💝","💟","♥️","💯","💢","💥","✨"
    ),
    "自然" to listOf(
        "🌸","🌺","🌻","🌹","🌷","💐","🍀","🍁","🍂","🌙","☀️","⭐",
        "🌈","☁️","❄️","🔥","💧","🌊","🐱","🐶","🐰","🦊","🐻","🐼"
    ),
)

private val KAOMOJI = listOf(
    "(◕‿◕)", "(¬‿¬)", "(｡◕‿◕｡)", "ヾ(◍°∇°◍)ﾉﾞ", "(つ﹏⊂)", "（｀・ω・´）",
    "(=^･ω･^=)", "(￣ω￣)", "owo", "qwq", "QAQ", "Orz", "╮(╯▽╰)╭", "¯\\_(ツ)_/¯",
    "(ง °ل͜ °)ง", "(っ˘ω˘ς)", "(*/ω＼*)", "ヽ(°∀°)ﾉ", "(๑´ㅂ`๑)", "(◕ᴗ◕✿)",
    "ლ(´ڡ`ლ)", "(๑>ᴗ<๑)", "ฅ(＾・ω・＾)ฅ", "(｀∇´)ψ"
)

/**
 * 表情面板：底部弹出，点表情回调 [onPick] 插入输入框。
 */
@Composable
fun EmojiPanel(
    modifier: Modifier = Modifier,
    onPick: (String) -> Unit,
) {
    val pages = listOf("Emoji", "颜文字")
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

        HorizontalPager(state = pagerState, modifier = Modifier.height(240.dp)) { page ->
            if (page == 0) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    EMOJI_GROUPS.forEach { (group, emojis) ->
                        Text(
                            group,
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                        )
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxWidth().height(56.dp),
                            contentPadding = PaddingValues(2.dp)
                        ) {
                            items(emojis) { emoji ->
                                Box(
                                    Modifier
                                        .padding(2.dp)
                                        .clickable { onPick(emoji) }
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(8.dp)
                ) {
                    val rows = KAOMOJI.chunked(4)
                    items(rows.size) { index ->
                        val row = rows[index]
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            row.forEach { kaomoji ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clickable { onPick(kaomoji) }
                                        .padding(vertical = 8.dp, horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(kaomoji, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
