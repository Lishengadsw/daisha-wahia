package com.lanileigh.astrbotchat.settings

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * 自定义表情：图片存 filesDir/emoji，文件名即可作为标识，不依赖数据库。
 * 发送时按图片消息处理（自定义表情本质是图片）。
 */
class EmojiStore(context: Context) {
    private val dir = File(context.filesDir, "emoji").apply { if (!exists()) mkdirs() }

    fun list(): List<File> =
        dir.listFiles { f -> f.isFile && f.extension.lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    /** 把用户选中的图片复制进表情目录，返回新文件。 */
    fun add(context: Context, uri: Uri): File? {
        return runCatching {
            val name = "emoji_${System.currentTimeMillis()}.${extOf(context, uri)}"
            val target = File(dir, name)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target
        }.getOrNull()
    }

    fun delete(file: File): Boolean = runCatching { file.delete() }.getOrDefault(false)

    private fun extOf(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        return when {
            mime.contains("png") -> "png"
            mime.contains("gif") -> "gif"
            mime.contains("webp") -> "webp"
            else -> "jpg"
        }
    }
}
