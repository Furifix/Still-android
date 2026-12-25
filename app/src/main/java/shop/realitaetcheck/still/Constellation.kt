package shop.realitaetcheck.still

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.*

// Two pictures of the dreams. What returns stands as a constellation, the last nights as lights over a horizon.

/** Where a motif stands, in dp: the middle of its light and the light's radius. */
internal data class Star(val x: Float,val y: Float,val r: Float)
internal const val LABEL=26f

/**
 * Places the motifs so that nothing overlaps, light and name taken together, and what shares dreams stands close.
 * The same dreams always give the same sky. [names] are the widths of the names. Where not all find room, the rarest stay out.
 */
internal fun constellation(all: List<Motif>,names: List<Float>,width: Float,height: Float): List<Star> {
    if(all.isEmpty()) return emptyList()
    val cell=max(56f,names.max())+GAP; val columns=(width/cell).toInt().coerceIn(1,4)
    val n=min(all.size,columns*(height/(2*SMALL+LABEL+GAP)).toInt().coerceAtLeast(1))
    val motifs=all.take(n); val rows=ceil(n/columns.toFloat()).toInt()
    val most=motifs.maxOf { it.dreams.size }.toFloat(); val least=motifs.minOf { it.dreams.size }.toFloat()
    val large=((height/rows-LABEL-GAP)/2).coerceIn(SMALL,if(n<=4) 34f else 29f)
    val r=FloatArray(n) { if(most==least) max(SMALL,large*.78f) else mix(max(SMALL,large*.5f),large,sqrt((motifs[it].dreams.size-least)/(most-least))) }
    // The box around light and name. Its middle lies a little below the light.
    val w=FloatArray(n) { (max(2*r[it],names[it])+GAP)/2 }; val h=FloatArray(n) { r[it]+(LABEL+GAP)/2 }
    val x=FloatArray(n); val y=FloatArray(n)
    for(i in 0 until n) { val far=sqrt(i/n.toFloat()); val a=i*2.39996f+2.6f; x[i]=width/2+cos(a)*far*width*.44f; y[i]=height/2+sin(a)*far*height*.42f }
    fun hold(i: Int) { x[i]=x[i].coerceIn(w[i],max(w[i],width-w[i])); y[i]=y[i].coerceIn(h[i],max(h[i],height-h[i])) }
    fun deep(i: Int,j: Int)=min(w[i]+w[j]-abs(x[j]-x[i]),h[i]+h[j]-abs(y[j]-y[i]))
    repeat(400) { round ->
        val pull=.02f*(1-round/400f)
        for(i in 0 until n) for(j in i+1 until n) {
            val dx=x[j]-x[i]; val dy=y[j]-y[i]
            if(round<300 && motifs[i].dreams.any { it in motifs[j].dreams }) { x[i]+=dx*pull; x[j]-=dx*pull; y[i]+=dy*pull; y[j]-=dy*pull }
            val ox=w[i]+w[j]-abs(x[j]-x[i]); val oy=h[i]+h[j]-abs(y[j]-y[i])
            if(ox>0 && oy>0) {
                // The way out that is shorter for this shape of sky, both give way by half.
                if(ox/width<oy/height) { val s=(ox/2+.3f)*(if(x[j]>=x[i]) 1 else -1); x[i]-=s; x[j]+=s } else { val s=(oy/2+.3f)*(if(y[j]>=y[i]) 1 else -1); y[i]-=s; y[j]+=s }
            }
            hold(i); hold(j)
        }
    }
    // Too crowded to drift apart: then they stand in rows, every second one a little aside.
    if((0 until n).any { i -> (i+1 until n).any { deep(i,it)>2f } }) for(i in 0 until n) {
        val row=i/columns; val here=min(columns,n-row*columns); val step=width/here
        x[i]=step*(i%columns+.5f)+(step/2-w[i]).coerceIn(0f,14f)*(if(row%2==0) -1 else 1); y[i]=height/rows*(row+.5f)
    }
    // Moving everything apart by the same measure keeps the shape and never makes two meet, so the sky may use all its room.
    fun spread(at: FloatArray,half: FloatArray,room: Float) {
        var f=1.9f
        fun left()=(0 until n).minOf { at[it]*f-half[it] }
        fun right()=(0 until n).maxOf { at[it]*f+half[it] }
        while(f>1f && right()-left()>room) f-=.02f
        if(f<1f) f=1f; val shift=(room-right()-left())/2; for(i in 0 until n) at[i]=at[i]*f+shift
    }
    spread(x,w,width); spread(y,h,height)
    return List(n) { Star(x[it],y[it]-LABEL/2,r[it]) }
}
private const val SMALL=13f
private const val GAP=10f

