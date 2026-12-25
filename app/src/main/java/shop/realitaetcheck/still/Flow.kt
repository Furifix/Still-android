package shop.realitaetcheck.still

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.icu.text.BreakIterator
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlin.math.*

// Text setting in two steps, following the idea of Pretext by Cheng Lou:
// prepare() measures every piece of a text once, flow() afterwards only adds numbers.
// That is cheap enough to set a text anew in every frame while it grows, shrinks or is being spoken.

/** Widths are stored for a font size of 1 and scale with the size. */
internal class Prepared(val pieces: Array<String>,val widths: FloatArray,val gaps: FloatArray,val hard: BooleanArray,val ascent: Float,val descent: Float) {
    val widest=widths.maxOrNull() ?: 0f
}
internal class Lines(val x: FloatArray,val line: IntArray,val tops: FloatArray,val count: Int,val height: Float,val leading: Float)

private const val MEASURE = 100f
internal fun prepare(text: String,paint: Paint,limit: Float=Float.MAX_VALUE): Prepared {
    paint.textSize=MEASURE
    val pieces=ArrayList<String>(); val widths=ArrayList<Float>(); val gaps=ArrayList<Float>(); val hard=ArrayList<Boolean>()
    val breaks=BreakIterator.getLineInstance(German)
    breaks.setText(text)
    var from=breaks.first(); var to=breaks.next()
    while(to!=BreakIterator.DONE) {
        val raw=text.substring(from,to)
        var word=raw.trimEnd()
        val ends=raw.count { it=='\n' }
        val space=raw.drop(word.length).filter { it!='\n' }
        var width=paint.measureText(word)/MEASURE
        while(width>limit && word.length>1) {
            val fit=paint.breakText(word,true,limit*MEASURE,null).coerceIn(1,word.length-1)
            pieces+=word.take(fit); widths+=paint.measureText(word.take(fit))/MEASURE; gaps+=0f; hard+=false
            word=word.drop(fit); width=paint.measureText(word)/MEASURE
        }
        pieces+=word; widths+=width; gaps+=paint.measureText(space)/MEASURE; hard+=ends>0
        // An empty line between paragraphs is a piece of its own.
        repeat(ends-1) { pieces+=""; widths+=0f; gaps+=0f; hard+=true }
        from=to; to=breaks.next()
    }
    val metrics=paint.fontMetrics
    return Prepared(pieces.toTypedArray(),widths.toFloatArray(),gaps.toFloatArray(),hard.toBooleanArray(),-metrics.ascent/MEASURE,metrics.descent/MEASURE)
}

/** Pure arithmetic, no text is touched any more. */
internal fun flow(widths: FloatArray,gaps: FloatArray,hard: BooleanArray,size: Float,leading: Float,width: Float): Lines {
    val n=widths.size
    val x=FloatArray(n); val line=IntArray(n); val tops=ArrayList<Float>()
    var i=0
    while(i<n) {
        var at=0f; val start=i
        while(i<n) {
            val w=widths[i]*size
            if(i>start && at+w>width+.5f) break
            x[i]=at; line[i]=tops.size
            at+=w+gaps[i]*size
            i++
            if(hard[i-1]) break
        }
        tops+=tops.size*leading
    }
    return Lines(x,line,tops.toFloatArray(),tops.size,tops.size*leading,leading)
}
internal fun flow(p: Prepared,size: Float,leading: Float,width: Float)=flow(p.widths,p.gaps,p.hard,size,leading,width)

/** One finished setting of a text at one size. */
internal class Pose(val size: Float,val lines: Lines,val space: Float) { val height get()=lines.height+space }

/** The largest size that fits, then the narrowest measure with the same number of lines, so no word is left alone. */
internal fun headline(p: Prepared,width: Float,height: Float,most: Float,least: Float,leading: (Float)->Float,space: Float=0f,rows: Int=3): Pose {
    fun fits(size: Float): Boolean { if(p.widest*size>width) return false; val f=flow(p,size,leading(size),width); return f.height<=height && (f.count<=rows || f.count==rows+1 && size<most*.72f || size<most*.55f) }
    var size=most
    if(!fits(size)) {
        var low=least; var high=most
        repeat(12) { val mid=(low+high)/2; if(fits(mid)) low=mid else high=mid }
        size=min(low,if(p.widest>0f) width/p.widest else low)
    }
    val lead=leading(size)
    val count=flow(p,size,lead,width).count
    var low=p.widest*size; var high=width
    repeat(12) { val mid=(low+high)/2; if(flow(p,size,lead,mid).count<=count) high=mid else low=mid }
    return Pose(size,flow(p,size,lead,high+.5f),space)
}

