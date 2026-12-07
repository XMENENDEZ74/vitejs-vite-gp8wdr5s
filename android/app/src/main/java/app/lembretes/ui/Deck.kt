package app.lembretes.ui

import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.lembretes.Reminder
import app.lembretes.Repeat
import app.lembretes.formatDue
import app.lembretes.toneColors
import app.lembretes.toneOf
import kotlinx.coroutines.launch
import kotlin.math.abs

private val CARD_HEIGHT = 150.dp
private val PEEK = 64.dp
private val GAP = 12.dp
private val SHAPE = RoundedCornerShape(22.dp)

/**
 * Pilha de cartões sobrepostos. Cada cartão deixa à mostra a faixa do título do anterior;
 * o cartão aberto empurra os seguintes para baixo.
 */
@Composable
fun Deck(
    items: List<Reminder>,
    now: Long,
    openId: String?,
    onOpenChange: (String?) -> Unit,
    onDone: (String) -> Unit,
    onSnooze: (String) -> Unit,
    onEdit: (String) -> Unit,
    onToggleStep: (String, String) -> Unit,
    onStartTimer: (String) -> Unit,
    timerFor: String?,
) {
    val density = LocalDensity.current
    val peekPx = with(density) { PEEK.roundToPx() }
    val gapPx = with(density) { GAP.roundToPx() }
    val collapsedPx = with(density) { CARD_HEIGHT.roundToPx() }
    val heights = remember { mutableStateMapOf<String, Int>() }
    var pull by remember { mutableStateOf<Pair<Int, Float>?>(null) } // (índice segurado, quanto desceu)
    val pullThreshold = with(density) { 60.dp.toPx() }

    val current = if (items.any { it.id == openId }) openId else items.lastOrNull()?.id

    val ys = IntArray(items.size)
    var y = 0
    items.forEachIndexed { i, r ->
        ys[i] = y
        y += if (r.id == current) (heights[r.id] ?: collapsedPx) + gapPx else peekPx
    }
    val totalPx = if (items.isEmpty()) 0 else
        ys.last() + (heights[items.last().id] ?: collapsedPx) + (pull?.second?.toInt() ?: 0)

    Box(Modifier.fillMaxWidth().height(with(density) { totalPx.toDp() })) {
        items.forEachIndexed { i, r ->
            key(r.id) {
                val p = pull
                val extra = if (p != null && i >= p.first) p.second.toInt() else 0
                val animY by animateIntAsState(
                    targetValue = ys[i] + extra,
                    animationSpec = if (p != null) snap() else spring(stiffness = 500f),
                    label = "y",
                )
                SwipeCard(
                    r = r,
                    index = i,
                    now = now,
                    open = r.id == current,
                    held = p?.first == i,
                    modifier = Modifier
                        .zIndex(i.toFloat())
                        .offset { IntOffset(0, animY) }
                        .onSizeChanged { heights[r.id] = it.height },
                    onTap = { onOpenChange(if (r.id == current) null else r.id) },
                    onDone = { onDone(r.id) },
                    onSnooze = { onSnooze(r.id) },
                    onEdit = { onEdit(r.id) },
                    onToggleStep = { stepId -> onToggleStep(r.id, stepId) },
                    onStartTimer = { onStartTimer(r.id) },
                    timerRunning = timerFor == r.id,
                    onHold = { pull = i to 0f },
                    onPull = { dy -> pull = i to dy },
                    onRelease = {
                        val dy = pull?.second ?: 0f
                        pull = null
                        if (dy > pullThreshold && i > 0) onOpenChange(items[i - 1].id)
                    },
                )
            }
        }
    }
}

