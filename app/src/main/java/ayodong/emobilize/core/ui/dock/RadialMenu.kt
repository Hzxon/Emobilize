package ayodong.emobilize.core.ui.dock

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.res.stringResource
import ayodong.emobilize.R
import ayodong.emobilize.core.ui.theme.monoStyle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import ayodong.emobilize.core.ui.theme.AppMetrics
import ayodong.emobilize.core.ui.theme.LocalPalette
import ayodong.emobilize.core.ui.theme.appStyle
import ayodong.emobilize.core.ui.theme.menuColor
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun RadialMenu(
    tab: NavTab,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onAction: (FabAction) -> Unit,
    // A quick tap on the key switches between Departures and Route map; hold or drag opens the fan.
    onSwitchTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val onSwitchState = rememberUpdatedState(onSwitchTab)
    // Read only inside layer, draw and gesture lambdas, so the animation does not recompose the menu every frame.
    val progress = animateFloatAsState(
        targetValue = if (menuOpen) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "radialProgress",
    )
    val shown by remember { derivedStateOf { progress.value > 0.01f } }
    var highlighted by remember { mutableStateOf<FabAction?>(null) }
    // Where the finger points while it drags over the dial, in degrees from straight up; null in the hub or at rest.
    var pointerAngle by remember { mutableStateOf<Float?>(null) }
    val onOpenState = rememberUpdatedState(onMenuOpenChange)
    val menuOpenState = rememberUpdatedState(menuOpen)
    val onActionState = rememberUpdatedState(onAction)
    var widthPx by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val bottomInset = with(density) { WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().toPx() }
    val arcPx = with(density) { AppMetrics.arcRadius.toPx() }
    val fabPx = with(density) { AppMetrics.fabSize.toPx() }
    val nodePx = with(density) { AppMetrics.nodeSize.toPx() }
    val wheelPx = with(density) { (AppMetrics.arcRadius + AppMetrics.nodeSize).toPx() * 2f }
    val restFromBottom = with(density) { AppMetrics.fabCenterFromBottom.toPx() }
    val hubFromBottom = with(density) { (16.dp + AppMetrics.arcRadius).toPx() }
    val travelPx = hubFromBottom - restFromBottom
    val innerLimit = with(density) { DialInner.toPx() - 6.dp.toPx() }
    val outerLimit = arcPx + nodePx
    val centerX = widthPx / 2f
    val restY = heightPx - bottomInset - restFromBottom
    val hubY = heightPx - bottomInset - hubFromBottom
    val actions = remember(tab) {
        FabAction.entries.filter { tab != NavTab.Calendar || it != FabAction.Update }
    }

    LaunchedEffect(menuOpen) {
        if (!menuOpen) {
            highlighted = null
            pointerAngle = null
        }
    }

    val slices = remember(actions, tab) { dialSlices(actions, tab) }
    // Continuous spring physics loop driven by display frames without cancelling/restarting on
    // every touch event, so the needle glides smoothly during drag and settles cleanly on release.
    var needleAngle by remember { mutableFloatStateOf(0f) }
    val slicesState = rememberUpdatedState(slices)
    LaunchedEffect(shown) {
        if (!shown) {
            needleAngle = 0f
            return@LaunchedEffect
        }
        var position = needleAngle
        var velocity = 0f
        fun currentTarget(): Float =
            pointerAngle ?: slicesState.value.firstOrNull { it.action == highlighted }?.center ?: 0f

        while (true) {
            val initialTarget = currentTarget()
            if (pointerAngle == null && abs(initialTarget - position) < 0.05f && abs(velocity) < 0.05f) {
                position = initialTarget
                velocity = 0f
                needleAngle = position
                snapshotFlow { pointerAngle to highlighted }.first { (following, _) ->
                    following != null || abs(currentTarget() - position) >= 0.05f
                }
            }
            var lastFrameNanos = 0L
            while (true) {
                val frameNanos = withFrameNanos { it }
                val dt = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastFrameNanos = frameNanos
                val following = pointerAngle != null
                val target = currentTarget()
                val stiffness = if (following) Spring.StiffnessHigh else Spring.StiffnessMedium
                val dampingRatio = if (following) 0.9f else 0.65f
                val damping = 2f * dampingRatio * sqrt(stiffness)
                val stepDt = dt / 4f
                repeat(4) {
                    val force = (target - position) * stiffness
                    val drag = velocity * damping
                    velocity += (force - drag) * stepDt
                    position += velocity * stepDt
                }
                needleAngle = position
                if (!following && abs(target - position) < 0.05f && abs(velocity) < 0.05f) {
                    position = target
                    velocity = 0f
                    needleAngle = target
                    break
                }
            }
        }
    }

    fun angleOf(position: Offset, origin: Offset): Float {
        val dx = position.x - origin.x
        val dy = position.y - origin.y
        return Math.toDegrees(atan2(dx.toDouble(), (-dy).toDouble())).toFloat()
    }

    // The slice under the finger, or null inside the hub or past the dial's rim.
    fun nearest(position: Offset, origin: Offset): FabAction? {
        val dx = position.x - origin.x
        val dy = position.y - origin.y
        val distance = hypot(dx, dy)
        if (distance < innerLimit || distance > outerLimit) return null
        val pointerAngle = angleOf(position, origin)
        return slices.firstOrNull { pointerAngle >= it.start && pointerAngle < it.end }?.action
    }

    // The finger's angle clamped to the dial's sweep, or null while it sits in the hub or bottom dead zone.
    fun fingerAngle(position: Offset, origin: Offset): Float? {
        val distance = hypot(position.x - origin.x, position.y - origin.y)
        if (distance < innerLimit || slices.isEmpty()) return null
        val raw = angleOf(position, origin)
        if (abs(raw) > 135f) return null
        return raw.coerceIn(slices.first().start, slices.last().end)
    }

    Box(
        modifier
            .fillMaxSize()
            .onSizeChanged {
                widthPx = it.width.toFloat()
                heightPx = it.height.toFloat()
            },
    ) {
        if (shown) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .background(palette.overlayBg)
                    .then(
                        if (menuOpen) {
                            Modifier.pointerInput(tab, arcPx, travelPx) {
                                detectTapGestures { offset ->
                                    val hub = Offset(size.width / 2f, size.height - bottomInset - hubFromBottom)
                                    val selected = nearest(offset, hub)
                                    onOpenState.value(false)
                                    if (selected != null) onActionState.value(selected)
                                }
                            }
                        } else {
                            Modifier
                        },
                    ),
            )
        }

        if (shown && widthPx > 0f) {
            Box(
                Modifier
                    .zIndex(1f)
                    .offset {
                        IntOffset(
                            (centerX - wheelPx / 2f).roundToInt(),
                            (hubY - wheelPx / 2f).roundToInt(),
                        )
                    }
                    .size(with(density) { wheelPx.toDp() })
                    .graphicsLayer {
                        val scale = progress.value.coerceAtLeast(0f)
                        scaleX = scale
                        scaleY = scale
                        alpha = progress.value.coerceIn(0f, 1f)
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val inner = DialInner.toPx()
                    val outer = DialOuter.toPx()
                    val rim = DialRim.toPx()
                    fun at(radius: Float, degrees: Float): Offset {
                        val radians = Math.toRadians(degrees.toDouble())
                        return Offset(
                            center.x + radius * sin(radians).toFloat(),
                            center.y - radius * cos(radians).toFloat(),
                        )
                    }
                    // Tick ring: a mark every 6 degrees, longer and brighter every 30.
                    for (deg in -120..120 step 6) {
                        val major = deg % 30 == 0
                        drawLine(
                            Color.White.copy(alpha = if (major) 0.8f else 0.35f),
                            at(156.dp.toPx(), deg.toFloat()),
                            at((if (major) 168 else 162).dp.toPx(), deg.toFloat()),
                            strokeWidth = (if (major) 2.5f else 1.5f).dp.toPx(),
                        )
                    }
                    // Slices: dark plates with an action-coloured rim. The picked one fills with
                    // its colour, grows past the rim and takes a signal-yellow rim.
                    slices.forEach { slice ->
                        val on = highlighted == slice.action
                        val fade = if (highlighted != null && !on) 0.6f else 1f
                        val color = dialColor(slice.action)
                        val reach = if (on) outer + DialLift.toPx() else outer
                        drawPath(sectorPath(center, inner, reach, slice.start, slice.end), if (on) color else DialPlate, alpha = fade)
                        drawPath(sectorPath(center, reach - rim, reach, slice.start, slice.end), if (on) palette.signal else color, alpha = fade)
                    }
                    slices.drop(1).forEach { slice ->
                        drawLine(DialSeam, at(inner, slice.start), at(outer - rim, slice.start), strokeWidth = 2.dp.toPx())
                    }
                    drawCircle(DialSeam, radius = 46.dp.toPx(), center = center)
                    drawCircle(DialHubRing, radius = 46.dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
                }
                // Needle on its own GPU-rotated layer with cached geometry so moving the needle does
                // not redraw the tick marks or reallocate slice paths.
                Spacer(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = needleAngle }
                        .drawWithCache {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val baseY = center.y - 47.dp.toPx()
                            val tipY = center.y - 150.dp.toPx()
                            val arrowRadius = 141.dp.toPx()
                            val wingRad = Math.toRadians(3.0)
                            val halfWing = arrowRadius * sin(wingRad).toFloat()
                            val wingY = center.y - arrowRadius * cos(wingRad).toFloat()
                            val arrowPath = Path().apply {
                                moveTo(center.x, tipY)
                                lineTo(center.x - halfWing, wingY)
                                lineTo(center.x + halfWing, wingY)
                                close()
                            }
                            val strokePx = 4.dp.toPx()
                            val needleColor = palette.signal
                            onDrawBehind {
                                drawLine(needleColor, Offset(center.x, baseY), Offset(center.x, tipY), strokeWidth = strokePx)
                                drawPath(arrowPath, needleColor)
                            }
                        },
                )

                // Destination sign above the dial: a prompt until a slice is picked, then its name.
                val picked = highlighted
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-42).dp)
                        .background(if (picked != null) palette.signal else palette.signalInk)
                        .border(2.dp, palette.signal)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        if (picked != null) stringResource(R.string.radial_picked, stringResource(picked.label).uppercase()) else stringResource(R.string.radial_slide_to_select),
                        style = monoStyle(13.sp, letterSpacing = 1.5.sp),
                        color = if (picked != null) palette.signalInk else palette.signal,
                        maxLines = 1,
                    )
                }

                slices.forEach { slice ->
                    val action = slice.action
                    val on = highlighted == action
                    val radians = Math.toRadians(slice.center.toDouble())
                    val reach = with(density) { (if (on) 101.dp else 95.dp).toPx() }
                    val x = wheelPx / 2f + (reach * sin(radians)).toFloat()
                    val y = wheelPx / 2f + (-reach * cos(radians)).toFloat()
                    val color = dialColor(action)
                    val actionLabel = stringResource(action.label)
                    Column(
                        modifier = Modifier
                            .offset {
                                IntOffset((x - nodePx / 2f).roundToInt(), (y - nodePx / 2f).roundToInt())
                            }
                            .size(AppMetrics.nodeSize)
                            .alpha(if (highlighted != null && !on) 0.6f else 1f)
                            .semantics {
                                contentDescription = actionLabel
                                onClick {
                                    onActionState.value(action)
                                    true
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                    ) {
                        Icon(
                            actionIcon(action),
                            contentDescription = null,
                            tint = if (on) Color.White else color,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            actionLabel.uppercase(),
                            style = monoStyle(11.sp, letterSpacing = 1.sp),
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        if (widthPx > 0f) {
            Box(
                modifier = Modifier
                    .zIndex(3f)
                    .offset {
                        IntOffset(
                            (centerX - fabPx / 2f).roundToInt(),
                            (restY - fabPx / 2f).roundToInt(),
                        )
                    }
                    .size(AppMetrics.fabSize)
                    .graphicsLayer { translationY = -travelPx * progress.value },
                contentAlignment = Alignment.Center,
            ) {
                FabFace(progress = { progress.value }, open = menuOpen, tab = tab)
            }

            val fabDescription = stringResource(
                when {
                    menuOpen -> R.string.radial_close_actions
                    tab == NavTab.Tasks -> R.string.radial_go_route_map
                    else -> R.string.radial_go_departures
                },
            )
            val openActionsLabel = stringResource(R.string.radial_open_actions)
            Box(
                modifier = Modifier
                    .zIndex(4f)
                    .offset {
                        IntOffset(
                            (centerX - fabPx / 2f).roundToInt(),
                            (restY - fabPx / 2f).roundToInt(),
                        )
                    }
                    .size(AppMetrics.fabSize)
                    .semantics {
                        contentDescription = fabDescription
                        onClick {
                            if (menuOpenState.value) onOpenState.value(false) else onSwitchState.value()
                            true
                        }
                        onLongClick(label = openActionsLabel) {
                            onOpenState.value(true)
                            true
                        }
                    }
                    .pointerInput(tab) {
                        val rest = Offset(size.width / 2f, size.height / 2f)
                        val origin = Offset(rest.x, rest.y - travelPx)
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val wasOpen = menuOpenState.value
                            down.consume()
                            // Closed: wait to see whether this is a tap (switch screen) or a hold or drag (open the fan).
                            var movedEarly = false
                            // A cancelled gesture arrives as an already consumed release; it must not count as a tap or a pick.
                            var cancelled = false
                            if (!wasOpen) {
                                val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || (!change.pressed && change.isConsumed)) {
                                            cancelled = true
                                            return@withTimeoutOrNull true
                                        }
                                        if (!change.pressed) {
                                            change.consume()
                                            return@withTimeoutOrNull true
                                        }
                                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                            return@withTimeoutOrNull false
                                        }
                                        change.consume()
                                    }
                                    @Suppress("UNREACHABLE_CODE")
                                    false
                                }
                                if (ended == true) {
                                    if (!cancelled) onSwitchState.value()
                                    return@awaitEachGesture
                                }
                                movedEarly = ended == false
                                onOpenState.value(true)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }

                            fun updateHover(position: Offset) {
                                // The needle rests while the finger is still on the key, below the hub.
                                val onKey = (position - rest).getDistance() < fabPx / 2f
                                pointerAngle = if (progress.value < 0.5f || onKey) null else fingerAngle(position, origin)
                                val next = if (progress.value < 0.5f) {
                                    null
                                } else {
                                    nearest(position, origin)
                                }
                                if (next != highlighted) {
                                    highlighted = next
                                    if (next != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }

                            updateHover(down.position)
                            var moved = movedEarly
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || (!change.pressed && change.isConsumed)) {
                                    cancelled = true
                                    break
                                }
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                }
                                updateHover(change.position)
                                change.consume()
                                if (!change.pressed) break
                            }

                            val selected = highlighted
                            highlighted = null
                            pointerAngle = null
                            when {
                                cancelled -> onOpenState.value(false)
                                selected != null -> {
                                    onOpenState.value(false)
                                    onActionState.value(selected)
                                }
                                moved -> onOpenState.value(false)
                                wasOpen -> onOpenState.value(false)
                                else -> Unit
                            }
                        }
                    },
            )
        }
    }
}

