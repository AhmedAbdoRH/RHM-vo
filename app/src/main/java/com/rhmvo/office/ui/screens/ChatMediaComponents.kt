package com.rhmvo.office.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.rhmvo.office.R
import com.rhmvo.office.ui.theme.MentionAccentOnMyBubble
import com.rhmvo.office.ui.theme.MentionAccentOnMyBubbleDark
import com.rhmvo.office.ui.theme.WhatsAppActionGreen
import com.rhmvo.office.ui.theme.WhatsAppDeliveryTickDark
import com.rhmvo.office.ui.theme.WhatsAppDeliveryTickLight
import com.rhmvo.office.ui.theme.WhatsAppWallpaperDark
import com.rhmvo.office.ui.theme.WhatsAppWallpaperLight
import com.rhmvo.office.ui.theme.WhatsAppWallpaperPatternDark
import com.rhmvo.office.ui.theme.WhatsAppWallpaperPatternLight
import com.rhmvo.office.util.ImageProcessor
import com.rhmvo.office.util.MediaLimits
import com.rhmvo.office.util.VoicePlaybackState
import com.rhmvo.office.util.VoiceWaveformExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.sin

@Composable
internal fun ChatWallpaperBackground(modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val bgColor = if (dark) WhatsAppWallpaperDark else WhatsAppWallpaperLight
    val patternColor = if (dark) {
        WhatsAppWallpaperPatternDark.copy(alpha = 0.72f)
    } else {
        WhatsAppWallpaperPatternLight.copy(alpha = 0.58f)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(bgColor)
    ) {
        val tilePx = 76.dp.toPx()
        val strokeWidth = 1.1.dp.toPx()
        val stroke = Stroke(width = strokeWidth)
        val cols = ceil(size.width / tilePx).toInt() + 1
        val rows = ceil(size.height / tilePx).toInt() + 1

        for (row in 0 until rows) {
            for (col in 0 until cols) {
                val originX = col * tilePx + if (row % 2 == 1) tilePx * 0.5f else 0f
                val originY = row * tilePx

                // Small chat bubble outline
                drawRoundRect(
                    color = patternColor,
                    topLeft = Offset(originX + tilePx * 0.14f, originY + tilePx * 0.16f),
                    size = Size(tilePx * 0.22f, tilePx * 0.15f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = stroke
                )
                // Tiny sparkle / star cross
                val starX = originX + tilePx * 0.68f
                val starY = originY + tilePx * 0.24f
                val starR = tilePx * 0.06f
                drawLine(
                    color = patternColor,
                    start = Offset(starX - starR, starY),
                    end = Offset(starX + starR, starY),
                    strokeWidth = strokeWidth
                )
                drawLine(
                    color = patternColor,
                    start = Offset(starX, starY - starR),
                    end = Offset(starX, starY + starR),
                    strokeWidth = strokeWidth
                )
                // Subtle circle motif
                drawCircle(
                    color = patternColor,
                    radius = tilePx * 0.075f,
                    center = Offset(originX + tilePx * 0.28f, originY + tilePx * 0.66f),
                    style = stroke
                )
                // Small angled phone/envelope stroke
                drawRoundRect(
                    color = patternColor,
                    topLeft = Offset(originX + tilePx * 0.60f, originY + tilePx * 0.58f),
                    size = Size(tilePx * 0.19f, tilePx * 0.13f),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    style = stroke
                )
                // Dot accent
                drawCircle(
                    color = patternColor,
                    radius = 1.4.dp.toPx(),
                    center = Offset(originX + tilePx * 0.46f, originY + tilePx * 0.44f)
                )
            }
        }
    }
}

private sealed interface DecodedImageState {
    data object Loading : DecodedImageState
    data class Ready(
        val model: Any,
        val aspectRatio: Float
    ) : DecodedImageState
    data object Failed : DecodedImageState
}

private fun decodeBoundedBitmap(payload: String, maxEdge: Int): Bitmap? {
    val bytes = ImageProcessor.decodeBase64Bytes(payload) ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
        while (bounds.outWidth / (sample * 2) >= maxEdge || bounds.outHeight / (sample * 2) >= maxEdge) {
            sample *= 2
        }
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) }.getOrNull()
}