@Composable
private fun SwipeCard(
    r: Reminder,
    index: Int,
    now: Long,
    open: Boolean,
    held: Boolean,
    modifier: Modifier,
    onTap: () -> Unit,
    onDone: () -> Unit,
    onSnooze: () -> Unit,
    onEdit: () -> Unit,
    onToggleStep: (String) -> Unit,
    onStartTimer: () -> Unit,
    timerRunning: Boolean,
    onHold: () -> Unit,
    onPull: (Float) -> Unit,
    onRelease: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val offsetX = remember { Animatable(0f) }
    val threshold = with(density) { 100.dp.toPx() }
    val screenW = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    var pressedAt by remember { mutableLongStateOf(0L) }

    // os gestos são criados uma vez por cartão; estas referências sempre apontam para a versão atual
    val tap by rememberUpdatedState(onTap)
    val done by rememberUpdatedState(onDone)
    val snooze by rememberUpdatedState(onSnooze)
    val hold by rememberUpdatedState(onHold)
    val pullBy by rememberUpdatedState(onPull)
    val release by rememberUpdatedState(onRelease)

    val s = LocalStr.current
    val prefs = LocalPrefs.current
    val tone = toneOf(r, now)
    val (c1, c2) = toneColors(tone, index % 2 == 1, prefs.accent)
    val scale by animateFloatAsState(if (held) 1.03f else 1f, label = "scale")

    Box(modifier.fillMaxWidth()) {
        val x = offsetX.value
        if (x != 0f) {
            val doneSide = x > 0
            val armed = abs(x) > threshold
            val bg = when {
                doneSide && armed -> Color(0xFF16A34A)
                doneSide -> Color(0xFF22A755)
                armed -> Color(0xFFD97706)
                else -> Color(0xFFE08A1E)
            }
            Box(
                Modifier.matchParentSize().clip(SHAPE).background(bg).padding(20.dp),
                contentAlignment = if (doneSide) Alignment.TopStart else Alignment.TopEnd,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (doneSide) {
                        Icon(Icons.Filled.Check, null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(s.done, color = Color.White, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(s.snooze(s.duration(prefs.snoozeMin)), color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Notifications, null, tint = Color.White)
                    }
                }
            }
        }

        Column(
            Modifier
                .graphicsLayer {
                    translationX = offsetX.value
                    rotationZ = offsetX.value / (40f * density.density)
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(if (held) 18.dp else 6.dp, SHAPE)
                .clip(SHAPE)
                .background(Brush.linearGradient(listOf(Color(c1), Color(c2))))
                .pointerInput(r.id) {
                    detectTapGestures(
                        onPress = { pressedAt = SystemClock.uptimeMillis() },
                        // segurar (para puxar) não conta como toque
                        onTap = { if (SystemClock.uptimeMillis() - pressedAt < 400) tap() },
                    )
                }
                .pointerInput(r.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                val v = offsetX.value
                                when {
                                    v > threshold -> {
                                        offsetX.animateTo(screenW, tween(200)); done(); offsetX.snapTo(0f)
                                    }
                                    v < -threshold -> {
                                        offsetX.animateTo(-screenW, tween(200)); snooze(); offsetX.snapTo(0f)
                                    }
                                    else -> offsetX.animateTo(0f, spring())
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                    ) { change, amount ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + amount) }
                    }
                }
                .pointerInput(r.id) {
                    var acc = 0f
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            acc = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            hold()
                        },
                        onDragEnd = { release() },
                        onDragCancel = { release() },
                    ) { change, amount ->
                        change.consume()
                        acc += amount.y
                        pullBy(acc.coerceAtLeast(0f))
                    }
                }
                .then(if (open) Modifier.heightIn(min = CARD_HEIGHT) else Modifier.height(CARD_HEIGHT))
                .animateContentSize(),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = PEEK).padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    r.title,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    maxLines = if (open) 4 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (!open && r.steps.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Pill("${r.stepsDone}/${r.steps.size}")
                }
                if (!open && r.due != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        formatDue(r.due, now, s),
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x33FFFFFF))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    s.tone(tone),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0x2E000000))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
                if (r.notes.isNotBlank()) Text(r.notes, color = Color(0xEBFFFFFF), fontSize = 15.sp)
                if (r.steps.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x1F000000)).padding(vertical = 4.dp),
                    ) {
                        val next = r.nextStep?.id
                        r.steps.forEach { st ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onToggleStep(st.id) }.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier.size(22.dp).clip(RoundedCornerShape(50))
                                        .then(
                                            if (st.done) Modifier.background(Color.White)
                                            else Modifier.border(2.dp, Color(0xCCFFFFFF), RoundedCornerShape(50))
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (st.done) Icon(Icons.Filled.Check, null, tint = Color(c2), modifier = Modifier.size(15.dp))
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    st.text,
                                    color = if (st.done) Color(0x99FFFFFF) else Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = if (st.id == next) FontWeight.SemiBold else FontWeight.Normal,
                                    textDecoration = if (st.done) TextDecoration.LineThrough else null,
                                )
                            }
                        }
                    }
                }
                if (r.due != null || r.repeat != Repeat.NONE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        r.due?.let { Meta(Icons.Filled.DateRange, formatDue(it, now, s)) }
                        if (r.repeat != Repeat.NONE) Meta(Icons.Filled.Refresh, s.repeat(r.repeat))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CardButton(if (timerRunning) "⏱" else "⏱ 5 min", null, solid = false, onClick = onStartTimer)
                    CardButton(s.edit, Icons.Filled.Edit, solid = false, onClick = onEdit)
                    Spacer(Modifier.weight(1f))
                    CardButton(s.done, Icons.Filled.Check, solid = true, onClick = onDone)
                }
            }
        }
    }
}

@Composable
private fun Meta(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Color(0xEBFFFFFF), modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = Color(0xEBFFFFFF), fontSize = 14.sp)
    }
}

@Composable
private fun Pill(text: String) {
    Text(
        text, color = Color.White, fontSize = 12.sp, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

@Composable
private fun CardButton(label: String, icon: ImageVector?, solid: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .height(42.dp)
            .clip(shape)
            .then(
                if (solid) Modifier.background(Color.White)
                else Modifier.border(1.dp, Color(0x73FFFFFF), shape)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = if (solid) Color(0xFF111111) else Color.White
        if (icon != null) {
            Icon(icon, null, tint = c, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = c, fontSize = 14.sp, fontWeight = if (solid) FontWeight.SemiBold else FontWeight.Normal)
    }
}
