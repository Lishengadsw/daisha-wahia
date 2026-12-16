package com.lanileigh.astrbotchat.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 头像选择：内置头像（原画质）、相册自定义图片、默认首字头像三选一。
 * 人格素材不在这里选——那些图留给 Bot 部署使用；内置头像见 [USER_AVATAR_PRESETS]。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvatarPickerSheet(
    title: String,
    current: String?,
    onDismiss: () -> Unit,
    onApplied: (String) -> Unit,
    onCleared: () -> Unit,
) {
    val context = LocalContext.current
    // 当前已设的内置头像也要带进来高亮，否则每次打开菜单都看不出选的是哪张。
    var selected by remember { mutableStateOf(current) }

    val imagePicker = rememberLauncherForActivityResult(PickImagesContract()) { uris: List<Uri> ->
        val uri = uris.firstOrNull()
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)
            Text(
                "选一张内置头像，或从相册选自己的图片；默认是首字圆形头像。",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                USER_AVATAR_PRESETS.forEach { preset ->
                    val descriptor = "preset:${preset.key}"
                    val chosen = selected == descriptor
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .then(if (chosen) Modifier.border(2.dp, Caramel, CircleShape) else Modifier)
                                .clickable { selected = descriptor },
                            contentAlignment = Alignment.Center
                        ) {
                            AvatarImage(
                                name = preset.label,
                                descriptor = descriptor,
                                size = 64.dp,
                            )
                        }
                        Text(
                            preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (chosen) Caramel else InkSecondary,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    imagePicker.launch(
                        false
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (selected?.startsWith("uri:") == true) "已选图片 · 点此更换" else "从相册选择图片")
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        selected?.let {
                            onApplied(it)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !selected.isNullOrBlank()
                ) { Text("确定") }
                OutlinedButton(
                    onClick = {
                        onCleared()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("恢复默认") }
            }

            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("取消", color = InkSecondary)
            }
            Spacer(Modifier.size(12.dp))
        }
    }
}
