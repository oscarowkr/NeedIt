package com.owkr.needit

import android.util.Size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

// Springy: overshoots slightly, then settles
private fun <T> bouncy(stiffness: Float = 340f) = spring<T>(dampingRatio = 0.6f, stiffness = stiffness)

private enum class Exit { Down, Left, Right }

private const val AUTO_HIDE_MS = 10_000

/**
 * Compact floating card. Tap Delete / Keep, or swipe: left = delete, right = keep, down = later.
 * Hides itself after 10 seconds (counts as "later") unless you're touching it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PromptCard(
    shot: Shot?,
    token: Int,
    doubleCheck: Boolean,
    trash: Boolean,
    autoHide: Boolean,
    onDelete: () -> Unit,
    onKeep: () -> Unit,
    onClosed: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val enter = remember { Animatable(1.4f) } // 0 = shown, 1+ = below the screen
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    val timer = remember { Animatable(1f) }
    var cardW by remember { mutableFloatStateOf(0f) }
    var cardH by remember { mutableFloatStateOf(0f) }
    var step by remember(token) { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }

    LaunchedEffect(token) {
        closing = false
        timer.snapTo(1f)
        launch { dragX.animateTo(0f, bouncy()) }
        launch { dragY.animateTo(0f, bouncy()) }
        if (enter.value > 0.5f) {
            enter.animateTo(0f, bouncy())
        } else { // A newer screenshot arrived while open: little hop
            enter.animateTo(-0.08f, bouncy(1400f))
            enter.animateTo(0f, bouncy())
        }
    }

    fun close(exit: Exit) {
        if (closing) return
        closing = true
        scope.launch {
            val far = (if (cardW > 0f) cardW else 1500f) * 1.3f
            when (exit) {
                Exit.Down -> {
                    enter.animateTo(-0.06f, bouncy(1500f)) // pops up a hair…
                    enter.animateTo(1.4f, spring(dampingRatio = 0.7f, stiffness = 420f)) // …then springs away
                }
                Exit.Left -> dragX.animateTo(-far, spring(dampingRatio = 0.75f, stiffness = 380f))
                Exit.Right -> dragX.animateTo(far, spring(dampingRatio = 0.75f, stiffness = 380f))
            }
            onClosed()
        }
    }

    fun delete() {
        if (closing) return
        onDelete()
        close(Exit.Left)
    }

    fun keep() {
        if (closing) return
        if (doubleCheck && step == 0) {
            step = 1
            scope.launch {
                timer.snapTo(1f)
                dragX.animateTo(0f, bouncy())
            }
        } else {
            onKeep()
            close(Exit.Right)
        }
    }

    // Auto-hide countdown, paused while touching
    LaunchedEffect(token, touching, step) {
        if (!autoHide || touching) return@LaunchedEffect
        timer.animateTo(0f, tween((timer.value * AUTO_HIDE_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
        close(Exit.Down)
    }

    var thumb by remember(shot) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shot) {
        thumb = shot?.let { s ->
            withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.loadThumbnail(s.uri, Size(600, 600), null).asImageBitmap() }.getOrNull()
            }
        }
    }

    val threshold = if (cardW > 0f) cardW * 0.28f else 200f
    val frac = (dragX.value / threshold).coerceIn(-1f, 1f)
    val cs = MaterialTheme.colorScheme
    val container = when {
        frac < 0f -> lerp(cs.surfaceContainerHigh, cs.errorContainer, -frac)
        else -> lerp(cs.surfaceContainerHigh, cs.primaryContainer, frac)
    }

    // Window is only as big as this Box; anything outside it stays fully usable.
    Box(
        Modifier
            .widthIn(max = 600.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(PaddingValues(start = 12.dp, end = 12.dp, top = 28.dp, bottom = 12.dp)),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged {
                    cardW = it.width.toFloat()
                    cardH = it.height.toFloat()
                }
                .graphicsLayer {
                    translationX = dragX.value
                    translationY = enter.value * (if (cardH > 0f) cardH + 160f else 2000f) + dragY.value
                    rotationZ = frac * 4f
                    alpha = (1f - (abs(dragX.value) - threshold).coerceAtLeast(0f) / (threshold * 2.5f)).coerceIn(0f, 1f)
                }
                .pointerInput(token) {
                    detectDragGestures(
                        onDragStart = { touching = true },
                        onDragCancel = {
                            touching = false
                            scope.launch { dragX.animateTo(0f, bouncy()) }
                            scope.launch { dragY.animateTo(0f, bouncy()) }
                        },
                        onDragEnd = {
                            touching = false
                            when {
                                dragX.value < -threshold -> delete()
                                dragX.value > threshold -> keep()
                                dragY.value > cardH * 0.35f -> close(Exit.Down)
                                else -> {
                                    scope.launch { dragX.animateTo(0f, bouncy()) }
                                    scope.launch { dragY.animateTo(0f, bouncy()) }
                                }
                            }
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            scope.launch {
                                dragX.snapTo(dragX.value + amount.x)
                                dragY.snapTo((dragY.value + amount.y * 0.8f).coerceAtLeast(0f))
                            }
                        },
                    )
                },
            shape = RoundedCornerShape(32.dp),
            color = container,
            shadowElevation = 10.dp,
        ) {
            Column {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Thumbnail keeps the screenshot's own shape (portrait or landscape)
                    val t = thumb
                    val ratio = if (t != null) (t.width.toFloat() / t.height).coerceIn(0.42f, 2.1f) else 0.5f
                    Box(
                        Modifier
                            .height(112.dp)
                            .aspectRatio(ratio)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cs.surfaceContainerHighest),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            t != null -> Image(t, "Screenshot", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            shot == null -> Icon(AppIcons.Photo, null, Modifier.size(28.dp), tint = cs.primary)
                            else -> LoadingIndicator(Modifier.size(40.dp))
                        }
                    }
                    Spacer(Modifier.width(14.dp))

                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(cs.tertiary))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when {
                                    shot == null -> "Preview"
                                    shot.size > 0 -> "Screenshot · ${formatBytes(shot.size)}"
                                    else -> "Screenshot"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { close(Exit.Down) }, modifier = Modifier.size(32.dp)) {
                                Icon(AppIcons.Close, "Decide later", Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                            }
                        }

                        val title = when {
                            frac <= -1f -> if (trash) "Let go to bin it" else "Let go to delete"
                            frac >= 1f -> "Let go to keep"
                            step == 1 -> "Are you sure?"
                            else -> "Keep it?"
                        }
                        AnimatedContent(
                            targetState = title,
                            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = bouncy())) togetherWith fadeOut() },
                            label = "title",
                        ) { txt ->
                            Text(
                                txt,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium,
                                color = cs.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(10.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = ::delete,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).height(48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                            ) { ButtonLabel(AppIcons.Delete, if (trash) "Bin it" else "Delete") }
                            Button(
                                onClick = ::keep,
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier.weight(1f).height(48.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) { ButtonLabel(AppIcons.Check, if (step == 0) "Keep" else "Yes") }
                        }
                    }
                }

                if (autoHide) {
                    LinearWavyProgressIndicator(
                        progress = { timer.value },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ButtonLabel(icon: ImageVector, text: String) {
    Icon(icon, null, Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
}

fun formatBytes(b: Long): String = when {
    b >= 1_000_000_000 -> String.format(java.util.Locale.UK, "%.1f GB", b / 1e9)
    b >= 1_000_000 -> String.format(java.util.Locale.UK, "%.1f MB", b / 1e6)
    b >= 1_000 -> "${b / 1000} KB"
    else -> "0 MB"
}
