# 黛莎·瓦希娅 v0.18.3

修图片选择器在华为/荣耀设备上打开文件管理器的问题。

## 问题
点「+ → 图片」后打开的是系统**文件管理器**（DocumentsUI），而不是相册；
相册里明明有图也选不到，体验完全不可用。

## 根因
`PickImagesContract` 之前用 `ACTION_GET_CONTENT` 找图库，但实测华为图库
（`com.huawei.photos`）**只注册了 `ACTION_PICK`**，不响应 `GET_CONTENT`：

```
GET_CONTENT image/*  ->  com.android.documentsui, com.huawei.filemanager   （都是文件管理器）
PICK image/*         ->  com.huawei.photos/.gallery.app.materialselect.ThirdSelectSlotAlbumActivity
```

所以找不到图库 → 回退 GET_CONTENT → 进文件管理器。

## 修复
优先用 `ACTION_PICK`（所有 Android 版本、各家 ROM 的图库都响应），配上
`EXTRA_ALLOW_MULTIPLE` 保持多选；枚举不到图库时才回退 `GET_CONTENT`。

## 实测（华为 TEL-AN10 / 荣耀 HRY-AL00a，均 Android 10）
- 点「图片」直接进**华为图库**，多选计数正常（0/50）
- 选图返回后有缩略图 + 删除按钮
- 发送后对方收到，图片清晰

## 本次完整功能测试的其他结论
- 文本双向收发、已读状态：通过
- 撤回 / 撤回并重写：通过（含二次确认）
- 图片双向：通过
- 群聊渲染（发送者名字、头像、自己的右对齐）：通过
- 设置页 / 深色主题 / 楷体：通过
- **未修的问题**（见交付说明）：未读角标不显示、群邀请无法接受、历史消息已读状态不更新

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
