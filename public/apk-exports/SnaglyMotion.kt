package com.example.fastdownloader

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// FIX: Unified app-wide motion tokens (200-280ms, ease-out on open, ease-in on close, zero bounce) that respect Android's "Remove animations" accessibility setting
// DO NOT CHANGE: Keep all transforms GPU-only via graphicsLayer and never recreate WebView during transitions
object SnaglyMotion {
    const val OPEN_MS = 250
    const val CLOSE_MS = 210
    const val PANEL_OPEN_MS = 260
    const val PANEL_CLOSE_MS = 220
    const val MENU_OPEN_MS = 220
    const val MENU_CLOSE_MS = 190
    const val DIALOG_OPEN_MS = 230
    const val DIALOG_CLOSE_MS = 190
    const val FAST_MS = 200

    // Crisp Material decelerate (ease-out) for opening and accelerate (ease-in) for closing — zero spring bounce
    val EASE_OUT = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)
    val EASE_IN = CubicBezierEasing(0.4f, 0.0f, 1.0f, 1.0f)

    fun areAnimationsEnabled(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        }.getOrDefault(true)
    }

    fun <T> openTween(enabled: Boolean, durationMs: Int = OPEN_MS): FiniteAnimationSpec<T> {
        return if (enabled) tween(durationMillis = durationMs, easing = EASE_OUT) else snap()
    }

    fun <T> closeTween(enabled: Boolean, durationMs: Int = CLOSE_MS): FiniteAnimationSpec<T> {
        return if (enabled) tween(durationMillis = durationMs, easing = EASE_IN) else snap()
    }

    fun openIntOffsetTween(enabled: Boolean, durationMs: Int = PANEL_OPEN_MS): FiniteAnimationSpec<IntOffset> {
        return if (enabled) tween(durationMillis = durationMs, easing = EASE_OUT) else snap()
    }

    fun closeIntOffsetTween(enabled: Boolean, durationMs: Int = PANEL_CLOSE_MS): FiniteAnimationSpec<IntOffset> {
        return if (enabled) tween(durationMillis = durationMs, easing = EASE_IN) else snap()
    }
}

// FIX: Live observer for Android's "Remove animations" system setting (ANIMATOR_DURATION_SCALE == 0)
@Composable
fun rememberSnaglyAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember(context) { mutableStateOf(SnaglyMotion.areAnimationsEnabled(context)) }

    DisposableEffect(context, lifecycleOwner) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = SnaglyMotion.areAnimationsEnabled(context)
            }
        }
        runCatching { resolver.registerContentObserver(uri, false, observer) }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                enabled = SnaglyMotion.areAnimationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }
    return enabled
}

// FIX: Prevent rapid double taps from opening the same screen, sheet, or dialog twice
@Stable
class SnaglyTapGuard(private val cooldownMs: Long = 320L) {
    private var lastTriggerMs by mutableLongStateOf(0L)

    fun run(action: () -> Unit) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs >= cooldownMs) {
            lastTriggerMs = now
            action()
        }
    }
}

@Composable
fun rememberSnaglyTapGuard(cooldownMs: Long = 320L): SnaglyTapGuard {
    return remember(cooldownMs) { SnaglyTapGuard(cooldownMs) }
}

// FIX: Compute normalized root TransformOrigin for the Settings grow-from-tapped-button animation
fun Modifier.captureNormalizedAnchor(
    onAnchorChanged: (TransformOrigin) -> Unit
): Modifier = composed {
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val rootW = with(density) { config.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)
    val rootH = with(density) { config.screenHeightDp.dp.toPx() }.coerceAtLeast(1f)
    val latestCallback by rememberUpdatedState(onAnchorChanged)
    this.onGloballyPositioned { coords ->
        val pos = coords.positionInRoot()
        val cx = pos.x + coords.size.width * 0.5f
        val cy = pos.y + coords.size.height * 0.5f
        val px = (cx / rootW).coerceIn(0.05f, 0.95f)
        val py = (cy / rootH).coerceIn(0.05f, 0.95f)
        latestCallback(TransformOrigin(px, py))
    }
}

