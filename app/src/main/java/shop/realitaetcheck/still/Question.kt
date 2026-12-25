package shop.realitaetcheck.still

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.*
import kotlin.math.*

/** A reserved place for the question. The words themselves are drawn by [QuestionMorph]. */
@Stable internal class QuestionSlot {
    var text by mutableStateOf("")
    /** Always set together with [pose], so words never land in the lines of another question. */
    var words by mutableStateOf<Prepared?>(null)
    var at by mutableStateOf(Offset.Zero)
    var pose by mutableStateOf<Pose?>(null)
    /** The smaller setting while speaking or typing. */
    var small by mutableStateOf<Pose?>(null)
}
/** Large lines stand closer together than small ones. */
internal fun Density.leading(size: Float): Float {
    val sp=size/density/fontScale
    return size*when { sp<=24 -> 1.2f; sp<=34 -> mix(1.2f,1.09f,(sp-24)/10); sp<=54 -> mix(1.09f,1f,(sp-34)/20); else -> .98f }
}

/** On Heute the question takes the largest size that fits into what the calendar leaves free. */
@Composable internal fun HomeQuestion(scene: Scene,text: String,most: Int,month: ()->Float,modifier: Modifier=Modifier,actions: @Composable ()->Unit) {
    val paint=rememberFlowPaint(true)
    val words=remember(text,paint) { prepare(text,paint) }
    val slot=scene.homeQuestion
    val density=LocalDensity.current
    Layout(content=actions,modifier=modifier.onGloballyPositioned { slot.at=it.positionInRoot() }
        .semantics { heading(); this.text=AnnotatedString(text) }) { measurables,constraints ->
        val placed=measurables.map { it.measure(constraints.copy(minWidth=0,minHeight=0)) }
        val gap=10.dp.toPx()
        // The actions give up their room while the calendar opens.
        val below=(placed.sumOf { it.height }+(if(placed.isEmpty()) 0f else gap).roundToInt())*(1f-month().coerceIn(0f,1f))
        val pose=headline(words,constraints.maxWidth.toFloat(),constraints.maxHeight-below,most.sp.toPx(),15.sp.toPx(),{ with(density) { leading(it) } })
        slot.text=text; slot.words=words; slot.pose=pose
        layout(constraints.maxWidth,constraints.maxHeight) {
            var y=pose.height+gap
            placed.forEach { it.place(0,y.roundToInt()); y+=it.height }
        }
    }
}

/** In the editor the question keeps its room and gives it back to the text as it shrinks. */
@Composable internal fun EditorQuestion(scene: Scene,text: String,most: Int,least: Int,modifier: Modifier=Modifier) {
    val paint=rememberFlowPaint(true)
    val words=remember(text,paint) { prepare(text,paint) }
    val slot=scene.editorQuestion
    val density=LocalDensity.current
    Layout(content={},modifier=modifier.onGloballyPositioned { slot.at=it.positionInRoot() }.semantics { heading(); this.text=AnnotatedString(text) }) { _,constraints ->
        val width=constraints.maxWidth.toFloat()
        fun fit(size: Int)=headline(words,width,size.sp.toPx()*(if(size==most) 4.6f else 6.2f),size.sp.toPx(),15.sp.toPx(),{ with(density) { leading(it) } })
        val big=fit(most); val small=fit(least)
        slot.text=text; slot.words=words; slot.pose=big; slot.small=small
        layout(constraints.maxWidth,mix(big.height,small.height,shrink(scene)).roundToInt()) {}
    }
}
internal fun shrink(scene: Scene)=max(scene.record.value,scene.keys.value).coerceIn(0f,1f)