@Composable
private fun rememberDecodedImageState(
    payload: String,
    maxEdge: Int = Int.MAX_VALUE
): DecodedImageState {
    val state by produceState<DecodedImageState>(
        initialValue = DecodedImageState.Loading,
        key1 = payload,
        key2 = maxEdge
    ) {
        val trimmed = payload.trim()
        if (ImageProcessor.isHttpUrl(trimmed)) {
            value = DecodedImageState.Ready(model = trimmed, aspectRatio = 4f / 3f)
            return@produceState
        }

        val resolved = withContext(Dispatchers.Default) {
            val bytes = ImageProcessor.decodeBase64Bytes(trimmed)
            if (bytes != null) {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                val ratio = if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                    (boundsOpts.outWidth.toFloat() / boundsOpts.outHeight.toFloat()).coerceIn(0.68f, 1.65f)
                } else {
                    4f / 3f
                }
                val bitmap = decodeBoundedBitmap(trimmed, maxEdge)
                if (bitmap != null) {
                    DecodedImageState.Ready(model = bitmap, aspectRatio = ratio)
                } else {
                    DecodedImageState.Ready(model = java.nio.ByteBuffer.wrap(bytes), aspectRatio = ratio)
                }
            } else {
                val bitmap: Bitmap? = decodeBoundedBitmap(trimmed, maxEdge)
                if (bitmap != null) {
                    val ratio = (bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat())
                        .coerceIn(0.68f, 1.65f)
                    DecodedImageState.Ready(model = bitmap, aspectRatio = ratio)
                } else {
                    DecodedImageState.Failed
                }
            }
        }
        value = resolved
    }
    return state
}