// The dial stays dark in both themes, like the board, so it carries its own bright action colours.
private val DialPlate = Color(0xFF1B1D21)
private val DialSeam = Color(0xFF111214)
private val DialHubRing = Color(0xFF3A3D44)
private val DialInner = 54.dp
private val DialOuter = 138.dp
private val DialRim = 8.dp
private val DialLift = 14.dp

private fun dialColor(action: FabAction): Color = when (action) {
    FabAction.Add -> Color(0xFF1FA35C)
    FabAction.Edit -> Color(0xFFE08A00)
    FabAction.Update -> Color(0xFF3B82F6)
    FabAction.Delete -> Color(0xFFFF5A4E)
}

private fun actionIcon(action: FabAction): ImageVector = when (action) {
    FabAction.Add -> Icons.Filled.Add
    FabAction.Update -> Icons.Filled.Refresh
    FabAction.Edit -> Icons.Filled.Edit
    FabAction.Delete -> Icons.Filled.Delete
}

private fun sectorPath(center: Offset, inner: Float, outer: Float, startDeg: Float, endDeg: Float): Path {
    fun point(radius: Float, degrees: Float): Offset {
        val radians = Math.toRadians(degrees.toDouble())
        return Offset(
            center.x + radius * sin(radians).toFloat(),
            center.y - radius * cos(radians).toFloat(),
        )
    }
    return Path().apply {
        moveTo(point(outer, startDeg).x, point(outer, startDeg).y)
        arcTo(
            rect = Rect(center.x - outer, center.y - outer, center.x + outer, center.y + outer),
            startAngleDegrees = startDeg - 90f,
            sweepAngleDegrees = endDeg - startDeg,
            forceMoveTo = false,
        )
        lineTo(point(inner, endDeg).x, point(inner, endDeg).y)
        arcTo(
            rect = Rect(center.x - inner, center.y - inner, center.x + inner, center.y + inner),
            startAngleDegrees = endDeg - 90f,
            sweepAngleDegrees = startDeg - endDeg,
            forceMoveTo = false,
        )
        close()
    }
}
