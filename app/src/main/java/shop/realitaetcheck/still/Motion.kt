package shop.realitaetcheck.still

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.*

/** Most of the way happens early, so the destination shows after a short pull and the rest only settles. */
private fun eased(p: Float)=1f-(1f-p.coerceIn(0f,1f)).let { it*it }

/**
 * The system back gesture as something you can hold. While the finger moves, [follow] gets 0 to 1 and the
 * destination already shows. Letting go calls [commit], sliding back to the edge calls [cancel].
 * A button press or Esc skips straight to [commit].
 */
@Composable internal fun BackGesture(enabled: Boolean,follow: suspend (Float,Boolean)->Unit,cancel: suspend ()->Unit,commit: suspend ()->Unit) {
    val scope=rememberCoroutineScope()
    val onFollow by rememberUpdatedState(follow); val onCancel by rememberUpdatedState(cancel); val onCommit by rememberUpdatedState(commit)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { onFollow(eased(it.progress),it.swipeEdge==BackEventCompat.EDGE_RIGHT) }
            // Runs in its own scope: committing turns this handler off, the closing motion must outlive it.
            scope.launch { onCommit() }
        } catch(e: CancellationException) {
            scope.launch { onCancel() }
            throw e
        }
    }
}

/** Everything that moves across pages. One instance lives as long as the app is on screen. */
@Stable internal class Scene {
    /** 0 the page below, 1 the editor. */
    val open=Animatable(0f)
    /** 0 a day in its place, 1 the entry fills the screen. */
    val day=Animatable(0f)
    /** 1 Heute, 0 one of the other tabs. */
    val home=Animatable(1f)
    /** 0 the week, 1 the whole month on Heute. */
    val month=Animatable(0f)
    /** 1 while listening. */
    val record=Animatable(0f)
    val settings=Animatable(0f)
    val sub=Animatable(0f)
    var backFromRight by mutableStateOf(false)
    var time by mutableFloatStateOf(0f)
    /** Where the question stands on Heute and in the editor. One canvas draws both and the way between them. */
    val homeQuestion=QuestionSlot()
    val editorQuestion=QuestionSlot()
    val side=Sideways()
    /** 1 while the keyboard is up. */
    val keys=Animatable(0f)
    var chip by mutableStateOf(Rect.Zero)
    /** Windows of the days, by page and date. An entry grows out of its window and returns to it. */
    val windows=HashMap<String,Rect>()
}

internal fun smooth(from: Float,to: Float,x: Float): Float { val t=((x-from)/(to-from)).coerceIn(0f,1f); return t*t*(3-2*t) }
/** Heute leaves before the editor arrives, so a held back gesture always shows one of them clearly. */
internal fun leaving(open: Float)=(1f-open*1.7f).coerceIn(0f,1f)
internal fun arriving(open: Float)=((open-.72f)/.28f).coerceIn(0f,1f)
/** What lies below an entry comes back while the entry is dragged away. */
internal fun beneath(day: Float)=1f-smooth(.2f,.92f,day)
internal fun Modifier.seen(alpha: ()->Float)=graphicsLayer { this.alpha=alpha().coerceIn(0f,1f) }
/** Leaves the screen entirely once invisible, so nothing hidden can be touched or read aloud. */
@Composable internal fun whileVisible(value: ()->Float): Boolean = remember(value) { derivedStateOf { value()>.004f } }.value

/** Places content at a rectangle that is read during layout only. */
internal fun Modifier.at(rect: ()->Rect)=layout { measurable,constraints ->
    val r=rect()
    val placed=measurable.measure(Constraints.fixed(r.width.roundToInt().coerceAtLeast(0),r.height.roundToInt().coerceAtLeast(0)))
    layout(constraints.maxWidth,constraints.maxHeight) { placed.place(r.left.roundToInt(),r.top.roundToInt()) }
}

