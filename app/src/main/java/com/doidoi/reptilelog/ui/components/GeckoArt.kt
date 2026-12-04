package com.doidoi.reptilelog.ui.components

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.doidoi.reptilelog.R
import com.doidoi.reptilelog.ui.theme.Palette
import java.io.File

/** doidoi's full-body mascot (from the owner's own artwork). */
@Composable
fun GeckoArt(modifier: Modifier = Modifier) {
    Image(painterResource(R.drawable.gecko_mascot), contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
}

/** Decode with inSampleSize so a huge (or hostile, e.g. from an imported backup) image can't exhaust memory. */
fun decodeSampled(file: File, maxSide: Int): android.graphics.Bitmap? {
    if (!file.isFile) return null
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.path, bounds)
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    if (longest <= 0) return null
    var sample = 1
    while (longest / sample > maxSide * 2) sample *= 2
    return android.graphics.BitmapFactory.decodeFile(file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample })
}

/** The pet's own photo, or doidoi's face when no photo has been chosen. */
@Composable
fun PetAvatar(photoPath: String?, size: Dp, modifier: Modifier = Modifier, bg: Color = Palette.HeroTint) {
    val stamp = photoPath?.let { File(it).lastModified() } ?: 0L
    val bitmap = remember(photoPath, stamp) {
        photoPath?.let { p -> runCatching { decodeSampled(File(p), 1024)?.asImageBitmap() }.getOrNull() }
    }
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        if (bitmap != null) Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
        else Image(painterResource(R.drawable.gecko_head), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size))
    }
}