// FIX: GPU-only button press scale feedback (0.96x on press, zero bounce, respects Remove animations)
fun Modifier.snaglyPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier = composed {
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (!animEnabled) snap()
        else if (pressed) tween(110, easing = SnaglyMotion.EASE_OUT)
        else tween(180, easing = SnaglyMotion.EASE_OUT),
        label = "snagly_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

// FIX: Clickable modifier with built-in press feedback and optional double-tap guard
fun Modifier.snaglyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    guardDoubleTap: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val tapGuard = rememberSnaglyTapGuard()
    this
        .snaglyPressScale(interactionSource = interactionSource, pressedScale = pressedScale)
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = androidx.compose.foundation.LocalIndication.current
        ) {
            if (guardDoubleTap) tapGuard.run(onClick) else onClick()
        }
}

// FIX: Smooth toggle feedback wrapper for Material 3 Switch (zero bounce, respects Remove animations)
@Composable
fun SnaglySwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors()
) {
    val interactionSource = remember { MutableInteractionSource() }
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = if (animEnabled) tween(140, easing = SnaglyMotion.EASE_OUT) else snap(),
        label = "snagly_switch_scale"
    )
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource
    )
}

// FIX: Settings screen overlay that grows smoothly from the tapped button anchor (small to full) and shrinks right back into it on Back, Close, or swipe-down — without reloading WebView
@Composable
fun SnaglyAnchorGrowOverlay(
    visible: Boolean,
    anchorOrigin: TransformOrigin,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val scope = rememberCoroutineScope()
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 120.dp.toPx() }

    LaunchedEffect(visible) {
        if (!visible) dragOffsetY = 0f
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Dimmed backdrop fades in/out in sync
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.PANEL_OPEN_MS)),
            exit = fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.PANEL_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.16f,
                transformOrigin = anchorOrigin,
                animationSpec = SnaglyMotion.openTween(animEnabled, SnaglyMotion.PANEL_OPEN_MS)
            ) + fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = scaleOut(
                targetScale = 0.16f,
                transformOrigin = anchorOrigin,
                animationSpec = SnaglyMotion.closeTween(animEnabled, SnaglyMotion.PANEL_CLOSE_MS)
            ) + fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.MENU_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val frac = (dragOffsetY / (dismissThresholdPx * 2.5f)).coerceIn(0f, 0.25f)
                        translationY = dragOffsetY * 0.45f
                        scaleX = 1f - frac
                        scaleY = 1f - frac
                        transformOrigin = anchorOrigin
                    }
                    .pointerInput(visible) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY > dismissThresholdPx) {
                                    dragOffsetY = 0f
                                    onDismiss()
                                } else {
                                    scope.launch { dragOffsetY = 0f }
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                // Only trigger pull-to-shrink when pulling down gently from the top header area
                                val next = dragOffsetY + dragAmount
                                if (next >= 0f && (dragOffsetY > 0f || dragAmount > 6f)) {
                                    dragOffsetY = next.coerceAtMost(dismissThresholdPx * 2f)
                                }
                            }
                        )
                    }
            ) {
                content()
            }
        }
    }
}