/** The page above the nights: two pictures in the same place, one tap apart. What is picked in either filters the list below. */
@Composable internal fun DreamGraphs(dreams: List<Note>,again: List<Motif>,personal: Personal,date: LocalDate,nights: Boolean,setNights: (Boolean)->Unit,picked: String,tall: Dp,pick: (String)->Unit) {
    val look=LocalLook.current
    val both=again.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
            if(both) Words(listOf(tr("Motive"),tr("Nächte")),if(nights) 1 else 0,tr("Was wiederkehrt")) { pick(""); setNights(it==1) }
            else Text(tr("Nächte"),Modifier.semantics { heading() },color=Ink,style=Type.text(620))
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(picked.isNotEmpty(),enter=fadeIn(tween(200)),exit=fadeOut(tween(140))) { TextAction(tr("Alle zeigen"),color=Accent) { pick("") } }
        }
        AnimatedContent(nights || !both,transitionSpec={ fadeIn(tween(if(look.calm) 160 else 280,60)) togetherWith fadeOut(tween(120)) },label="graph") { second ->
            if(second) Horizon(dreams,personal,date,picked,Modifier.fillMaxWidth().height(tall),pick) else Sky(again,picked,Modifier.fillMaxWidth().height(tall),pick)
        }
    }
}

private fun sway(i: Int,time: Float,unit: Float)=Offset(sin(time*.55f+i*1.7f)*2.4f*unit,cos(time*.43f+i*2.3f)*2f*unit)