internal fun mix(a: Float,b: Float,t: Float)=a+(b-a)*t

/** A setting and where it stands on the screen. */
internal class Placed(val pose: Pose,val x: Float,val y: Float)

/**
 * Between settings every word travels on its own straight way and nothing is ever measured again.
 * [t] leads from [a] to the target, the target itself lies between [b] and [c] at [r].
 */
internal fun DrawScope.drawPoses(p: Prepared,paint: Paint,a: Placed,b: Placed,c: Placed,t: Float,r: Float,color: Color,rise: Float=1f,alpha: (Float)->Float={1f}) {
    val size=mix(a.pose.size,mix(b.pose.size,c.pose.size,r),t)
    val canvas=drawContext.canvas.nativeCanvas
    paint.textSize=size
    val n=p.pieces.size
    fun base(q: Placed,i: Int)=q.y+q.pose.lines.tops[q.pose.lines.line[i]]+(q.pose.lines.leading-(p.ascent+p.descent)*q.pose.size)/2+p.ascent*q.pose.size
    fun own(v: Float,i: Int): Float { val lag=.22f*i/n; return if(v<=0f || v>=1f) v else ((v-lag)/(1f-.22f)).coerceIn(0f,1f) }
    for(i in 0 until n) {
        if(p.pieces[i].isEmpty()) continue
        val ti=own(t,i); val ri=own(r,i); val up=own(rise,i)
        val x=mix(a.x+a.pose.lines.x[i],mix(b.x+b.pose.lines.x[i],c.x+c.pose.lines.x[i],ri),ti)
        val y=mix(base(a,i),mix(base(b,i),base(c,i),ri),ti)
        // A word that changes its line steps back on the way, so it passes behind the others.
        val la=a.pose.lines.line[i]; val lb=b.pose.lines.line[i]; val lc=c.pose.lines.line[i]
        val behind=1f-.72f*max(if(la!=lb) sin(PI.toFloat()*ti.coerceIn(0f,1f)) else 0f,if(lb!=lc) sin(PI.toFloat()*ri.coerceIn(0f,1f))*ti.coerceIn(0f,1f) else 0f)
        val seen=alpha(y-size*.7f).coerceIn(0f,1f)*up*color.alpha*behind
        if(seen<=.004f) continue
        paint.color=color.copy(alpha=seen).toArgb()
        canvas.drawText(p.pieces[i],x,y+(1f-up)*size*.35f,paint)
    }
}

private object Faces {
    var serif: Typeface?=null
    var sans: Typeface?=null
    fun serif(c: Context)=serif ?: load(c,R.font.newsreader,"'wght' 400, 'opsz' 44").also { serif=it }
    fun sans(c: Context)=sans ?: load(c,R.font.instrument_sans,"'wght' 450").also { sans=it }
    /** Variable axes need a real file on Android 10 and later, a resource typeface always comes in its default cut. */
    private fun load(c: Context,id: Int,axes: String): Typeface {
        val file=java.io.File(c.cacheDir,"face-${BuildConfig.VERSION_CODE}-$id.ttf")
        return runCatching {
            if(!file.exists() || file.length()==0L) {
                val part=java.io.File(c.cacheDir,"face-${BuildConfig.VERSION_CODE}-$id.part")
                c.resources.openRawResource(id).use { from -> part.outputStream().use { from.copyTo(it) } }
                part.renameTo(file)
            }
            Typeface.Builder(file).setFontVariationSettings(axes).build()
        }.getOrNull() ?: c.resources.getFont(id)
    }
}
@Composable internal fun rememberFlowPaint(serif: Boolean): Paint {
    val context=LocalContext.current
    return remember(context,serif) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
            typeface=if(serif) Faces.serif(context) else Faces.sans(context)
            letterSpacing=if(serif) -.018f else 0f
        }
    }
}
