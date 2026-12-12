package dev.oscarowkr.needit

import android.util.Size
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// springy: overshoots a touch, then settles
private fun <T> bouncy(stiffness: Float = 340f) = spring<T>(dampingRatio = 0.62f, stiffness = stiffness)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PromptSheet(
    shot: Shot?,
    token: Int,
    doubleCheck: Boolean,
    onDelete: () -> Unit,
    onKeep: () -> Unit,
    onClosed: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(1.25f) } // 0 = shown, 1+ = off the bottom
    val scrim = remember { Animatable(0f) }
    var sheetH by remember { mutableFloatStateOf(0f) }
    var step by remember(token) { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(token) {
        closing = false
        launch { scrim.animateTo(1f, tween(220)) }
        if (offset.value > 0.5f) {
            offset.animateTo(0f, bouncy())
        } else { // new screenshot while open: little hop
            offset.animateTo(-0.06f, bouncy(1400f))
            offset.animateTo(0f, bouncy())
        }
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            launch { scrim.animateTo(0f, tween(340)) }
            offset.animateTo(-0.05f, bouncy(1500f)) // pops up a hair…
            offset.animateTo(1.25f, spring(dampingRatio = 0.7f, stiffness = 420f)) // …then springs away
            onClosed()
        }
    }

    var thumb by remember(shot) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shot) {
        thumb = shot?.let { s ->
            withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.loadThumbnail(s.uri, Size(900, 900), null).asImageBitmap() }.getOrNull()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // scrim: tap outside = skip
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrim.value }
                .background(Color.Black.copy(alpha = 0.5f))
                .pointerInput(Unit) { detectTapGestures { close() } },
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(12.dp)
                .onSizeChanged { sheetH = it.height.toFloat() }
                .graphicsLayer {
                    translationY = offset.value * (if (sheetH > 0f) sheetH + 120f else 4000f)
                }
                .pointerInput(Unit) { detectTapGestures { } },
            shape = RoundedCornerShape(44.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 12.dp,
        ) {
            Column(
                Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    val t = thumb
                    when {
                        t != null -> Image(t, "screenshot", Modifier.fillMaxSize().padding(10.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Fit)
                        shot == null -> Text("📸", style = MaterialTheme.typography.displayLarge)
                        else -> LoadingIndicator(Modifier.size(64.dp))
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = bouncy())) togetherWith fadeOut() },
                    label = "step",
                ) { s ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (s == 0) "do u actually need this?" else "fr? u sure?",
                            style = MaterialTheme.typography.headlineMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            when {
                                shot == null -> "(preview — nothing gets deleted)"
                                s == 0 -> "be honest. ur camera roll is begging 😭"
                                else -> "no cap, last chance to yeet it"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (!closing) {
                                onDelete()
                                close()
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(64.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) { Text(if (step == 0) "yeet it 🗑️" else "ok delete", style = MaterialTheme.typography.titleMedium) }

                    FilledTonalButton(
                        onClick = {
                            if (closing) return@FilledTonalButton
                            if (doubleCheck && step == 0) step = 1
                            else {
                                onKeep()
                                close()
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f).height(64.dp),
                    ) { Text(if (step == 0) "keep" else "yes keep", style = MaterialTheme.typography.titleMedium) }
                }

                Text(
                    "tap outside to skip",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