/** Turning to a neighbour: follows the finger at 0.7, the next one comes in from the other side. */
@Stable internal class Sideways {
    val x=Animatable(0f)
    suspend fun turn(direction: Int,density: Float,look: Look,change: ()->Unit) {
        change()
        if(look.calm) x.snapTo(0f) else { x.snapTo(direction*48*density); x.animateTo(0f,Springs.sideways) }
    }
}
internal fun Modifier.shifted(side: Sideways)=graphicsLayer {
    translationX=side.x.value*.7f
    alpha=(1f-abs(side.x.value)/(220*density)).coerceIn(0f,1f)
}
/** Sideways only, starting at least 32 dp from the edges: the edges belong to Android's back gesture. */
internal fun Modifier.sideways(side: Sideways,enabled: Boolean=true,turn: (Int)->Unit): Modifier = composed {
    val scope=rememberCoroutineScope()
    val look=LocalLook.current
    val feel=LocalHapticFeedback.current
    val width=LocalWindowInfo.current.containerSize.width
    val go by rememberUpdatedState(turn)
    var left by remember { mutableFloatStateOf(0f) }
    onGloballyPositioned { left=it.positionInRoot().x }.pointerInput(enabled,width) {
        if(enabled) awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val at=left+down.position.x
            if(at<32.dp.toPx() || at>width-32.dp.toPx()) return@awaitEachGesture
            val start=awaitHorizontalTouchSlopOrCancellation(down.id) { change,_ -> change.consume() } ?: return@awaitEachGesture
            val speed=VelocityTracker()
            var dx=0f; var told=false
            val done=horizontalDrag(start.id) {
                dx+=it.positionChange().x; speed.addPosition(it.uptimeMillis,it.position); it.consume()
                val past=abs(dx)>72.dp.toPx()
                if(past!=told) { told=past; if(past) feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                scope.launch { side.x.snapTo(dx) }
            }
            val v=speed.calculateVelocity().x
            val far=abs(dx)>72.dp.toPx() || abs(dx)>24.dp.toPx() && abs(v)>500.dp.toPx() && sign(v)==sign(dx)
            if(done && far) go(if(dx<0) 1 else -1)
            else scope.launch { side.x.animateTo(0f,look.of(Springs.sideways)) }
        }
    }
}

/** A vertical pull with its own progress, for the light and for the calendar. */
internal fun Modifier.pull(enabled: Boolean,distance: Dp,follow: suspend (Float)->Unit,release: suspend (Float,Boolean)->Unit): Modifier = composed {
    val scope=rememberCoroutineScope()
    val feel=LocalHapticFeedback.current
    val onFollow by rememberUpdatedState(follow); val onRelease by rememberUpdatedState(release)
    pointerInput(enabled,distance) {
        if(enabled) awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val start=awaitVerticalTouchSlopOrCancellation(down.id) { change,_ -> change.consume() } ?: return@awaitEachGesture
            val speed=VelocityTracker()
            var dy=0f; var told=false
            val done=verticalDrag(start.id) {
                dy+=it.positionChange().y; speed.addPosition(it.uptimeMillis,it.position); it.consume()
                val past=abs(dy)>80.dp.toPx()
                if(past!=told) { told=past; if(past) feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val now=dy/distance.toPx()
                scope.launch { onFollow(now) }
            }
            val v=speed.calculateVelocity().y
            val far=abs(dy)>80.dp.toPx() || abs(dy)>24.dp.toPx() && abs(v)>500.dp.toPx() && sign(v)==sign(dy)
            val now=dy/distance.toPx()
            scope.launch { onRelease(now,done && far) }
        }
    }
}

/** A page above another. While it is dragged back it turns into a sheet of its own and shows what lies below. */
internal fun Modifier.above(value: ()->Float,fromRight: ()->Boolean): Modifier = composed {
    val calm=LocalLook.current.calm
    graphicsLayer {
        val v=value().coerceIn(0f,1.02f)
        alpha=if(calm) v else (v*2.2f).coerceAtMost(1f)
        val away=if(calm) 0f else (1f-v).coerceAtLeast(0f)
        scaleX=1f-.16f*away; scaleY=scaleX
        translationX=(if(fromRight()) -1 else 1)*away*56.dp.toPx()
        clip=away>.001f
        shape=RoundedCornerShape((36*min(1f,away*5)).dp)
    }.drawBehind {
        val away=if(calm) 0f else (1f-value()).coerceIn(0f,1f)
        drawRect(lerp(Ground,Raised,min(1f,away*5)))
    }
}

// ---- Sheets --------------------------------------------------------------------------------

internal class SheetSpec(val title: String,val dirty: ()->Boolean,val content: @Composable ColumnScope.(()->Unit)->Unit)
@Stable internal class Sheets {
    var current by mutableStateOf<SheetSpec?>(null)
        private set
    fun show(title: String,dirty: ()->Boolean={ false },content: @Composable ColumnScope.(close: ()->Unit)->Unit) { current=SheetSpec(title,dirty,content) }
    fun gone(spec: SheetSpec) { if(current===spec) current=null }
}
internal val LocalSheets = staticCompositionLocalOf<Sheets> { error("No sheets") }

