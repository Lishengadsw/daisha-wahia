package com.lanileigh.astrbotchat.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** 头像选择：10 个人格预设 + 相册图片；可恢复默认。 */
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
            Text(title, style = MaterialTheme.typography.titleMedium, color = InkPrimary, fontWeight = FontWeight.Bold)

            AVATAR_PRESETS.chunked(5).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { preset ->
                        val descriptor = "preset:${preset.key}"
                        val isSelected = selected == descriptor
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable { selected = descriptor },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Image(
                                painter = painterResource(preset.resId),
                                contentDescription = preset.label,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, Caramel, CircleShape)
                                        else Modifier
                                    ),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) InkPrimary else InkSecondary
                            )
                        }
                    }
                    if (row.size < 5) repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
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
                Text(if (selected?.startsWith("uri:") == true) "已选自定义图片 · 点此更换" else "从相册选择图片")
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (selected != null) {
                            onApplied(selected!!)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = selected != null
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