@Composable
internal fun ChatInlineImage(
    messageId: String,
    imagePayload: String?,
    hasImage: Boolean,
    isMine: Boolean,
    formattedTime: String,
    showTimeOverlay: Boolean,
    onImageClick: (String) -> Unit,
    onLoadMedia: (String) -> Unit
) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    val placeholderBg = when {
        isMine && dark -> Color.Black.copy(alpha = 0.22f)
        isMine -> Color.Black.copy(alpha = 0.06f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val placeholderTint = if (isMine && dark) MentionAccentOnMyBubbleDark else WhatsAppActionGreen
    val placeholderTextColor = if (isMine && dark) {
        Color.White.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    if (imagePayload.isNullOrBlank()) {
        if (!hasImage) return
        LaunchedEffect(messageId) {
            onLoadMedia(messageId)
        }
        Surface(
            shape = shape,
            color = placeholderBg,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            modifier = Modifier
                .width(236.dp)
                .aspectRatio(4f / 3f)
                .clip(shape)
                .clickable { onLoadMedia(messageId) }
                .testTag("message_image_placeholder_$messageId")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                        color = placeholderTint
                    )
                    Text(
                        text = stringResource(R.string.chat_image_loading),
                        style = MaterialTheme.typography.labelMedium,
                        color = placeholderTextColor,
                        textAlign = TextAlign.Center
                    )
                }
                if (showTimeOverlay && formattedTime.isNotBlank()) {
                    ImageTimeOverlayPill(
                        formattedTime = formattedTime,
                        isMine = isMine,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    )
                }
            }
        }
        return
    }

    when (val imageState = rememberDecodedImageState(imagePayload, maxEdge = 720)) {
        DecodedImageState.Loading -> {
            Surface(
                shape = shape,
                color = placeholderBg,
                modifier = Modifier
                    .width(236.dp)
                    .aspectRatio(4f / 3f)
                    .clip(shape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                        color = placeholderTint
                    )
                }
            }
        }

        DecodedImageState.Failed -> {
            ImageRetryCard(
                messageId = messageId,
                shape = shape,
                background = placeholderBg,
                tint = placeholderTint,
                isMine = isMine,
                formattedTime = formattedTime,
                showTimeOverlay = showTimeOverlay,
                onRetry = { onLoadMedia(messageId) }
            )
        }

        is DecodedImageState.Ready -> {
            val request = remember(imageState.model) {
                ImageRequest.Builder(context)
                    .data(imageState.model)
                    .crossfade(true)
                    .build()
            }
            var painterState by remember(imageState.model) {
                mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
            }
            Box(
                modifier = Modifier
                    .width(236.dp)
                    .aspectRatio(imageState.aspectRatio)
                    .clip(shape)
                    .background(placeholderBg)
                    .clickable {
                        if (painterState is AsyncImagePainter.State.Error) {
                            onLoadMedia(messageId)
                        } else {
                            onImageClick(imagePayload)
                        }
                    }
                    .testTag("message_image_$messageId")
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = stringResource(R.string.chat_message_image_cd),
                    contentScale = ContentScale.Crop,
                    onState = { painterState = it },
                    modifier = Modifier.fillMaxSize()
                )

                if (painterState is AsyncImagePainter.State.Loading || painterState is AsyncImagePainter.State.Empty) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = placeholderTint
                        )
                    }
                } else if (painterState is AsyncImagePainter.State.Error) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = null,
                            tint = placeholderTint,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.chat_image_load_failed),
                            style = MaterialTheme.typography.labelSmall,
                            color = placeholderTextColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (showTimeOverlay && formattedTime.isNotBlank()) {
                    ImageTimeOverlayPill(
                        formattedTime = formattedTime,
                        isMine = isMine,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImageRetryCard(
    messageId: String,
    shape: RoundedCornerShape,
    background: Color,
    tint: Color,
    isMine: Boolean,
    formattedTime: String,
    showTimeOverlay: Boolean,
    onRetry: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val labelColor = if (isMine && dark) {
        Color.White.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = shape,
        color = background,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(236.dp)
            .aspectRatio(4f / 3f)
            .clip(shape)
            .clickable(onClick = onRetry)
            .testTag("message_image_placeholder_$messageId")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.chat_image_load_failed),
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    textAlign = TextAlign.Center
                )
            }
            if (showTimeOverlay && formattedTime.isNotBlank()) {
                ImageTimeOverlayPill(
                    formattedTime = formattedTime,
                    isMine = isMine,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun ImageTimeOverlayPill(
    formattedTime: String,
    isMine: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Black.copy(alpha = 0.56f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = Color.White
            )
            if (isMine) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = stringResource(R.string.chat_delivered_cd),
                    tint = WhatsAppDeliveryTickDark,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
internal fun FullscreenImageDialog(
    imagePayload: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val imageState = rememberDecodedImageState(imagePayload)
    var scale by remember(imagePayload) { mutableFloatStateOf(1f) }
    var offset by remember(imagePayload) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .safeDrawingPadding()
                .pointerInput(imagePayload) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1.2f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.2f
                            }
                        },
                        onTap = {
                            if (scale <= 1.05f) {
                                onDismiss()
                            }
                        }
                    )
                }
                .pointerInput(imagePayload) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1.02f) {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        } else {
                            Offset.Zero
                        }
                    }
                }
        ) {
            when (imageState) {
                DecodedImageState.Loading -> {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                DecodedImageState.Failed -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.chat_image_load_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is DecodedImageState.Ready -> {
                    val request = remember(imageState.model) {
                        ImageRequest.Builder(context)
                            .data(imageState.model)
                            .crossfade(true)
                            .build()
                    }
                    var fullPainterState by remember(imageState.model) {
                        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = request,
                            contentDescription = stringResource(R.string.chat_image_preview_cd),
                            contentScale = ContentScale.Fit,
                            onState = { fullPainterState = it },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp)
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y
                                )
                        )
                        if (fullPainterState is AsyncImagePainter.State.Loading || fullPainterState is AsyncImagePainter.State.Empty) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else if (fullPainterState is AsyncImagePainter.State.Error) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BrokenImage,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = stringResource(R.string.chat_image_load_failed),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .testTag("fullscreen_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.chat_fullscreen_close_cd),
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
internal fun VoiceMessagePlayerRow(
    messageId: String,
    audioBase64: String,
    durationSec: Int,
    isMine: Boolean,
    textColor: Color,
    playbackState: VoicePlaybackState,
    onToggle: () -> Unit
) {
    val context = LocalContext.current
    var waveformBars by remember(audioBase64) {
        mutableStateOf(VoiceWaveformExtractor.defaultFlatWaveform())
    }
    LaunchedEffect(audioBase64) {
        waveformBars = VoiceWaveformExtractor.extractWaveform(
            context = context,
            audioBase64 = audioBase64,
            barCount = VoiceWaveformExtractor.DEFAULT_BAR_COUNT
        )
    }

    val isActive = playbackState.activeMessageId == messageId
    val isPlaying = isActive && playbackState.isPlaying
    val totalSec = if (isActive && playbackState.durationSec > 0) {
        playbackState.durationSec
    } else {
        durationSec.coerceAtLeast(1)
    }
    val currentSec = if (isActive) playbackState.positionSec.coerceAtMost(totalSec) else 0
    val progress = if (isActive) {
        if (playbackState.durationMs > 0L) {
            (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else if (totalSec > 0) {
            (currentSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
    } else {
        0f
    }

    val pulsePhase = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "voice_wave_pulse")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "voice_wave_phase"
        )
        phase
    } else {
        0f
    }

    val dark = isSystemInDarkTheme()
    val playedBarColor = when {
        isMine && dark -> MentionAccentOnMyBubbleDark
        isMine -> MentionAccentOnMyBubble
        else -> WhatsAppActionGreen
    }
    val unplayedBarColor = textColor.copy(alpha = 0.28f)

    Row(
        modifier = Modifier
            .width(228.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(
            onClick = onToggle,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = WhatsAppActionGreen,
                contentColor = Color.White
            ),
            modifier = Modifier
                .size(44.dp)
                .minimumInteractiveComponentSize()
                .testTag("voice_play_$messageId")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (isPlaying) R.string.chat_voice_pause_cd else R.string.chat_voice_play_cd
                )
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("voice_waveform_$messageId")
            ) {
                val barCount = waveformBars.size.coerceAtLeast(1)
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.56f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
                val sideInset = (slotWidth - barWidth) / 2f
                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                val isRtl = layoutDirection == LayoutDirection.Rtl

                for (i in 0 until barCount) {
                    val baseAmp = waveformBars[i].coerceIn(0.16f, 1f)
                    val animatedAmp = if (isPlaying) {
                        val wave = 0.72f + 0.28f * sin(pulsePhase + i * 0.55f)
                        (baseAmp * wave).coerceIn(0.16f, 1f)
                    } else {
                        baseAmp
                    }
                    val barHeight = (size.height * animatedAmp).coerceAtLeast(4.dp.toPx())
                    val topY = (size.height - barHeight) / 2f
                    val barLeft = if (isRtl) {
                        size.width - (i + 1) * slotWidth + sideInset
                    } else {
                        i * slotWidth + sideInset
                    }
                    val barRatio = (i + 0.5f) / barCount.toFloat()
                    val isPlayed = isActive && barRatio <= progress

                    drawRoundRect(
                        color = if (isPlayed) playedBarColor else unplayedBarColor,
                        topLeft = Offset(barLeft, topY),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.chat_voice_message_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.78f)
                )
                Text(
                    text = if (isActive) {
                        "${MediaLimits.formatDurationSeconds(currentSec)} / ${MediaLimits.formatDurationSeconds(totalSec)}"
                    } else {
                        MediaLimits.formatDurationSeconds(totalSec)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.85f)
                )
            }
        }
    }
}