/** Rises from below, on wide screens beside the content. Pull it down, tap outside or go back to close it. */
@Composable internal fun SheetHost(sheets: Sheets,wide: Boolean) {
    val spec=sheets.current ?: return
    key(spec) {
        val look=LocalLook.current
        val scope=rememberCoroutineScope()
        val away=remember { Animatable(1f) }
        var size by remember { mutableStateOf(IntSize(1,1)) }
        var asking by remember { mutableStateOf(false) }
        val keyboard=LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) { away.animateTo(0f,look.of(spring(.92f,280f))) }
        fun close() { keyboard?.hide(); scope.launch { away.animateTo(1f,look.of(spring(1f,320f))); sheets.gone(spec) } }
        fun leave() { if(spec.dirty() && !asking) { asking=true; scope.launch { away.animateTo(0f,look.of(Springs.action)) } } else close() }
        BackGesture(true,{ p,_ -> away.snapTo(p*.28f) },{ away.animateTo(0f,look.of(Springs.action)) },{ leave() })
        val length=if(wide) size.width else size.height
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha=.62f*(1f-away.value.coerceIn(0f,1f)))) }
                .pointerInput(Unit) { detectTapGestures { leave() } }.semantics { contentDescription="Schließen"; onClick { leave(); true } })
            val shape=if(wide) RoundedCornerShape(36.dp) else RoundedCornerShape(topStart=36.dp,topEnd=36.dp)
            val move: suspend (Float)->Unit={ d -> away.snapTo((away.value+d/length.coerceAtLeast(1)).coerceIn(0f,1f)) }
            val scroll=rememberScrollState()
            val nested=remember { object : NestedScrollConnection {
                override fun onPreScroll(available: Offset,source: NestedScrollSource): Offset {
                    if(wide || away.value<=0f || available.y>=0) return Offset.Zero
                    scope.launch { move(available.y) }
                    return Offset(0f,available.y)
                }
                override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource): Offset {
                    if(wide || available.y<=0 || source!=NestedScrollSource.UserInput) return Offset.Zero
                    scope.launch { move(available.y) }
                    return Offset(0f,available.y)
                }
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if(away.value<=0f) return Velocity.Zero
                    if(away.value>.28f || available.y>1400) leave() else away.animateTo(0f,look.of(Springs.action))
                    return available
                }
            } }
            Column(Modifier.align(if(wide) Alignment.CenterEnd else Alignment.BottomCenter)
                .then(if(wide) Modifier.windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp).width(420.dp).heightIn(min=320.dp) else Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top=24.dp).widthIn(max=600.dp).fillMaxWidth())
                .onSizeChanged { size=it }
                .graphicsLayer {
                    val a=away.value.coerceAtLeast(-.02f)
                    if(look.calm) alpha=1f-a else if(wide) translationX=a*(size.width+24.dp.toPx()) else translationY=a*size.height
                }
                .clip(shape).background(Raised).pointerInput(Unit) { detectTapGestures {} }
                .semantics { paneTitle=spec.title; isTraversalGroup=true }
                .nestedScroll(nested)
                .imePadding().then(if(wide) Modifier else Modifier.windowInsetsPadding(WindowInsets.navigationBars))) {
                Box(Modifier.fillMaxWidth().height(28.dp).draggable(rememberDraggableState { d -> if(!wide) scope.launch { move(d) } },Orientation.Vertical,
                    onDragStopped={ v -> if(away.value>.28f || v>1400) leave() else away.animateTo(0f,look.of(Springs.action)) }),contentAlignment=Alignment.Center) {
                    if(!wide) Box(Modifier.size(36.dp,4.dp).background(Quiet,RoundedCornerShape(2.dp)))
                }
                Row(Modifier.fillMaxWidth().padding(start=24.dp,end=14.dp),verticalAlignment=Alignment.CenterVertically) {
                    androidx.compose.material3.Text(spec.title,Modifier.weight(1f).semantics { heading() },color=Ink,style=Type.head())
                    RoundButton("close","Schließen",null) { leave() }
                }
                Column(Modifier.weight(1f,false).verticalScroll(scroll).padding(start=24.dp,end=24.dp,top=6.dp,bottom=24.dp)) {
                    if(asking) {
                        Body("Deine Eingabe ist noch nicht gesichert.",Modifier.padding(top=6.dp).semantics { liveRegion=LiveRegionMode.Assertive },color=Ink)
                        Row(horizontalArrangement=Arrangement.spacedBy(24.dp)) {
                            TextAction("Weiter bearbeiten",color=Accent) { asking=false }
                            TextAction("Verwerfen",color=Fault) { close() }
                        }
                    }
                    val content=spec.content
                    content(::close)
                }
            }
        }
    }
}
