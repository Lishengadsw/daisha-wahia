package com.lanileigh.astrbotchat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** 输入框左侧的图片图标，Canvas 画，不引图标库。 */
@Composable
fun PictureIcon(modifier: Modifier = Modifier, tint: Color = Caramel) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.09f

        drawRoundRect(
            topLeft = Offset(w * 0.06f, h * 0.12f),
            size = Size(w * 0.88f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.16f, w * 0.16f),
            color = tint,
            style = Stroke(width = stroke)
        )
        drawCircle(
            center = Offset(w * 0.70f, h * 0.34f),
            radius = w * 0.10f,
            color = tint
        )
        val mountains = Path().apply {
            moveTo(w * 0.12f, h * 0.76f)
            lineTo(w * 0.40f, h * 0.46f)
            lineTo(w * 0.60f, h * 0.66f)
            lineTo(w * 0.78f, h * 0.50f)
            lineTo(w * 0.90f, h * 0.76f)
        }
        drawPath(
            path = mountains,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/** 输入框左侧的表情图标（笑脸），Canvas 画。 */
@Composable
fun SmileIcon(modifier: Modifier = Modifier, tint: Color = Caramel) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val stroke = w * 0.09f
        drawCircle(center = Offset(w / 2f, w / 2f), radius = w * 0.40f, color = tint, style = Stroke(width = stroke))
        drawCircle(center = Offset(w * 0.37f, w * 0.40f), radius = w * 0.05f, color = tint)
        drawCircle(center = Offset(w * 0.63f, w * 0.40f), radius = w * 0.05f, color = tint)
        val smile = Path().apply {
            moveTo(w * 0.32f, w * 0.58f)
            quadraticBezierTo(w * 0.50f, w * 0.78f, w * 0.68f, w * 0.58f)
        }
        drawPath(path = smile, color = tint, style = Stroke(width = stroke, cap = StrokeCap.Round))
    }
}

/** 输入框左侧的「+」号，点击展开二级菜单（QQ/微信式）。 */
@Composable
fun PlusIcon(modifier: Modifier = Modifier, tint: Color = Caramel) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val stroke = w * 0.10f
        val r = w * 0.42f
        drawCircle(center = Offset(w / 2f, w / 2f), radius = r, color = tint, style = Stroke(width = stroke))
        drawLine(
            color = tint, strokeWidth = stroke, cap = StrokeCap.Round,
            start = Offset(w * 0.32f, w / 2f), end = Offset(w * 0.68f, w / 2f)
        )
        drawLine(
            color = tint, strokeWidth = stroke, cap = StrokeCap.Round,
            start = Offset(w / 2f, w * 0.32f), end = Offset(w / 2f, w * 0.68f)
        )
    }
}
