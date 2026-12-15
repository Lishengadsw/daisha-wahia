# 黛莎·瓦希娅 v0.18.18

聊天背景清晰度修复：全部改用原图。

## 修复
- **背景发糊**：之前人格立绘在 Bitmap 上先 centerCrop 放大到屏幕尺寸再裁切，等于多做一次有损重采样；相册背景还叠加了奶油蒙层。现在全部改为**原图完整解码**（inSampleSize=1，不采样、不预缩放、不加蒙层），铺满交给 Compose `Image(ContentScale.Crop)` 用 GPU 完成。
- 立绘（1024x1536 WebP，单张 40-150KB）和相册图都保持原始像素，人物发丝/五官/线条清晰。

## 涉及
- `ui/PersonaBackdrop.kt`：createPersonaBackdrop 简化为原图解码。
- `ui/ChatBackdrop.kt`：createImageChatBackdrop 去掉蒙层和预缩放。

构建产物：`daisha-wahia.apk`（debug 签名，arm64-v8a）。
