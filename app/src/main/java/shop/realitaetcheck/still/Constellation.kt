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
@Composable internal fun DreamGraphs(dreams: List<Note>,again: List<Motif>,personal: Personal,date: LocalDate,nights: Boolean,setNights: (Boolean)->Unit,picked: String,tall: Dp,seen: MutableSet<String>,pick: (String)->Unit) {
    val look=LocalLook.current
    val both=again.isNotEmpty()
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
            if(both) Words(listOf(tr("Motive"),tr("Nächte")),if(nights) 1 else 0,tr("Was wiederkehrt")) { pick(""); setNights(it==1) }
            else Text(tr("Nächte"),Modifier.semantics { heading() },color=Ink,style=Type.text(620))
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(picked.isNotEmpty(),enter=fadeIn(tween(200)),exit=fadeOut(tween(140))) { TextAction(tr("Alle zeigen"),color=Accent) { pick("") } }
        }
        AnimatedContent(nights || !both,transitionSpec={ fadeIn(tween(if(look.calm) 160 else 280,60)) togetherWith fadeOut(tween(120)) using SizeTransform(clip=false) },label="graph") { second ->
            if(second) Horizon(dreams,personal,date,picked,Modifier.fillMaxWidth().height(tall),!seen.add("nights"),pick) else Sky(dreams,again,picked,Modifier.fillMaxWidth().height(tall),!seen.add("sky"),pick)
        }
    }
}

/** Keeps the last result, so coming back to a page does not work it out once more. */
internal class Once<T: Any> {
    @Volatile private var kept: Pair<List<Any?>,T>?=null
    fun of(vararg from: Any?,make: ()->T): T { val key=from.toList(); kept?.let { if(it.first==key) return it.second }; return make().also { kept=key to it } }
}
private val skies=Once<List<Star>>()
private val nightsBetween=Once<List<Spark>>()

private fun sway(i: Int,time: Float,unit: Float)=Offset(sin(time*.55f+i*1.7f)*2.4f*unit,cos(time*.43f+i*2.3f)*2f*unit)

/** One dream as a small star. [of] are the lights whose motifs it holds, and it stands between them. */
internal data class Spark(val day: String,val id: String,val x: Float,val y: Float,val of: List<Int>)
internal const val SPARKS=36

/** Places the latest dreams between the motifs they hold, clear of every light, of every name and of each other as far as there is room. */
internal fun sparks(dreams: List<Note>,all: List<Motif>,stars: List<Star>,names: List<Float>,width: Float,height: Float): List<Spark> {
    val found=dreams.map { d -> d to stars.indices.filter { d.id in all[it].dreams } }.filter { it.second.isNotEmpty() }.take(SPARKS)
        // Every star hangs on its smoke. The latest dreams come first, until all ways are taken.
        .let { all -> var ways=0; all.takeWhile { ways+=it.second.size; ways<=WAYS } }
    val n=found.size; val x=FloatArray(n); val y=FloatArray(n)
    found.forEachIndexed { k,(d,of) ->
        val turn=((d.id.hashCode() and 0xFFFF)/65535f+k*.381966f)*2*PI.toFloat()
        val far=if(of.size==1) stars[of[0]].r+17f else 9f
        x[k]=of.map { stars[it].x }.average().toFloat()+cos(turn)*far; y[k]=of.map { stars[it].y }.average().toFloat()+sin(turn)*far
    }
    repeat(90) {
        for(k in 0 until n) {
            for(i in stars.indices) {
                val s=stars[i]; val dx=x[k]-s.x; val dy=y[k]-s.y; val d=max(.01f,hypot(dx,dy)); val free=s.r+11f
                if(d<free) { x[k]+=dx/d*(free-d); y[k]+=dy/d*(free-d) }
                // Out of the name on the shortest way that does not lead out of the picture.
                val half=names[i]/2+11f; val top=s.y+s.r; val low=top+LABEL+8f
                if(abs(x[k]-s.x)<half && y[k]>top && y[k]<low) {
                    val left=s.x-half-.5f; val right=s.x+half+.5f
                    val ways=listOf(left to (if(left>=12f) x[k]-left else 9e3f),right to (if(right<=width-12f) right-x[k] else 9e3f)).minBy { it.second }
                    if(low<=height-8f && low-y[k]<ways.second || ways.second>=9e3f) y[k]=low+.5f else x[k]=ways.first
                }
            }
            for(j in k+1 until n) { val dx=x[j]-x[k]; val dy=y[j]-y[k]; val d=max(.01f,hypot(dx,dy)); if(d<13f) { val m=(13f-d)/2/d; x[k]-=dx*m; y[k]-=dy*m; x[j]+=dx*m; y[j]+=dy*m } }
            x[k]=x[k].coerceIn(12f,width-12f); y[k]=y[k].coerceIn(8f,height-8f)
        }
    }
    return List(n) { Spark(found[it].first.day,found[it].first.id,x[it],y[it],found[it].second) }
}

