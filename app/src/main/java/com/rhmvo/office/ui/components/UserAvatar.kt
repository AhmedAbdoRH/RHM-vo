package com.rhmvo.office.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.util.ImageProcessor
import kotlin.math.roundToInt

@Composable
fun UserAvatar(
    displayName: String,
    photoBase64: String?,
    badgeColor: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    username: String? = null,
    previewBitmap: Bitmap? = null,
    contentDescription: String? = null
) {
    val resolvedBitmap = previewBitmap ?: remember(photoBase64) {
        photoBase64?.takeIf { it.isNotBlank() }?.let { ImageProcessor.decodeBase64Bitmap(it) }
    }

    val resolvedUsername = remember(username, badgeColor, displayName) {
        username?.takeIf { PixelArtAvatars.hasAvatar(it) }
            ?: OfficeDirectory.members.firstOrNull { member ->
                member.badgeColor == badgeColor ||
                    member.defaultDisplayName.equals(displayName.trim(), ignoreCase = true) ||
                    member.presetDisplayName?.equals(displayName.trim(), ignoreCase = true) == true
            }?.username
    }

    val pixelArtBitmap = remember(resolvedUsername, resolvedBitmap) {
        if (resolvedBitmap == null && resolvedUsername != null) {
            PixelArtAvatars.getImageBitmap(resolvedUsername)
        } else {
            null
        }
    }

    val initial = remember(displayName) {
        displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "؟"
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(badgeColor)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            resolvedBitmap != null -> {
                Image(
                    bitmap = resolvedBitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            pixelArtBitmap != null -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawImage(
                        image = pixelArtBitmap,
                        dstSize = IntSize(
                            width = this.size.width.roundToInt().coerceAtLeast(1),
                            height = this.size.height.roundToInt().coerceAtLeast(1)
                        ),
                        filterQuality = FilterQuality.None
                    )
                }
            }

            else -> {
                Text(
                    text = initial,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.42f).sp,
                    lineHeight = (size.value * 0.46f).sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun EmployeePersonaAvatar(
    shirtColor: Color,
    hairIndex: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val shirtArgb = remember(shirtColor) {
        android.graphics.Color.argb(
            (shirtColor.alpha * 255f).roundToInt().coerceIn(0, 255),
            (shirtColor.red * 255f).roundToInt().coerceIn(0, 255),
            (shirtColor.green * 255f).roundToInt().coerceIn(0, 255),
            (shirtColor.blue * 255f).roundToInt().coerceIn(0, 255)
        )
    }
    val employeeBitmap = remember(shirtArgb, hairIndex) {
        PixelArtAvatars.getEmployeeImageBitmap(
            shirtColorArgb = shirtArgb,
            hairIndex = hairIndex
        )
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(shirtColor.copy(alpha = 0.2f))
            .border(
                width = 1.2.dp,
                color = shirtColor.copy(alpha = 0.7f),
                shape = CircleShape
            )
            .then(
                if (contentDescription != null) {
                    Modifier.semantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(
                image = employeeBitmap,
                dstSize = IntSize(
                    width = this.size.width.roundToInt().coerceAtLeast(1),
                    height = this.size.height.roundToInt().coerceAtLeast(1)
                ),
                filterQuality = FilterQuality.None
            )
        }
    }
}