@Composable private fun Sky(again: List<Motif>,picked: String,modifier: Modifier,pick: (String)->Unit) {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current
    val ambient=LocalAmbient.current
    val measure=rememberTextMeasurer()
    val rise=remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f,tween(if(look.calm) 200 else 1500,easing=LinearEasing)) }
    fun up(i: Int)=if(look.calm) rise.value else easeOut.transform(((rise.value-i*.055f)/.5f).coerceIn(0f,1f))
    BoxWithConstraints(modifier.semantics { contentDescription=tr("Was wiederkehrt") }) {
        val density=androidx.compose.ui.platform.LocalDensity.current
        val style=Type.small(620)
        val names=remember(again,density) { again.map { with(density) { measure.measure("${it.word} ${it.dreams.size}",style,maxLines=1).size.width.toDp().value }.coerceAtMost(124f) } }
        val stars=remember(again,names,maxWidth,maxHeight) { constellation(again,names,maxWidth.value,maxHeight.value) }
        val at=again.indexOfFirst { it.word==picked }
        val linked=remember(again) { again.map { a -> again.map { b -> if(a===b) 0 else a.dreams.count { it in b.dreams } } } }
        val chosen by animateFloatAsState(if(at>=0) 1f else 0f,look.of(Springs.day),label="chosen")
        var last by remember { mutableIntStateOf(at) }; if(at>=0) last=at
        val time={ if(look.flow) ambient?.time ?: 0f else 0f }
        Canvas(Modifier.fillMaxSize()) {
            val u=density.density; val t=time()
            // A line passes behind a name, never through it.
            val words=Path().apply { stars.forEachIndexed { i,s -> val c=Offset(s.x,s.y)*u+sway(i,t,u); val half=(names[i]/2+5)*u
                addRoundRect(androidx.compose.ui.geometry.RoundRect(c.x-half,c.y+(s.r+3)*u,c.x+half,c.y+(s.r+LABEL)*u,CornerRadius(8*u))) } }
            clipPath(words,ClipOp.Difference) { for(i in stars.indices) for(j in i+1 until stars.size) if(linked[i][j]>0) {
                val a=Offset(stars[i].x,stars[i].y)*u+sway(i,t,u); val b=Offset(stars[j].x,stars[j].y)*u+sway(j,t,u)
                val d=(b-a).getDistance(); if(d<1f) continue
                val from=a+(b-a)*((stars[i].r+5)*u/d).coerceAtMost(.5f); val to=b-(b-a)*((stars[j].r+5)*u/d).coerceAtMost(.5f)
                val grown=min(up(i),up(j))
                val mine=last==i || last==j
                val strength=mix(.20f+.08f*min(linked[i][j],3),if(mine) .75f else .07f,chosen)
                drawLine(Ink.copy(alpha=strength*grown),from,from+(to-from)*grown,(1.1f+.5f*min(linked[i][j],3))*u,StrokeCap.Round)
            } }
            stars.forEachIndexed { i,s ->
                val lit=if(last==i || last>=0 && linked[last][i]>0) 1f else mix(1f,.25f,chosen)
                val c=Offset(s.x,s.y)*u+sway(i,t,u); val far=s.r*2.1f*u
                drawCircle(Brush.radialGradient(listOf(labsOf(again[i].palette).glow().copy(alpha=(if(tone.bright) .20f else .42f)*up(i)*lit),Color.Transparent),c,far),far,c)
            }
        }
        stars.forEachIndexed { i,s -> val m=again[i]; key(m.word) {
            val touch=remember { MutableInteractionSource() }; val press=pressure(touch)
            val on=at==i
            val lit by animateFloatAsState(if(at<0 || on || linked[at][i]>0) 1f else .5f,look.of(Springs.day),label="lit")
            val grow by animateFloatAsState(if(on) 1f else 0f,look.of(Springs.switch),label="grow")
            val wide=max(max(2*s.r,names[i])+12,48f).dp; val high=max(2*s.r+LABEL,48f).dp
            Column(Modifier.offset((s.x-wide.value/2).dp,(s.y-s.r).dp).size(wide,high).graphicsLayer {
                val o=sway(i,time(),density.density); translationX=o.x; translationY=o.y
                alpha=up(i)*lit; val k=if(look.calm) 1f else (.6f+.4f*up(i))*(1f-.05f*press.value); scaleX=k; scaleY=k
            }.selectable(on,touch,null,role=Role.Button) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); pick(if(on) "" else m.word) }
                .clearAndSetSemantics { contentDescription=tr("%s, in %s Träumen",m.word,m.dreams.size); selected=on; role=Role.Button; onClick { pick(if(on) "" else m.word); true } },
                horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.size((2*s.r).dp),contentAlignment=Alignment.Center) {
                    MoodDot(m.palette,.3f+.09f*i,(2*s.r).dp)
                    Canvas(Modifier.fillMaxSize()) { if(grow>.01f) drawCircle(Ink.copy(alpha=grow.coerceIn(0f,1f)),size.minDimension/2+3.5f*this.density*grow,style=Stroke(1.6f*this.density)) }
                }
                Row(Modifier.padding(top=5.dp).wrapContentWidth(unbounded=true).widthIn(max=132.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(m.word,Modifier.weight(1f,false),color=Ink,style=style,maxLines=1,overflow=TextOverflow.Ellipsis); Text("${m.dreams.size}",color=Muted,style=Type.small(550),maxLines=1)
                }
            }
        } }
    }
}

internal const val NIGHTS=30
/** How much was kept of a night: nothing is 0, the fullest of these nights 1. */
internal fun fullness(dreams: List<Note>,date: LocalDate): List<Pair<Note,Float>?> {
    val by=dreams.groupBy(Note::day)
    val each=List(NIGHTS) { i -> by[date.minusDays((NIGHTS-1-i).toLong()).toString()] }
    fun words(all: List<Note>)=all.sumOf { it.own.split(Regex("\\s+")).count(String::isNotBlank) }
    val most=each.filterNotNull().maxOfOrNull(::words)?.coerceAtLeast(12) ?: 1
    return each.map { all -> all?.let { it.first() to sqrt(words(it)/most.toFloat()).coerceIn(.22f,1f) } }
}

