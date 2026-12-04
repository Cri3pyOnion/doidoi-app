package com.doidoi.reptilelog.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import com.doidoi.reptilelog.ui.theme.Palette
import java.io.File

/** Original, simple leopard-gecko head drawn with shapes (no third-party art). */
@Composable
fun GeckoArt(modifier: Modifier = Modifier) {
    Canvas(modifier) { drawGecko() }
}

private fun DrawScope.drawGecko() {
    val w = size.width
    val h = size.height
    // body + head
    drawOval(Palette.Gecko, topLeft = Offset(w * 0.18f, h * 0.45f), size = Size(w * 0.64f, h * 0.45f))
    drawOval(Palette.Gecko, topLeft = Offset(w * 0.12f, h * 0.12f), size = Size(w * 0.76f, h * 0.52f))
    // belly / mouth area
    drawOval(Color(0xFFFFE6B8), topLeft = Offset(w * 0.25f, h * 0.40f), size = Size(w * 0.50f, h * 0.18f))
    // spots
    val spots = listOf(0.30f to 0.22f, 0.62f to 0.20f, 0.47f to 0.15f, 0.25f to 0.62f, 0.70f to 0.60f, 0.50f to 0.72f, 0.38f to 0.80f, 0.62f to 0.80f)
    spots.forEach { (x, y) -> drawCircle(Palette.GeckoSpot, radius = w * 0.03f, center = Offset(w * x, h * y)) }
    // eyes
    listOf(0.30f, 0.70f).forEach { x ->
        drawCircle(Color(0xFF3A2A1E), radius = w * 0.085f, center = Offset(w * x, h * 0.32f))
        drawCircle(Color.White, radius = w * 0.025f, center = Offset(w * x + w * 0.03f, h * 0.29f))
    }
    // smile
    drawArc(Palette.GeckoSpot, startAngle = 20f, sweepAngle = 140f, useCenter = false,
        topLeft = Offset(w * 0.38f, h * 0.36f), size = Size(w * 0.24f, h * 0.10f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.015f))
}

@Composable
fun PetAvatar(photoPath: String?, size: Dp, modifier: Modifier = Modifier, bg: Color = Palette.HeroTint) {
    val stamp = photoPath?.let { File(it).lastModified() } ?: 0L
    val bitmap = remember(photoPath, stamp) {
        photoPath?.let { p -> runCatching { android.graphics.BitmapFactory.decodeFile(File(p).path)?.asImageBitmap() }.getOrNull() }
    }
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        else GeckoArt(Modifier.size(size * 0.8f))
    }
}