// FIX: Side / full-screen panel overlay (Downloads, Tab Switcher, Bookmarks, History) with dimmed backdrop, 260ms ease-out open, 220ms ease-in close, Back reverse animation, and left-edge swipe-right to close
@Composable
fun SnaglyAnimatedSidePanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    enableEdgeSwipeToClose: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val density = LocalDensity.current
    val edgeWidthPx = with(density) { 36.dp.toPx() }
    val dismissThresholdPx = with(density) { 105.dp.toPx() }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var trackingEdgeDrag by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!visible) {
            dragOffsetX = 0f
            trackingEdgeDrag = false
        }
    }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.PANEL_OPEN_MS)),
            exit = fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.PANEL_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInHorizontally(
                initialOffsetX = { (it * 0.28f).toInt() },
                animationSpec = SnaglyMotion.openIntOffsetTween(animEnabled, SnaglyMotion.PANEL_OPEN_MS)
            ) + fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = slideOutHorizontally(
                targetOffsetX = { (it * 0.28f).toInt() },
                animationSpec = SnaglyMotion.closeIntOffsetTween(animEnabled, SnaglyMotion.PANEL_CLOSE_MS)
            ) + fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.MENU_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = dragOffsetX
                    }
                    .then(
                        if (enableEdgeSwipeToClose) {
                            Modifier.pointerInput(visible) {
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset: Offset ->
                                        trackingEdgeDrag = startOffset.x <= edgeWidthPx
                                    },
                                    onDragEnd = {
                                        if (trackingEdgeDrag && dragOffsetX >= dismissThresholdPx) {
                                            dragOffsetX = 0f
                                            trackingEdgeDrag = false
                                            onDismiss()
                                        } else {
                                            dragOffsetX = 0f
                                            trackingEdgeDrag = false
                                        }
                                    },
                                    onDragCancel = {
                                        dragOffsetX = 0f
                                        trackingEdgeDrag = false
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        if (trackingEdgeDrag) {
                                            dragOffsetX = (dragOffsetX + dragAmount).coerceAtLeast(0f)
                                        }
                                    }
                                )
                            }
                        } else Modifier
                    )
            ) {
                content()
            }
        }
    }
}

// FIX: Top-anchored dropdown menu that slides smoothly down from the top with a dimmed background and reverses smoothly on Back/dismiss
@Composable
fun SnaglyAnimatedTopMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopEnd,
    content: @Composable ColumnScope.() -> Unit
) {
    val animEnabled = rememberSnaglyAnimationsEnabled()

    if (expanded) {
        BackHandler(onBack = onDismiss)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.MENU_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = slideInVertically(
                initialOffsetY = { -it / 3 },
                animationSpec = SnaglyMotion.openIntOffsetTween(animEnabled, SnaglyMotion.MENU_OPEN_MS)
            ) + fadeIn(SnaglyMotion.openTween(animEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = slideOutVertically(
                targetOffsetY = { -it / 3 },
                animationSpec = SnaglyMotion.closeIntOffsetTween(animEnabled, SnaglyMotion.MENU_CLOSE_MS)
            ) + fadeOut(SnaglyMotion.closeTween(animEnabled, SnaglyMotion.MENU_CLOSE_MS)),
            modifier = Modifier
                .align(alignment)
                .statusBarsPadding()
                .padding(top = 50.dp, end = 10.dp, start = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                modifier = Modifier.widthIn(min = 216.dp, max = 276.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    content = content
                )
            }
        }
    }
}

// FIX: Reusable animated modal Dialog container that plays ease-out scale+fade on open and full ease-in reverse animation on Back or scrim tap before unmounting
@Composable
fun SnaglyAnimatedDialog(
    onDismissRequest: () -> Unit,
    usePlatformDefaultWidth: Boolean = true,
    fullScreen: Boolean = false,
    content: @Composable (dismissWithAnimation: () -> Unit) -> Unit
) {
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val scope = rememberCoroutineScope()
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        shown = true
    }

    val triggerDismiss: () -> Unit = {
        if (!closing) {
            closing = true
            shown = false
            if (!animEnabled) {
                onDismissRequest()
            } else {
                scope.launch {
                    delay(SnaglyMotion.DIALOG_CLOSE_MS.toLong())
                    onDismissRequest()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = if (fullScreen) false else usePlatformDefaultWidth,
            decorFitsSystemWindows = !fullScreen
        )
    ) {
        val progress = remember { Animatable(if (animEnabled) 0f else 1f) }
        LaunchedEffect(shown, animEnabled) {
            if (!animEnabled) {
                progress.snapTo(if (shown) 1f else 0f)
            } else if (shown) {
                progress.animateTo(1f, tween(SnaglyMotion.DIALOG_OPEN_MS, easing = SnaglyMotion.EASE_OUT))
            } else {
                progress.animateTo(0f, tween(SnaglyMotion.DIALOG_CLOSE_MS, easing = SnaglyMotion.EASE_IN))
            }
        }

        val p = progress.value
        val scaleVal = if (fullScreen) (0.96f + 0.04f * p) else (0.92f + 0.08f * p)
        Box(
            modifier = Modifier
                .then(if (fullScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .graphicsLayer {
                    alpha = p
                    scaleX = scaleVal
                    scaleY = scaleVal
                },
            contentAlignment = Alignment.Center
        ) {
            content(triggerDismiss)
        }
    }
}

// FIX: Reusable animated bottom sheet hosted in a Dialog window with smooth 250ms ease-out slide-up, 210ms ease-in reverse slide-down on Back/scrim/swipe-down, and dimmed backdrop
@Composable
fun SnaglyAnimatedBottomSheetDialog(
    onDismissRequest: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.(dismissWithAnimation: () -> Unit) -> Unit
) {
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    var shown by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var dragY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        shown = true
    }

    val triggerDismiss: () -> Unit = {
        if (!closing) {
            closing = true
            shown = false
            if (!animEnabled) {
                onDismissRequest()
            } else {
                scope.launch {
                    delay(SnaglyMotion.CLOSE_MS.toLong())
                    onDismissRequest()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = triggerDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val progress = remember { Animatable(if (animEnabled) 0f else 1f) }
        LaunchedEffect(shown, animEnabled) {
            if (!animEnabled) {
                progress.snapTo(if (shown) 1f else 0f)
            } else if (shown) {
                progress.animateTo(1f, tween(SnaglyMotion.OPEN_MS, easing = SnaglyMotion.EASE_OUT))
            } else {
                progress.animateTo(0f, tween(SnaglyMotion.CLOSE_MS, easing = SnaglyMotion.EASE_IN))
            }
        }

        val p = progress.value
        val maxSlidePx = with(density) { 360.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.44f * p))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = triggerDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = containerColor,
                tonalElevation = 4.dp,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = (1f - p) * maxSlidePx + dragY
                        alpha = (0.35f + 0.65f * p).coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragY > dismissThresholdPx) {
                                    triggerDismiss()
                                } else {
                                    dragY = 0f
                                }
                            },
                            onDragCancel = { dragY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragY = (dragY + dragAmount).coerceAtLeast(0f)
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    if (showDragHandle) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                            )
                        }
                    }
                    content(triggerDismiss)
                }
            }
        }
    }
}