/** Thirty nights side by side. A light is as tall as the dream was long and has the colour of its mood. */
@Composable private fun Horizon(dreams: List<Note>,personal: Personal,date: LocalDate,picked: String,modifier: Modifier,pick: (String)->Unit) {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current
    val nights=remember(dreams,date) { fullness(dreams,date) }
    val rise=remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f,tween(if(look.calm) 200 else 1200,easing=LinearEasing)) }
    val now by rememberUpdatedState(picked); val choose by rememberUpdatedState(pick)
    Column(modifier) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val step=maxWidth/NIGHTS; val high=maxHeight-14.dp; val bar=min(step*.72f,14.dp)
            fun nearest(x: Float,unit: Float): Int { val i=x/unit; return nights.indices.filter { nights[it]!=null }.minByOrNull { abs(it+.5f-i) } ?: -1 }
            Box(Modifier.fillMaxSize().pointerInput(nights) {
                detectTapGestures { p -> val unit=size.width/NIGHTS.toFloat(); val i=nearest(p.x,unit)
                    if(i>=0 && abs((i+.5f)*unit-p.x)<=max(28.dp.toPx(),unit)) { val day=nights[i]!!.first.day; feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose(if(now==day) "" else day) } else choose("") }
            }.pointerInput(nights) {
                // Gliding along the nights shows one dream after the other below.
                detectHorizontalDragGestures { change,_ -> change.consume(); val i=nearest(change.position.x,size.width/NIGHTS.toFloat())
                    if(i>=0 && nights[i]!!.first.day!=now) { feel.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick); choose(nights[i]!!.first.day) } }
            }) {
                Canvas(Modifier.fillMaxSize()) {
                    val unit=size.width/NIGHTS
                    nights.forEachIndexed { i,n -> if(n==null) drawCircle(Quiet.copy(alpha=.75f*rise.value),1.7f*density,Offset((i+.5f)*unit,size.height-bar.toPx()/2)) }
                }
                nights.forEachIndexed { i,n -> if(n!=null) key(n.first.day) {
                    val on=picked==n.first.day
                    val lit by animateFloatAsState(if(picked.isEmpty() || on) 1f else .38f,look.of(Springs.day),label="lit")
                    fun up()=if(look.calm) 1f else easeOut.transform(((rise.value-i*.014f)/.55f).coerceIn(0f,1f))
                    val tall=max(bar,high*n.second)
                    Box(Modifier.align(Alignment.BottomStart).offset(x=step*i+(step-bar)/2).size(bar,tall).graphicsLayer {
                        transformOrigin=TransformOrigin(.5f,1f); scaleY=up().coerceAtLeast(.02f); alpha=lit*(if(look.calm) rise.value else up())
                    }.clearAndSetSemantics { contentDescription=nightOf(n.first)+(if(n.first.mood.isBlank()) "" else ", "+personal.nameOf(n.first.mood).lowercase(Tongue.locale)); selected=on; role=Role.Button; onClick { pick(if(on) "" else n.first.day); true } }) {
                        LightPatch(labsOf(personal.colorOf(n.first)),seedOf(n.first.day),Modifier.fillMaxSize(),bar/2,center=false,level=1.05f)
                        if(on) Spacer(Modifier.fillMaxSize().border(1.5.dp,Ink,CircleShape))
                    }
                } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(date.minusDays(NIGHTS-1L).formatDe("d. MMM"),color=Muted,style=Type.small(),maxLines=1)
            val n=nights.count { it!=null }
            Text(if(n==1) tr("1 Traum in 30 Nächten") else tr("%s Träume in 30 Nächten",n),Modifier.weight(1f).padding(horizontal=8.dp),color=Ink,style=Type.small(620),maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            Text(tr("Heute"),color=Muted,style=Type.small(),maxLines=1)
        }
    }
}
