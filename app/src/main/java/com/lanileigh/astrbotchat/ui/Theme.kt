package com.lanileigh.astrbotchat.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.lanileigh.astrbotchat.R

/**
 * 主题状态：浅色 / 深色 / 跟随系统。
 *
 * 配色用 top-level getter 暴露，Compose 读取时会订阅 mode 状态，
 * 切换主题时全局自动重组，无需改动各页面调用点。
 */
object ThemeState {
    /** light | dark | system */
    var mode by mutableStateOf("light")
        private set

    /** 由根 Composable 根据系统配置写入 */
    var systemDark by mutableStateOf(false)

    val isDark: Boolean
        get() = when (mode) {
            "dark" -> true
            "light" -> false
            else -> systemDark
        }

    fun updateMode(value: String) { mode = value }

    fun loadFrom(saved: String?) {
        if (saved == "light" || saved == "dark" || saved == "system") mode = saved
    }

    fun label(): String = when (mode) {
        "dark" -> "深色"
        "system" -> "跟随系统"
        else -> "浅色"
    }
}

/** 聊天字体缩放：小 / 标准 / 大。 */
object FontState {
    var scale by mutableStateOf(1.0f)
        private set

    fun updateScale(value: Float) { scale = value.coerceIn(0.85f, 1.3f) }

    fun loadFrom(saved: Float?) { if (saved != null && saved > 0f) scale = saved.coerceIn(0.85f, 1.3f) }

    fun label(): String = when {
        scale < 0.95f -> "小"
        scale > 1.08f -> "大"
        else -> "标准"
    }
}

private fun pick(light: Long, dark: Long): Color =
    Color(if (ThemeState.isDark) dark else light)

/**
 * 全局楷体（霞鹜文楷，OFL 开源，已按 GB2312 常用字子集化到 3.3MB）。
 * 所有正文都用它，保证浅/深色主题下字体一致。
 */
val KaiTiFontFamily = FontFamily(Font(R.font.lxgw_wenkai, weight = FontWeight.Normal))

/** 奶油色系（浅）/ 暖暗色系（深）。 */
val CreamBg: Color get() = pick(0xFFF5F0E6, 0xFF1C1A18)
val CreamCard: Color get() = pick(0xFFFFFDF8, 0xFF26231F)
val CreamSoft: Color get() = pick(0xFFF7F2E9, 0xFF221F1B)
val MilkTea: Color get() = pick(0xFFE8DCC8, 0xFF3A342C)
val Caramel: Color get() = pick(0xFFC9A87C, 0xFFD4B48A)
val InkPrimary: Color get() = pick(0xFF3A352E, 0xFFEDE7DC)
val InkSecondary: Color get() = pick(0xFF9A9284, 0xFFA39B8E)
val Danger: Color get() = pick(0xFFB44A4A, 0xFFE07A7A)
val Success: Color get() = pick(0xFF5F8A5F, 0xFF8FBF8F)
