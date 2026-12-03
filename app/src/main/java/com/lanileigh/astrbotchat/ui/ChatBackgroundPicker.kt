package com.lanileigh.astrbotchat.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lanileigh.astrbotchat.settings.ChatBackgroundStore

/** 聊天背景选择：内置风格 + 相册图片；可只改当前会话，也可全局应用。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatBackgroundPickerSheet(
    roomId: String,
    current: String,
    onDismiss: () -> Unit,
    onApplied: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { ChatBackgroundStore(context) }
    var selected by remember { mutableStateOf(current) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        selected = "uri:$uri"
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("聊天背景", style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
            Text(
                "气泡会按位置采样背景，换背景后立即生效",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            CHAT_BACKGROUND_PRESETS.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { preset ->
                        val descriptor = "preset:${preset.key}"
                        val isSelected = selected == descriptor
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { selected = descriptor },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(62.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(android.graphics.Color.parseColor(preset.base)),
                                                Color(android.graphics.Color.parseColor(preset.blobs.first()))
                                            )
                                        )
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, Caramel, RoundedCornerShape(14.dp))
                                        else Modifier
                                    )
                            )
                            Text(
                                preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) InkPrimary else InkSecondary
                            )
                        }
                    }
                    if (row.size < 3) repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            OutlinedButton(
                onClick = {
                    imagePicker.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (selected.startsWith("uri:")) "已选自定义图片 · 点此更换" else "从相册选择图片")
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        store.setRoom(roomId, selected)
                        onApplied(selected)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("仅本会话") }
                Button(
                    onClick = {
                        store.setGlobal(selected)
                        store.clearRoom(roomId)
                        onApplied(selected)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("应用到全部") }
            }

            TextButton(
                onClick = {
                    store.setGlobal(ChatBackgroundStore.DEFAULT)
                    store.clearRoom(roomId)
                    onApplied(ChatBackgroundStore.DEFAULT)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("恢复默认背景", color = InkSecondary) }

            Spacer(Modifier.size(12.dp))
        }
    }
}
