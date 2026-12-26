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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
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
    /** Follows [month] slowly. The light sinks and rises by this one. */
    val dusk=Animatable(0f)
    /** Once per start the light comes up. */
    val dawn=Animatable(0f)
    /** Einträge and Rückblick share their place, this one brings the new page in. */
    val swap=Animatable(1f)
    /** The icon the settings opened from. */
    var settingsFrom by mutableStateOf<Rect?>(null)
    /** 1 while listening. */
    val record=Animatable(0f)
    val settings=Animatable(0f)
    val sub=Animatable(0f)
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
/** Between two tabs the old page is gone before the new one shows, so two texts never lie over each other. */
internal fun coming(home: Float)=smooth(.45f,1f,home)
internal fun parting(home: Float)=1f-smooth(0f,.55f,home)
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

/** Turning to a neighbour: the old one leaves in the direction of the finger, then the next one comes in from the other side. */
@Stable internal class Sideways {
    val x=Animatable(0f)
    val fade=Animatable(1f)
    suspend fun turn(direction: Int,density: Float,look: Look,change: ()->Unit) = coroutineScope {
        val out=tween<Float>(if(look.calm) 120 else 240,easing=FastOutSlowInEasing)
        if(!look.calm) launch { x.animateTo(x.value-direction*40*density,out) }
        fade.animateTo(0f,out)
        change()
        x.snapTo(if(look.calm) 0f else direction*40*density)
        // The next one is composed and measured before it shows, otherwise the first half of its way is lost.
        repeat(2) { withFrameNanos {} }
        launch { fade.animateTo(1f,tween(if(look.calm) 160 else 460,easing=LinearOutSlowInEasing)) }
        x.animateTo(0f,look.of(Springs.sideways))
    }
}
internal fun Modifier.shifted(side: Sideways)=graphicsLayer {
    translationX=side.x.value*.7f
    alpha=(1f-abs(side.x.value)/(220*density)).coerceIn(0f,1f)*side.fade.value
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

/** What came from the right goes back to the right, from anywhere on the page. The other direction stays with the content. */
internal fun Modifier.backwards(enabled: Boolean,follow: suspend (Float)->Unit,cancel: suspend ()->Unit,commit: suspend ()->Unit): Modifier = composed {
    val scope=rememberCoroutineScope()
    val feel=LocalHapticFeedback.current
    val width=LocalWindowInfo.current.containerSize.width
    val onFollow by rememberUpdatedState(follow); val onCancel by rememberUpdatedState(cancel); val onCommit by rememberUpdatedState(commit)
    var left by remember { mutableFloatStateOf(0f) }
    onGloballyPositioned { left=it.positionInRoot().x }.pointerInput(enabled,width) {
        if(enabled) awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val at=left+down.position.x
            if(at<32.dp.toPx() || at>width-32.dp.toPx()) return@awaitEachGesture
            val start=awaitHorizontalTouchSlopOrCancellation(down.id) { change,over -> if(over>0f) change.consume() } ?: return@awaitEachGesture
            val speed=VelocityTracker()
            var dx=0f; var told=false
            val done=horizontalDrag(start.id) {
                dx=(dx+it.positionChange().x).coerceAtLeast(0f); speed.addPosition(it.uptimeMillis,it.position); it.consume()
                val past=dx>96.dp.toPx()
                if(past!=told) { told=past; if(past) feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
                val now=(dx/width).coerceIn(0f,1f)
                scope.launch { onFollow(now) }
            }
            val v=speed.calculateVelocity().x
            val far=dx>96.dp.toPx() && v>-300.dp.toPx() || dx>24.dp.toPx() && v>500.dp.toPx()
            scope.launch { if(done && far) onCommit() else onCancel() }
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

// ---- Out of an icon --------------------------------------------------------------------------

/** The last thing somebody touched. Whatever opens next grows out of it and returns to it. */
@Stable internal class Origin {
    private var at=Rect.Zero
    private var since=0L
    fun set(r: Rect) { at=r; since=android.os.SystemClock.uptimeMillis() }
    /** Only a touch from right now counts. A shortcut or a timer has no icon. */
    fun take(): Rect? = at.takeIf { it.width>0f && android.os.SystemClock.uptimeMillis()-since<900 }.also { at=Rect.Zero }
}
internal val LocalOrigin=staticCompositionLocalOf { Origin() }
internal class Place(private val origin: Origin) {
    var where: LayoutCoordinates?=null
    fun mark() { where?.takeIf { it.isAttached }?.let { origin.set(it.boundsInRoot()) } }
}
@Composable internal fun rememberPlace(): Place { val origin=LocalOrigin.current; return remember(origin) { Place(origin) } }
internal fun Modifier.place(p: Place)=onGloballyPositioned { p.where=it }

/** Pure black with a fine lit rim, so it stands clear of a black page. */
private fun DrawScope.rim(width: Float,height: Float,radius: Float,scale: Float,alpha: Float) {
    val w=1.dp.toPx()/scale
    drawRoundRect(Brush.verticalGradient(listOf(Ink.copy(alpha=.34f*alpha),Ink.copy(alpha=.13f*alpha)),0f,height),Offset(w/2,w/2),Size(width-w,height-w),CornerRadius(radius),style=Stroke(w))
}
internal fun Modifier.floating(radius: Dp)=clip(RoundedCornerShape(radius)).background(Raised).drawWithContent { drawContent(); rim(size.width,size.height,radius.toPx(),1f,1f) }

/**
 * Lays the content over the way from [from] to its own place. At 0 it is as large as the icon it came from,
 * at 1 it stands. The content keeps its layout and is only scaled, so nothing is measured on the way.
 */
internal fun Modifier.grown(value: ()->Float,from: ()->Rect?,radius: Dp,lift: ()->Float={ 0f }): Modifier = composed {
    val calm=LocalLook.current.calm
    var at by remember { mutableStateOf(Offset.Zero) }
    fun Density.now(size: Size): Pair<Rect,Float> {
        val v=value().coerceIn(0f,1.02f)
        val full=Rect(Offset.Zero,size)
        val start=from()?.translate(-at.x,-at.y) ?: Rect(size.width*.08f,size.height*.10f+24.dp.toPx(),size.width*.92f,size.height*.94f+24.dp.toPx())
        if(calm || v>=.9995f && v<=1.0005f) return full to 1f
        return Rect(mix(start.left,full.left,v),mix(start.top,full.top,v),mix(start.right,full.right,v),mix(start.bottom,full.bottom,v)) to ((mix(start.width,full.width,v))/size.width.coerceAtLeast(1f)).coerceAtLeast(.01f)
    }
    // Sits outside the moving layer, so it always tells the resting place.
    onGloballyPositioned { at=it.positionInRoot() }.graphicsLayer {
        val (r,s)=now(size)
        transformOrigin=TransformOrigin(0f,0f)
        translationX=r.left; translationY=r.top+lift(); scaleX=s; scaleY=s
        alpha=if(calm) value().coerceIn(0f,1f) else smooth(0f,.10f,value())
        val corner=mix(min(r.width,r.height)/2,radius.toPx(),value().coerceIn(0f,1f))/s
        clip=radius>0.dp || value()<.9995f
        shape=object : Shape { override fun createOutline(size: Size,layoutDirection: LayoutDirection,density: Density)=
            Outline.Rounded(RoundRect(Rect(0f,0f,size.width,min(size.height,r.height/s)),CornerRadius(corner))) }
    }.drawWithContent {
        val v=value()
        // A page that has arrived lies on the ground like every other page. Only what floats stays raised.
        drawRect(if(radius>0.dp) Raised else androidx.compose.ui.graphics.lerp(Raised,Ground,smooth(.7f,1f,v)))
        drawContent()
        if(!calm && v<.7f) drawRect(Raised.copy(alpha=1f-smooth(.12f,.7f,v)))
        val edge=if(radius>0.dp) 1f else 1f-smooth(.9f,1f,v)
        if(edge>0f) { val (r,s)=now(size); rim(size.width,min(size.height,r.height/s),mix(min(r.width,r.height)/2,radius.toPx(),v.coerceIn(0f,1f))/s,s,edge) }
    }
}
/** Lays itself over the page from the right, and nothing else. */
internal fun Modifier.laid(value: ()->Float): Modifier = composed {
    val calm=LocalLook.current.calm
    graphicsLayer { val away=(1f-value()).coerceIn(0f,1f); if(calm) alpha=1f-away else translationX=away*size.width }.background(Ground)
}
/** Scrolling down first folds what stands above the list, from 1 to 0. Pulling at the top of the list opens it again. */
internal fun folding(fold: Animatable<Float,AnimationVector1D>,scope: CoroutineScope,look: Look,travel: ()->Float)=object : NestedScrollConnection {
    private fun move(by: Float): Offset {
        val far=travel(); if(far<=0f) return Offset.Zero
        val next=(fold.value+by/far).coerceIn(0f,1f); val used=(next-fold.value)*far
        scope.launch(start=CoroutineStart.UNDISPATCHED) { fold.snapTo(next) }
        return Offset(0f,used)
    }
    override fun onPreScroll(available: Offset,source: NestedScrollSource)=if(available.y>=0 || fold.value<=0f) Offset.Zero else move(available.y)
    override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource)=if(available.y<=0 || fold.value>=1f) Offset.Zero else move(available.y)
    // A flick runs through the fold and on into the list. Only what comes to rest half way finds its end.
    override suspend fun onPostFling(consumed: Velocity,available: Velocity): Velocity {
        if(fold.value>0f && fold.value<1f) fold.animateTo(if(available.y+consumed.y<-300) 0f else if(available.y+consumed.y>300) 1f else if(fold.value<.5f) 0f else 1f,look.of(Springs.day))
        return Velocity.Zero
    }
}
/** A page is built and measured while it is still out of sight. Built on the way, it would swallow the first steps of its own movement. */
internal suspend fun Animatable<Float,AnimationVector1D>.enter(open: Boolean,spec: AnimationSpec<Float>) {
    if(open && value<.005f) { snapTo(.005f); repeat(2) { withFrameNanos {} } }
    animateTo(if(open) 1f else 0f,spec)
}
internal val easeOut=CubicBezierEasing(.16f,.72f,.22f,1f)
internal val slideIn=tween<Float>(300,easing=easeOut)

// ---- Sheets --------------------------------------------------------------------------------

/** [from] is where it starts, [home] the icon it goes back to. */
internal class SheetSpec(val title: String,val dirty: ()->Boolean,val from: Rect?,val home: Rect?,val follows: Boolean,val content: @Composable ColumnScope.(()->Unit)->Unit)
/** With [pages] the same contents stand on a page of their own instead of a floating sheet, as in the settings. */
@Stable internal class Sheets(private val origin: Origin,private val pages: Boolean=false) {
    /** Something typed is not saved yet, and somebody wants to leave. */
    var asking by mutableStateOf(false)
    var current by mutableStateOf<SheetSpec?>(null)
        private set
    /** Where the open sheet stands right now. The next one starts from there. */
    var standing=Rect.Zero
    fun show(title: String,dirty: ()->Boolean={ false },content: @Composable ColumnScope.(close: ()->Unit)->Unit) {
        val before=current; val touched=origin.take()
        if(pages && before!=null && before.dirty()) { asking=true; return }
        asking=false
        current=SheetSpec(title,dirty,if(before!=null && standing.width>0f) standing else touched,before?.home ?: touched,before!=null,content)
    }
    fun gone(spec: SheetSpec) { if(current===spec) { current=null; asking=false } }
    fun drop() { current=null; asking=false }
}
internal val LocalSheets = staticCompositionLocalOf<Sheets> { error("No sheets") }

@Composable internal fun Unsaved(stay: ()->Unit,leave: ()->Unit) {
    Body(tr("Deine Eingabe ist noch nicht gesichert."),Modifier.padding(top=6.dp).semantics { liveRegion=LiveRegionMode.Assertive },color=Ink)
    Row(horizontalArrangement=Arrangement.spacedBy(24.dp)) {
        TextAction(tr("Weiter bearbeiten"),color=Accent,onClick=stay)
        TextAction(tr("Verwerfen"),color=Fault,onClick=leave)
    }
}

/** A black sheet that opens out of the icon it belongs to and hangs from there. Pull it down, tap outside or go back to close it. */
@Composable internal fun SheetHost(sheets: Sheets,wide: Boolean) {
    val spec=sheets.current ?: return
    key(spec) {
        val look=LocalLook.current
        val scope=rememberCoroutineScope()
        val feel=LocalHapticFeedback.current
        val shown=remember { Animatable(0f) }
        val drag=remember { Animatable(0f) }
        var leaving by remember { mutableStateOf(false) }
        var asking by remember { mutableStateOf(false) }
        val keyboard=LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) { shown.animateTo(1f,look.of(Springs.grow)) }
        fun close() { if(leaving) return; keyboard?.hide(); leaving=true; scope.launch { launch { drag.animateTo(0f,look.of(Springs.shrink)) }; shown.animateTo(0f,look.of(Springs.shrink)); sheets.gone(spec) } }
        fun rest() { scope.launch { launch { drag.animateTo(0f,look.of(Springs.grow)) }; shown.animateTo(1f,look.of(Springs.grow)) } }
        fun leave() { if(spec.dirty() && !asking) { asking=true; rest() } else close() }
        BackGesture(!leaving,{ p,_ -> shown.snapTo(1f-p*.22f) },{ shown.animateTo(1f,look.of(Springs.grow)) },{ leave() })
        var root by remember { mutableStateOf(Offset.Zero) }
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().drawBehind { drawRect(tone.scrim.copy(alpha=tone.scrim.alpha*(if(spec.follows && !leaving) 1f else shown.value.coerceIn(0f,1f)))) }
                .pointerInput(Unit) { detectTapGestures { leave() } }.semantics { contentDescription=tr("Schließen"); onClick { leave(); true } })
            val scroll=rememberScrollState()
            fun pull(d: Float) { scope.launch { drag.snapTo((drag.value+d).coerceAtLeast(0f)) } }
            val far=with(LocalDensity.current) { 96.dp.toPx() }
            suspend fun let(speed: Float) {
                if(drag.value>far || speed>1400) { feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate); leave() } else drag.animateTo(0f,look.of(Springs.grow))
            }
            val nested=remember { object : NestedScrollConnection {
                override fun onPreScroll(available: Offset,source: NestedScrollSource): Offset {
                    if(drag.value<=0f || available.y>=0) return Offset.Zero
                    pull(available.y); return Offset(0f,available.y)
                }
                override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource): Offset {
                    if(available.y<=0 || source!=NestedScrollSource.UserInput) return Offset.Zero
                    pull(available.y); return Offset(0f,available.y)
                }
                override suspend fun onPreFling(available: Velocity): Velocity { if(drag.value<=0f) return Velocity.Zero; let(available.y); return available }
            } }
            val icon=spec.home ?: spec.from
            // Hangs from its icon as far as the screen allows: a menu at the top opens downwards, one at the bottom upwards.
            Layout(modifier=Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets(top=12.dp))).padding(horizontal=12.dp).padding(bottom=12.dp).onGloballyPositioned { root=it.positionInRoot() },content={
                Column(Modifier.onGloballyPositioned { if(!leaving) sheets.standing=it.boundsInRoot() }
                    .grown({ shown.value },{ if(leaving) spec.home else spec.from },32.dp) { drag.value }
                    .pointerInput(Unit) { detectTapGestures {} }.semantics { paneTitle=spec.title; isTraversalGroup=true }.nestedScroll(nested)) {
                    Row(Modifier.fillMaxWidth().draggable(rememberDraggableState { d -> pull(d) },Orientation.Vertical,onDragStopped={ v -> let(v) }).padding(start=24.dp,end=12.dp,top=14.dp),verticalAlignment=Alignment.CenterVertically) {
                        androidx.compose.material3.Text(spec.title,Modifier.weight(1f).semantics { heading() },color=Ink,style=Type.head())
                        RoundButton("close",tr("Schließen"),null) { leave() }
                    }
                    Column(Modifier.weight(1f,false).verticalScroll(scroll).padding(start=24.dp,end=24.dp,top=6.dp,bottom=24.dp)) {
                        if(asking) Unsaved({ asking=false },::close)
                        val content=spec.content
                        content(::close)
                    }
                }
            }) { list,limits ->
                val most=(if(wide) 420.dp else 480.dp).roundToPx().coerceAtMost(limits.maxWidth)
                val panel=list[0].measure(Constraints(most,most,0,limits.maxHeight))
                layout(limits.maxWidth,limits.maxHeight) {
                    val r=icon?.translate(-root.x,-root.y)
                    val x=if(r==null) (limits.maxWidth-most)/2f else if(r.center.x>limits.maxWidth/2) r.right+8.dp.toPx()-most else r.left-8.dp.toPx()
                    val y=if(r==null) (limits.maxHeight-panel.height).toFloat() else if(r.center.y>limits.maxHeight/2) r.bottom+8.dp.toPx()-panel.height else r.top-8.dp.toPx()
                    panel.place(x.roundToInt().coerceIn(0,limits.maxWidth-most),y.roundToInt().coerceIn(0,max(0,limits.maxHeight-panel.height)))
                }
            }
        }
    }
}