/** The way from a light to a dream bends a little, always to the same side, so two ways never lie on one another. */
private fun bend(a: Offset,b: Offset,k: Int): Offset { val d=b-a; val side=if(k%2==0) .16f else -.16f; return (a+b)/2f+Offset(-d.y,d.x)*side }

/**
 * The sky. The big lights are what returns, the small stars are the dreams themselves, and smoke with sand in it
 * drifts from every light to the dreams it appeared in. A touch on a light or a star brings forward what belongs to it.
 * It comes in one thing after the other, so the picture explains itself: first the lights, then the dreams between them,
 * then smoke wells up at every light, grows thicker and finds the dreams. [settled] it simply stands there.
 */
@Composable internal fun Sky(dreams: List<Note>,again: List<Motif>,picked: String,modifier: Modifier,settled: Boolean,pick: (String)->Unit) {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current
    val ambient=LocalAmbient.current
    val measure=rememberTextMeasurer()
    val mist=rememberCoarse()
    val rise=remember { Animatable(if(settled) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f,tween(if(look.calm) 200 else 3600,easing=LinearEasing)) }
    fun part(from: Float,long: Float)=if(look.calm) rise.value else easeOut.transform(((rise.value-from)/long).coerceIn(0f,1f))
    fun up(i: Int)=part(i*.026f,.16f)
    /** How far the smoke of a light has come. It starts at the largest one. */
    fun smoke(i: Int)=if(look.calm) rise.value else smooth(.34f+.026f*i,.82f+.026f*i,rise.value)
    BoxWithConstraints(modifier.semantics { contentDescription=tr("Was wiederkehrt") }) {
        val density=androidx.compose.ui.platform.LocalDensity.current
        val style=Type.small(620)
        val names=remember(again,density) { again.map { with(density) { measure.measure("${it.word} ${it.dreams.size}",style,maxLines=1).size.width.toDp().value }.coerceAtMost(124f) } }
        val stars=remember(again,names,maxWidth,maxHeight) { skies.of(again,names,maxWidth,maxHeight) { constellation(again,names,maxWidth.value,maxHeight.value) } }
        val small=remember(dreams,again,stars) { nightsBetween.of(dreams,again,stars) { sparks(dreams,again,stars,names,maxWidth.value,maxHeight.value) } }
        val at=again.indexOfFirst { it.word==picked }.let { if(it<stars.size) it else -1 }; val star=small.indexOfFirst { it.day==picked }
        // What belongs to the choice. Without one everything does.
        fun lightMeant(i: Int)=when { at>=0 -> i==at || small.any { at in it.of && i in it.of }; star>=0 -> i in small[star].of; else -> true }
        fun starMeant(k: Int)=when { at>=0 -> at in small[k].of; star>=0 -> k==star; else -> true }
        val lights=List(stars.size) { i -> animateFloatAsState(if(lightMeant(i)) 1f else 0f,look.of(Springs.day),label="light") }
        val grown=List(stars.size) { i -> animateFloatAsState(if(at==i) 1f else 0f,look.of(Springs.switch),label="grown") }
        val shine=List(small.size) { k -> animateFloatAsState(if(starMeant(k)) 1f else 0f,look.of(Springs.day),label="shine") }
        val chosen by animateFloatAsState(if(at>=0 || star>=0) 1f else 0f,look.of(Springs.day),label="chosen")
        val time={ if(look.flow) ambient?.time ?: 0f else 0f }
        val now by rememberUpdatedState(picked); val choose by rememberUpdatedState(pick)
        Canvas(Modifier.fillMaxSize().pointerInput(small) {
            // A star is small, so the finger only has to come near. The same dreams stand in the list below.
            detectTapGestures { p -> val u=this.density; val k=small.indices.minByOrNull { (Offset(small[it].x,small[it].y)*u-p).getDistance() }
                if(k!=null && (Offset(small[k].x,small[k].y)*u-p).getDistance()<22*u) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose(if(now==small[k].day) "" else small[k].day) } else if(now.isNotEmpty()) choose("") }
        }) {
            val u=density.density; val t=time()
            val c=stars.mapIndexed { i,s -> Offset(s.x,s.y)*u+sway(i,t,u) }
            // Smoke leaves a light in its colour and reaches the dream in the colours of whatever else was in it.
            val trails=buildList { small.forEachIndexed { k,d ->
                val to=Offset(d.x,d.y)*u+sway(k+9,t,u*.7f)
                d.of.forEachIndexed { n,i ->
                    val whole=to-c[i]; val long=whole.getDistance(); if(long<1f) return@forEachIndexed
                    val from=c[i]+whole*((stars[i].r*.86f)*u/long).coerceAtMost(.9f); val other=d.of[(n+1)%d.of.size]
                    val meant=shine[k].value*(if(star>=0 || at<0) 1f else mix(1f,if(i==at) 1f else .62f,chosen))
                    add(Trail(from,bend(from,to,k+i),to,labsOf(again[i].palette),labsOf(again[other].palette),mix(.07f,mix(.80f,1.15f,chosen),meant),smoke(i)))
                }
            } }
            nebula(mist,stars.mapIndexed { i,s -> Orb(c[i],s.r*u*(1f+.13f*grown[i].value),labsOf(again[i].palette),up(i),lights[i].value,names[i]/2*u) },trails,t,look.grain,if(look.calm) rise.value else smooth(.34f,.90f,rise.value))
            small.forEachIndexed { k,d ->
                val p=Offset(d.x,d.y)*u+sway(k+9,t,u*.7f); val on=part(.16f+.18f*k/small.size,.10f); if(on<=.01f) return@forEachIndexed
                val twinkle=if(look.calm) 1f else .86f+.14f*sin(t*1.3f+k*2.1f)
                // Where the smoke arrives, the dream lights up for a moment.
                val met=d.of.maxOf { smoke(it) }; val flash=if(look.calm) 0f else sin(PI.toFloat()*smooth(.55f,1f,met))
                val a=(mix(.28f,1f,shine[k].value)*on*twinkle*mix(.62f,1f,smooth(.4f,.8f,met))).coerceIn(0f,1f); val r=(1f+.55f*flash)*(if(k==star) 3.4f else 2.1f+.35f*min(d.of.size,3))*u*on
                val halo=r*4.6f; drawCircle(Brush.radialGradient(listOf(Ink.copy(alpha=.34f*a),Color.Transparent),p,halo),halo,p)
                drawCircle(Ink.copy(alpha=a),r,p); if(k==star) drawCircle(Ink,8.5f*u,p,style=Stroke(1.5f*u))
            }
            grown.forEachIndexed { i,g -> if(g.value>.01f) drawCircle(Ink.copy(alpha=g.value.coerceIn(0f,1f)),stars[i].r*u*(1f+.13f*g.value)+4f*u,c[i],style=Stroke(1.6f*u)) }
        }
        stars.forEachIndexed { i,s -> val m=again[i]; key(m.word) {
            val touch=remember { MutableInteractionSource() }; val press=pressure(touch); val on=at==i
            val wide=max(max(2*s.r,names[i])+12,48f).dp; val high=max(2*s.r+LABEL,48f).dp
            Box(Modifier.offset((s.x-wide.value/2).dp,(s.y-s.r).dp).size(wide,high).graphicsLayer {
                val o=sway(i,time(),density.density); translationX=o.x; translationY=o.y
                alpha=up(i)*mix(.55f,1f,lights[i].value); val k=if(look.calm) 1f else 1f-.05f*press.value; scaleX=k; scaleY=k
            }.selectable(on,touch,null,role=Role.Button) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); pick(if(on) "" else m.word) }
                .clearAndSetSemantics { contentDescription=tr("%s, in %s Träumen",m.word,m.dreams.size); selected=on; role=Role.Button; onClick { pick(if(on) "" else m.word); true } },
                contentAlignment=Alignment.TopCenter) {
                Row(Modifier.padding(top=(2*s.r+5).dp).wrapContentWidth(unbounded=true).widthIn(max=132.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(m.word,Modifier.weight(1f,false),color=Ink,style=style,maxLines=1,overflow=TextOverflow.Ellipsis); Text("${m.dreams.size}",color=OnLight,style=Type.small(550),maxLines=1)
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

/** Thirty nights side by side, as northern lights. A curtain is as tall as the dream was long and has the colours of its mood. */
@Composable private fun Horizon(dreams: List<Note>,personal: Personal,date: LocalDate,picked: String,modifier: Modifier,settled: Boolean,pick: (String)->Unit) {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current; val ambient=LocalAmbient.current
    val nights=remember(dreams,date) { fullness(dreams,date) }
    val mist=rememberCoarse()
    val rise=remember { Animatable(if(settled) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f,tween(if(look.calm) 200 else 1200,easing=LinearEasing)) }
    val now by rememberUpdatedState(picked); val choose by rememberUpdatedState(pick)
    Column(modifier) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val step=maxWidth/NIGHTS; val high=maxHeight-10.dp; val bar=min(step*.72f,14.dp)
            val kept=remember(nights) { nights.indices.filter { nights[it]!=null } }
            val lights=kept.map { i -> animateFloatAsState(if(picked.isEmpty() || picked==nights[i]!!.first.day) 1f else 0f,look.of(Springs.day),label="lit") }
            fun up(i: Int)=if(look.calm) rise.value else easeOut.transform(((rise.value-i*.014f)/.55f).coerceIn(0f,1f))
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
                    aurora(mist,kept.mapIndexed { k,i -> val (note,full)=nights[i]!!; Curtain((i+.5f)*unit/density,max(18f,high.value*full)*mix(.3f,1f,up(i)),labsOf(personal.colorOf(note)),up(i),lights[k].value) },if(look.flow) ambient?.time ?: 0f else 0f,look.grain)
                    drawLine(Brush.horizontalGradient(listOf(Color.Transparent,Ink.copy(alpha=.34f),Ink.copy(alpha=.34f),Color.Transparent)),Offset(0f,size.height),Offset(size.width,size.height),density)
                    nights.forEachIndexed { i,n -> if(n==null) drawCircle(Quiet.copy(alpha=.75f*rise.value),1.7f*density,Offset((i+.5f)*unit,size.height)) }
                }
                nights.forEachIndexed { i,n -> if(n!=null) key(n.first.day) {
                    val on=picked==n.first.day
                    val tall=max(bar,high*n.second)
                    val ring by animateFloatAsState(if(on) 1f else 0f,look.of(Springs.switch),label="ring")
                    Box(Modifier.align(Alignment.BottomStart).offset(x=step*i+(step-bar)/2).size(bar,tall).clearAndSetSemantics { contentDescription=nightOf(n.first)+(if(n.first.mood.isBlank()) "" else ", "+personal.nameOf(n.first.mood).lowercase(Tongue.locale)); selected=on; role=Role.Button; onClick { pick(if(on) "" else n.first.day); true } }) {
                        // A star at the foot says where the finger is, whatever the light does.
                        Canvas(Modifier.fillMaxSize()) { val at=Offset(size.width/2,size.height); drawCircle(Ink,(2.2f+1.6f*ring)*density,at); if(ring>.01f) drawCircle(Ink.copy(alpha=ring.coerceIn(0f,1f)),8f*density*ring,at,style=Stroke(1.5f*density)) }
                    }
                } }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=14.dp),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(date.minusDays(NIGHTS-1L).formatDe("d. MMM"),color=Muted,style=Type.small(),maxLines=1)
            val n=nights.count { it!=null }
            Text(if(n==1) tr("1 Traum in 30 Nächten") else tr("%s Träume in 30 Nächten",n),Modifier.weight(1f).padding(horizontal=8.dp),color=Ink,style=Type.small(620),maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            Text(tr("Heute"),color=Muted,style=Type.small(),maxLines=1)
        }
    }
}