/** The old question fades before the new one rises, word by word. */
private class TextTurn {
    val way=Animatable(1f)
    var settled by mutableStateOf("")
    private class Held(val text: String,val words: Prepared,val at: Placed)
    private var held: Held?=null
    private var ghost: Held?=null
    suspend fun to(text: String,calm: Boolean,gone: Boolean=false) {
        // Nothing has to leave first at the start, or when the old one was already pushed aside.
        val first=settled.isEmpty() || gone
        way.snapTo(if(first && !calm) .2f else 0f); settled=text
        way.animateTo(1f,tween(if(calm) 200 else 1250,easing=LinearEasing))
        ghost=null
    }
    /** Remembers what stands there now and returns how far the current text has risen. */
    fun draw(scope: DrawScope,paint: Paint,text: String,words: Prepared,at: Placed,calm: Boolean,alpha: Float,under: (Float)->Float): Float {
        val h=held
        if(h==null || h.text!=text) { ghost=h?.takeIf { alpha>.5f }; held=Held(text,words,at) } else if(way.value>=1f) held=Held(text,words,at)
        val t=if(settled==text) way.value else 0f
        val g=ghost
        if(g!=null && g.text!=text && t<.3f) scope.drawPoses(g.words,paint,g.at,g.at,g.at,0f,0f,Ink.copy(alpha=alpha*(1f-smooth(0f,.28f,t))),alpha=under)
        return if(calm) t else easeRise.transform(((t-.2f)/.8f).coerceIn(0f,1f))
    }
}
private val easeRise=CubicBezierEasing(.25f,.3f,.25f,1f)

/** The question travels from Heute into the editor, and shrinks upwards as soon as somebody speaks. */
@Composable internal fun QuestionMorph(scene: Scene,frame: Frame,home: Boolean,writing: Boolean) {
    val paint=rememberFlowPaint(true)
    val look=LocalLook.current
    val a=scene.homeQuestion; val b=scene.editorQuestion
    val atHome=remember { TextTurn() }; val inEditor=remember { TextTurn() }
    LaunchedEffect(a.text) { if(a.text.isNotEmpty()) atHome.to(a.text,look.calm,scene.side.fade.value<1f) }
    LaunchedEffect(b.text) { if(b.text.isNotEmpty()) inEditor.to(b.text,look.calm) }
    val edge=frame.top+(if(frame.low) 46.dp else 60.dp)
    Canvas(Modifier.fillMaxSize()) {
        val c=scene.open.value; val cc=c.coerceIn(0f,1f); val r=shrink(scene)
        val first=a.words; val second=b.words
        val under: (Float)->Float={ y -> smooth(edge.toPx()-14.dp.toPx(),edge.toPx()+8.dp.toPx(),y) }
        val h=coming(scene.home.value)*beneath(scene.day.value)
        val from=a.pose?.let { Placed(it,a.at.x+scene.side.x.value*.7f,a.at.y) }
        val big=b.pose?.let { Placed(it,b.at.x,b.at.y) }; val small=b.small?.let { Placed(it,b.at.x,b.at.y) }
        val swipe=(1f-abs(scene.side.x.value)/220.dp.toPx()).coerceIn(0f,1f)
        val together=from!=null && first!=null && big!=null && small!=null && a.text==b.text && home && !look.calm && c>.001f
        if(together) drawPoses(first!!,paint,from!!,big!!,small!!,c,r,Ink,alpha={ y -> mix(1f,under(y),cc) })
        else {
            if(from!=null && first!=null) {
                val seen=h*leaving(cc)*swipe*scene.side.fade.value
                // The light is a window: a question that is swiped away passes behind its edge and never onto the black beside it.
                val near=if(frame.wide) frame.rail.toPx() else 0f; val far=if(frame.wide) frame.stageEnd.toPx() else size.width
                clipRect(near,0f,far,size.height) {
                    val risen=atHome.draw(this,paint,a.text,first,from,look.calm,seen) { 1f }
                    if(seen>.004f) drawPoses(first,paint,from,from,from,0f,0f,Ink.copy(alpha=seen),risen)
                }
            }
            if(big!=null && small!=null && second!=null) {
                val seen=arriving(c)
                val risen=if(c<.99f) 1f else inEditor.draw(this,paint,b.text,second,if(r<.5f) big else small,look.calm,seen,under)
                if(seen>.004f) drawPoses(second,paint,big,big,small,1f,r,Ink.copy(alpha=seen),risen,under)
            }
        }
    }
}