// FIX: Drop-in animated replacement for Material 3 AlertDialog — preserves exact layout, colors, and actions while animating open (230ms ease-out) and reverse close (190ms ease-in) on Back or outside tap
@Composable
fun SnaglyAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.material3.AlertDialogDefaults.shape,
    containerColor: Color = androidx.compose.material3.AlertDialogDefaults.containerColor,
    iconContentColor: Color = androidx.compose.material3.AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = androidx.compose.material3.AlertDialogDefaults.titleContentColor,
    textContentColor: Color = androidx.compose.material3.AlertDialogDefaults.textContentColor
) {
    SnaglyAnimatedDialog(onDismissRequest = onDismissRequest) { _ ->
        Surface(
            modifier = modifier.widthIn(min = 280.dp, max = 560.dp),
            shape = shape,
            color = containerColor,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                if (icon != null) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides iconContentColor
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 16.dp)
                                .align(Alignment.CenterHorizontally)
                        ) {
                            icon()
                        }
                    }
                }
                if (title != null) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides titleContentColor
                    ) {
                        androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .align(if (icon == null) Alignment.Start else Alignment.CenterHorizontally)
                            ) {
                                title()
                            }
                        }
                    }
                }
                if (text != null) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides textContentColor
                    ) {
                        androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            Box(
                                modifier = Modifier
                                    .weight(weight = 1f, fill = false)
                                    .padding(bottom = 24.dp)
                                    .align(Alignment.Start)
                            ) {
                                text()
                            }
                        }
                    }
                }
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}

