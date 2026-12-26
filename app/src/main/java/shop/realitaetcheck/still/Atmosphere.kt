package shop.realitaetcheck.still

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.*
import kotlin.math.*

// Light: a mesh of seven soft points in Oklab, bent by two slow noise fields.
// Glass: a lens over the already drawn light. The backdrop is rasterised once per frame.

internal data class Palette(val name: String,val shadow: Long,val deep: Long,val mid: Long,val warm: Long,val light: Long,val ground: Long) {
    val colors get()=longArrayOf(shadow,deep,mid,warm,light,ground)
}
internal const val DEFAULT_PALETTE = 5
/** Indices 0 to 6 are stored in entries and preferences since 1.0. Only append. */
internal val palettes = listOf(
    Palette("Samtnacht",0xFF14040F,0xFF371034,0xFF741231,0xFFBF4550,0xFFF3A486,0xFF1D0715),
    Palette("Goldstunde",0xFF150D04,0xFF4A3310,0xFF8E5722,0xFFD98A3C,0xFFFFD08A,0xFF1C1206),
    Palette("Blaue Stunde",0xFF040818,0xFF16245C,0xFF3E3E8C,0xFF8F63A8,0xFFE8A6BC,0xFF070B1E),
    Palette("Abendrot",0xFF160405,0xFF5A1220,0xFFA62C28,0xFFE86A3A,0xFFFFB978,0xFF1C0609),
    Palette("Morgenwald",0xFF030E0B,0xFF0F3A30,0xFF2F6248,0xFF8E9A54,0xFFEBD79A,0xFF05130E),
    Palette("Nachmittagslicht",0xFF120D08,0xFF3E4226,0xFF8A5230,0xFFDC7C46,0xFFFFC48C,0xFF1A130B),
    Palette("Pflaumendämmerung",0xFF0C0618,0xFF33225C,0xFF7A3A78,0xFFD26A78,0xFFFFB59A,0xFF120A20),
    Palette("Morgen",0xFF0A0E1C,0xFF22345A,0xFF5A5C8C,0xFFC98A94,0xFFFFD9B8,0xFF0C1120),
    Palette("Tag",0xFF0A1216,0xFF24505A,0xFF5F8A84,0xFFD9B27A,0xFFFFE9BE,0xFF0C1618),
    Palette("Warmes Apricot",0xFF170A10,0xFF5A2A48,0xFFB5546A,0xFFEE8F68,0xFFFFC79B,0xFF1A0C12),
    Palette("Dunkles Blau",0xFF05070F,0xFF141C3A,0xFF2A2F5C,0xFF4E4F80,0xFF8C88B0,0xFF070A16),
    Palette("Glut",0xFF14030C,0xFF4A0C3A,0xFF9A1440,0xFFE0452E,0xFFFFA24F,0xFF1C0510),
    Palette("Grünes Licht",0xFF03110F,0xFF0C4038,0xFF2C7A62,0xFFA9B050,0xFFFFE48A,0xFF061613)
)
internal const val CLASSIC_PALETTES = 7
internal const val MORNING=7
internal const val NOON=8
internal const val EVENING=3
internal const val NIGHT=0

/** Six Oklab colours, flattened. */
@Immutable internal class Labs(val v: FloatArray) {
    override fun equals(other: Any?)=other is Labs && other.v.contentEquals(v)
    override fun hashCode()=v.contentHashCode()
    /** Its third colour, neither shadow nor glow. */
    fun glow(): Color = Color(v[6],v[7],v[8],1f,androidx.compose.ui.graphics.colorspace.ColorSpaces.Oklab).convert(androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb)
}
internal fun toLab(argb: Long): FloatArray {
    fun ch(s: Int)=(((argb shr s) and 0xFF)/255f).pow(2.2f)
    val r=ch(16); val g=ch(8); val b=ch(0)
    val l=(.4122f*r+.5363f*g+.0514f*b).pow(1/3f)
    val m=(.2119f*r+.6807f*g+.1074f*b).pow(1/3f)
    val s=(.0883f*r+.2817f*g+.6299f*b).pow(1/3f)
    return floatArrayOf(.2105f*l+.7936f*m-.0041f*s,1.978f*l-2.4286f*m+.4506f*s,.0259f*l+.7828f*m-.8087f*s)
}
private val labTable by lazy { palettes.map { p -> Labs(p.colors.flatMap { toLab(it).toList() }.toFloatArray()) } }
internal fun labsOf(palette: Int)=if(isCaught(palette)) caughtLabs(palette) else labTable[palette.coerceIn(palettes.indices)]
internal fun mixLabs(a: Labs,b: Labs,t: Float): Labs = when {
    t<=0f || a===b -> a
    t>=1f -> b
    else -> Labs(FloatArray(18) { a.v[it]+(b.v[it]-a.v[it])*t })
}

internal data class DayLight(val from: Int,val to: Int,val mix: Float) { fun labs()=mixLabs(labsOf(from),labsOf(to),mix) }
/** Morning from 5, day from 10, evening from 17, night from 21. Each change takes the hour around it. */
internal fun lightAt(minute: Int): DayLight {
    val turns=listOf(300 to MORNING,600 to NOON,1020 to EVENING,1260 to NIGHT)
    var current=NIGHT
    for((at,next) in turns) {
        if(minute<at-30) return DayLight(current,current,0f)
        if(minute<at+30) return DayLight(current,next,(minute-at+30)/60f)
        current=next
    }
    return DayLight(current,current,0f)
}

/** Everything one patch of light needs. Lengths in px. */
@Immutable internal data class Beam(
    val labs: Labs,val seed: Float,val level: Float=1f,val sink: Float=0f,val quiet: Float=1f,
    val voice: Float=0f,val time: Float=0f,val grain: Float=.23f,
    /** 0 is a full stage, 1 the crop used for days and moods. */
    val crop: Float=0f,
    /** Keeps the middle dark enough for a number. */
    val center: Float=0f,
    val top: Float=0f,val bottom: Float=0f,
    val bed: Rect=Rect.Zero,val contrast: Boolean=false
)

/** The points wander on slow paths of their own, so the whole field keeps drifting. At 0 it stands as composed. */
private fun points(seed: Float,time: Float=0f): FloatArray {
    val a=seed*6.2831f
    val jx=cos(a)*.09f; val jy=sin(a)*.09f
    val kx=cos(a*2.3f+1f)*.08f; val ky=sin(a*2.3f+1f)*.08f
    val p=floatArrayOf(
        .16f+kx,.10f+ky,3.4f,0f, .95f-jx,.06f-jy,5.2f,0f, .10f+jx,.50f+jy,5.0f,0f, .52f-kx,.52f-ky,5.4f,0f,
        .88f+jx*.8f,.60f+jy*.8f,7.5f,0f, .70f+kx,.80f+ky,9.5f,0f, .10f-jx,.93f-jy,5.6f,0f)
    if(time!=0f) for(i in 0..6) {
        val turn=if(i%2==0) 1f else -1f
        val x=turn*sin(time*(.34f+.041f*i)); val y=sin(time*(.43f-.029f*i)*turn)
        // The bright ones mostly sink and drift outwards. The upper left belongs to the question.
        val bright=i>=2
        p[i*4]+=(if(bright && x<0f) .06f else .15f)*x; p[i*4+1]+=(if(bright && y<0f) .03f else .13f)*y
    }
    return p
}
private val pointColor=intArrayOf(0,1,1,2,3,4,5)
private fun pointLabs(l: Labs)=FloatArray(21) { l.v[pointColor[it/3]*3+it%3] }

internal const val LIGHT_SHADER = """
uniform float2 org;
uniform float2 ext;
uniform float2 radius;
uniform float density;
uniform float T;
uniform float seed;
uniform float level;
uniform float sink;
uniform float quiet;
uniform float voice;
uniform float grain;
uniform float crop;
uniform float center;
uniform float cap;
uniform float day;
uniform float3 paper;
uniform float4 bed;
uniform float4 pts[7];
uniform float3 lab[7];

float h1(float2 p) { return fract(52.9829189*fract(dot(p,float2(.06711056,.00583715)))); }
float h2(float2 p) { float3 q = fract(float3(p.x,p.y,p.x)*.1031); q += dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }
float vn(float2 p) {
    float2 i = floor(p); float2 f = fract(p);
    f = f*f*f*(f*(f*6.0-15.0)+10.0);
    return mix(mix(h2(i),h2(i+float2(1,0)),f.x),mix(h2(i+float2(0,1)),h2(i+float2(1,1)),f.x),f.y);
}
float3 toRgb(float3 L) {
    float l = L.x+.3963*L.y+.2158*L.z; float m = L.x-.1056*L.y-.0639*L.z; float s = L.x-.0895*L.y-1.2915*L.z;
    l = l*l*l; m = m*m*m; s = s*s*s;
    float3 c = float3(4.0767*l-3.3077*m+.2310*s,-1.2684*l+2.6098*m-.3413*s,-.0042*l-.7034*m+1.7076*s);
    return pow(clamp(c,0.0,1.0),float3(.4545));
}
float3 expo(float3 c,float limit,float k) {
    float l = dot(pow(c,float3(2.2)),float3(.2126,.7152,.0722));
    float t = l < limit*.6 ? l : limit*.6+limit*.4*(1.0-exp(-(l-limit*.6)/(limit*.4)));
    return mix(c,c*pow(t/max(l,.0001),.4545),k);
}
float3 sky(float2 p) {
    float wide = smoothstep(.85,1.4,ext.x/ext.y);
    float2 q = p;
    float2 w1 = float2(vn(q*float2(1.7,2.3)+float2(seed*17.0,T*.11)),vn(q*float2(2.1,1.6)+float2(9.2-T*.09,seed*31.0)))-.5;
    q += w1*.42;
    float2 w2 = float2(vn(q*float2(3.1,3.9)+float2(4.0+T*.07,seed*11.0)),vn(q*float2(3.7,2.9)+float2(seed*7.0,T*.10)))-.5;
    q += w2*.16;
    float on = smoothstep(0.0,.12,sink);
    float vo = on*voice*(.050+.060*sin(p.x*4.1+T*1.9+w1.x*5.0)+.034*sin(p.x*9.3-T*2.7));
    q.y += vo*1.2-sink*.62;
    float3 acc = float3(0.0); float sum = 0.0;
    for (int i = 0; i < 7; i++) {
        float2 d = (q-pts[i].xy)*float2(1.0,1.18);
        d = float2(d.x+.28*d.y,d.y-.22*d.x);
        float g = pow(exp(-dot(d,d)*pts[i].z)+.0001,1.35);
        acc += lab[i]*g; sum += g;
    }
    float3 L = acc/sum; float k0 = L.x;
    float fold = vn(float2(q.x*2.2+q.y*3.1+seed*5.0,q.y*1.2-q.x*2.4))-.5;
    L.x *= 1.0+fold*.34;
    float column = (1.0-smoothstep(.12,1.02,length((p-float2(.24,.33))/float2(1.05-.25*wide,.46))))*quiet;
    L.x *= 1.0-column*.52;
    L.x *= mix(.42,1.0,smoothstep(-.02,.30,p.y))*level;
    float under = smoothstep(.80-.25*(1.0-sink),1.02,p.y+vo+w1.x*.12)*(1.0+voice*.10);
    L.x *= mix(1.0,under,on);
    L.yz *= pow(clamp(L.x/max(k0,.0001),0.0,1.0),.85);
    float3 c = toRgb(L);
    return c*smoothstep(.012,.06,dot(c,float3(.2126,.7152,.0722)));
}
// By day the same field is painted onto paper: what was dark is the paper itself, what glowed is its colour.
float3 onPaper(float3 c) {
    float3 v = pow(max(c,0.0),float3(2.2));
    float l = pow(dot(v,float3(.4122,.5363,.0514)),.3333); float m = pow(dot(v,float3(.2119,.6807,.1074)),.3333); float s = pow(dot(v,float3(.0883,.2817,.6299)),.3333);
    float3 L = float3(.2105*l+.7936*m-.0041*s,1.978*l-2.4286*m+.4506*s,.0259*l+.7828*m-.8087*s);
    float w = smoothstep(.10,.86,L.x);
    float3 p = toRgb(float3(mix(.968,.968-day,w),L.yz*mix(.55,.92,w)));
    return mix(paper,p,smoothstep(.02,.34,L.x));
}
half4 main(float2 xy) {
    float2 local = xy-org;
    float r = local.y < ext.y*.5 ? radius.x : radius.y;
    float2 b = abs(local-ext*.5)-ext*.5+r;
    float d = length(max(b,0.0))+min(max(b.x,b.y),0.0)-r;
    float mask = 1.0-smoothstep(-.6,.6,d);
    if (mask <= 0.0) return half4(0.0);
    float2 u = local/ext;
    float3 c = sky(mix(u,u*float2(.8,.72)+float2(.14,.24),crop));
    if (center > 0.0) c = expo(c,.104,center*(1.0-smoothstep(.20,.52,length((u-.5)*float2(1.0,.95)))));
    if (bed.z > 0.0) {
        float2 e = abs(xy-bed.xy-bed.zw*.5)-bed.zw*.5;
        c = expo(c,.125,1.0-smoothstep(0.0,64.0*density,length(max(e,0.0))));
    }
    c = expo(c,cap,1.0);
    if (day > 0.0) {
        c = onPaper(c);
        float2 at = floor(xy*2.0/density);
        c += ((h2(at)+h2(at+57.0)-1.0)*.5+(vn(xy*2.0/density/2.6+3.0)-.5)*.5)*grain*.16*(1.0-smoothstep(.80,.985,dot(c,float3(.3333))));
        return half4(half3(clamp(c,0.0,1.0)*mask),mask);
    }
    float l = dot(c,float3(.2126,.7152,.0722));
    float lift = smoothstep(.010,.12,l)*(1.0-.45*smoothstep(.35,.8,l));
    float2 cell = floor(xy*2.0/density);
    float g = (h2(cell)+h2(cell+57.0)-1.0)*.60+(vn(xy*2.0/density/2.6+3.0)-.5)*.55+(vn(xy/density/9.0)-.5)*.16;
    c += c*g*grain*lift+g*grain*.10*lift;
    c += (h1(xy+19.0)-.5)/255.0*smoothstep(0.0,.02,l);
    return half4(half3(clamp(c,0.0,1.0)*mask),mask);
}
"""

internal const val LENS_SHADER = """
uniform shader content;
uniform float2 size;
uniform float pad;
uniform float radius;
uniform float density;
uniform float tint;
uniform float press;
uniform float clear;
uniform float contrast;
uniform float day;

float sdr(float2 p) { float2 b = abs(p-size*.5)-size*.5+radius; return length(max(b,0.0))+min(max(b.x,b.y),0.0)-radius; }
float h1(float2 p) { return fract(52.9829189*fract(dot(p,float2(.06711056,.00583715)))); }
float h2(float2 p) { float3 q = fract(float3(p.x,p.y,p.x)*.1031); q += dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }
float vn(float2 p) {
    float2 i = floor(p); float2 f = fract(p); f = f*f*(3.0-2.0*f);
    return mix(mix(h2(i),h2(i+float2(1,0)),f.x),mix(h2(i+float2(0,1)),h2(i+float2(1,1)),f.x),f.y);
}
float3 expo(float3 c,float limit) {
    float l = dot(pow(c,float3(2.2)),float3(.2126,.7152,.0722));
    float t = l < limit*.6 ? l : limit*.6+limit*.4*(1.0-exp(-(l-limit*.6)/(limit*.4)));
    return c*pow(t/max(l,.0001),.4545);
}
half4 main(float2 xy) {
    float2 p = xy-pad;
    float d = sdr(p);
    float mask = 1.0-smoothstep(-.6,.6,d);
    if (mask <= 0.0) return half4(0.0);
    float2 n = normalize(float2(sdr(p+float2(.8,0))-sdr(p-float2(.8,0)),sdr(p+float2(0,.8))-sdr(p-float2(0,.8)))+.00001);
    float bezel = min(14.0*density,min(size.x,size.y)*.42);
    float t = clamp(1.0+d/bezel,0.0,1.0);
    float bend = 1.0-sqrt(max(0.0,1.0-t*t));
    // The edge bends what lies behind it, all colours alike, and the frost blurs it. The glass adds light and shade but no colour of its own.
    float2 warp = float2(vn(p/density*.034+3.0),vn(p/density*.034+17.0))-.5;
    float2 off = -n*bend*bezel*2.6*mix(.7,1.7,clear)+warp*mix(7.0,15.0,clear)*density*(1.0-t);
    float frost = mix(12.0,6.5,clear)*density*(1.0-.62*bend);
    float spin = h1(xy)*6.2832;
    float3 s = float3(0.0);
    for (int k = 0; k < 10; k++) {
        float at = (float(k)+.5)/10.0;
        float a = float(k)*2.39996+spin; float r = sqrt(at)*frost;
        s += float3(content.eval(xy+off+float2(cos(a),sin(a))*r).rgb);
    }
    s /= 10.0;
    // What lies behind at full brightness: every light on the glass wears this colour. Over black it is a plain grey.
    float3 own = (s+.05)/(max(s.r,max(s.g,s.b))+.05);
    float veil = vn(p/density*.021+float2(5.0,9.0));
    float ld = dot(n,normalize(float2(-.55,-.84)));
    float e = (d/density+.9)/.75; float hair = exp(-e*e);
    if (day > 0.5) {
        // Frosted by day: brighter than what lies behind it, with a white rim above and a darker one below.
        float mean = dot(s,float3(.3333));
        float3 f0 = mix(float3(mean),s,1.25);
        f0 = mix(f0,float3(1.0),mix(.62,.34,clear)-.16*tint+(veil-.5)*.14);
        f0 = mix(f0,f0*own*.95,tint*.55);
        f0 += float3(1.0)*hair*max(ld,0.0)*.55;
        float3 deep = own*own*.28;
        f0 = mix(f0,deep,hair*(.13+.22*max(-ld,0.0)+.35*contrast));
        f0 = mix(f0,deep,.05*pow(t,3.0)*max(-ld,0.0)+.05*press);
        return half4(half3(clamp(f0,0.0,1.0)*mask),mask);
    }
    float lum = dot(s,float3(.2126,.7152,.0722));
    // Bright light has to get darker for the words. Its colour gets deeper on the way, as in thick glass, or orange would turn to mud.
    float3 deep = pow(max(s,0.0),float3(1.0+.62*smoothstep(.06,.45,lum)));
    deep *= lum/max(dot(deep,float3(.2126,.7152,.0722)),.001);
    float3 smoke = deep*mix(.74,1.10,tint)*mix(.90,1.25,clear)+own*mix(.022,.105,tint)*(1.0-smoothstep(.04,.38,lum));
    smoke = expo(max(smoke,0.0),mix(.132,.075,contrast));
    smoke += own*(.016+.028*veil)*(1.0-.55*p.y/size.y)*(1.0-bend);
    float glow = pow(t,5.0);
    float sp = pow(max(ld,0.0),1.6)*.62+pow(max(-ld,0.0),2.6)*.36+.10+.30*contrast;
    float bright = .55+.9*clamp(lum*2.4+.12,0.0,1.0);
    smoke += mix(own,float3(1.0),.22)*hair*sp*.72*bright+own*glow*sp*.15*bright;
    float f = (d/density+4.0)/3.0; smoke *= 1.0-.18*exp(-f*f)*max(-ld,0.0);
    smoke += own*press*.045;
    smoke += (h1(xy)-.5)/255.0;
    return half4(half3(clamp(smoke,0.0,1.0)*mask),mask);
}
"""

private fun capOf(b: Beam)=if(b.contrast) .30f else 4f
/** How far the colour leaves the paper: a stage stays pale enough for text, a small window may be deeper. */
private fun dayOf(b: Beam)=if(!tone.bright) 0f else mix(.17f,.25f,b.crop)*(if(b.contrast) .75f else 1f)

@RequiresApi(33)
internal class BeamPainter {
    private val shader=RuntimeShader(LIGHT_SHADER)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var seed=Float.NaN
    private var time=Float.NaN
    private var labs: Labs?=null
    fun draw(scope: DrawScope,rect: Rect,b: Beam) {
        val s=shader
        s.setFloatUniform("org",rect.left,rect.top)
        s.setFloatUniform("ext",rect.width,rect.height)
        s.setFloatUniform("radius",max(b.top,.01f),max(b.bottom,.01f))
        s.setFloatUniform("density",scope.density)
        s.setFloatUniform("T",b.time)
        s.setFloatUniform("level",if(b.contrast) b.level*.86f else b.level)
        s.setFloatUniform("sink",b.sink)
        s.setFloatUniform("quiet",b.quiet)
        s.setFloatUniform("voice",b.voice)
        s.setFloatUniform("grain",b.grain)
        s.setFloatUniform("crop",b.crop)
        s.setFloatUniform("center",b.center)
        s.setFloatUniform("cap",capOf(b))
        s.setFloatUniform("day",dayOf(b))
        s.setFloatUniform("paper",Ground.red,Ground.green,Ground.blue)
        s.setFloatUniform("bed",floatArrayOf(b.bed.left,b.bed.top,b.bed.width,b.bed.height))
        if(seed!=b.seed) s.setFloatUniform("seed",b.seed)
        if(seed!=b.seed || time!=b.time) { s.setFloatUniform("pts",points(b.seed,b.time)); seed=b.seed; time=b.time }
        if(labs!=b.labs) { s.setFloatUniform("lab",pointLabs(b.labs)); labs=b.labs }
        paint.shader=s
        scope.drawContext.canvas.nativeCanvas.drawRect(rect.left-1,rect.top-1,rect.right+1,rect.bottom+1,paint)
    }
}

/** The same light on the CPU at a few thousand pixels. Android 10 to 12 scale it up, and tests measure it. */
internal object SoftLight {
    private fun fract(x: Float)=x-floor(x)
    private fun smooth(a: Float,b: Float,x: Float): Float { val t=((x-a)/(b-a)).coerceIn(0f,1f); return t*t*(3-2*t) }
        private fun hash(x: Float,y: Float): Float {
        var a=fract(x*.1031f); var b=fract(y*.1031f); var c=fract(x*.1031f)
        val d=a*(b+33.33f)+b*(c+33.33f)+c*(a+33.33f)
        a+=d; b+=d; c+=d
        return fract((a+b)*c)
    }
    private fun noise(x: Float,y: Float): Float {
        val ix=floor(x); val iy=floor(y); var fx=x-ix; var fy=y-iy
        fx=fx*fx*fx*(fx*(fx*6-15)+10); fy=fy*fy*fy*(fy*(fy*6-15)+10)
        return mix(mix(hash(ix,iy),hash(ix+1,iy),fx),mix(hash(ix,iy+1),hash(ix+1,iy+1),fx),fy)
    }
    private fun limit(c: FloatArray,cap: Float,k: Float) {
        if(k<=0f) return
        val l=.2126f*c[0].pow(2.2f)+.7152f*c[1].pow(2.2f)+.0722f*c[2].pow(2.2f)
        val t=if(l<cap*.6f) l else cap*.6f+cap*.4f*(1-exp(-(l-cap*.6f)/(cap*.4f)))
        val f=mix(1f,(t/max(l,1e-4f)).pow(1/2.2f),k)
        for(i in 0..2) c[i]*=f
    }
    /** One colour, x and y from 0 to 1. */
    fun at(x: Float,y: Float,aspect: Float,b: Beam,pts: FloatArray=points(b.seed,b.time),lab: FloatArray=pointLabs(b.labs)): FloatArray {
        val px=mix(x,x*.8f+.14f,b.crop); val py=mix(y,y*.72f+.24f,b.crop)
        val s=b.seed; val t=b.time
        val wx=noise(px*1.7f+s*17,py*2.3f+t*.11f)-.5f; val wy=noise(px*2.1f+9.2f-t*.09f,py*1.6f+s*31)-.5f
        var qx=px+wx*.42f; var qy=py+wy*.42f
        val vx=noise(qx*3.1f+4+t*.07f,qy*3.9f+s*11)-.5f; val vy=noise(qx*3.7f+s*7,qy*2.9f+t*.10f)-.5f
        qx+=vx*.16f; qy+=vy*.16f
        val on=smooth(0f,.12f,b.sink)
        val vo=on*b.voice*(.05f+.06f*sin(px*4.1f+t*1.9f+wx*5)+.034f*sin(px*9.3f-t*2.7f))
        qy+=vo*1.2f-b.sink*.62f
        var sum=0f; val acc=FloatArray(3)
        for(i in 0..6) {
            val ax=qx-pts[i*4]; val ay=(qy-pts[i*4+1])*1.18f
            val dx=ax+.28f*ay; val dy=ay-.22f*ax
            val g=(exp(-(dx*dx+dy*dy)*pts[i*4+2])+1e-4f).pow(1.35f)
            for(c in 0..2) acc[c]+=lab[i*3+c]*g
            sum+=g
        }
        var l=acc[0]/sum; val k0=l
        l*=1+(noise(qx*2.2f+qy*3.1f+s*5,qy*1.2f-qx*2.4f)-.5f)*.34f
        val wide=smooth(.85f,1.4f,aspect)
        l*=1-.52f*b.quiet*(1-smooth(.12f,1.02f,hypot((px-.24f)/(1.05f-.25f*wide),(py-.33f)/.46f)))
        l*=mix(.42f,1f,smooth(-.02f,.30f,py))*(if(b.contrast) b.level*.86f else b.level)
        l*=mix(1f,smooth(.80f-.25f*(1-b.sink),1.02f,py+vo+wx*.12f)*(1+b.voice*.1f),on)
        val chroma=(l/max(k0,1e-4f)).coerceIn(0f,1f).pow(.85f)
        val a=acc[1]/sum*chroma; val bb=acc[2]/sum*chroma
        val ll=(l+.3963f*a+.2158f*bb).pow(3); val mm=(l-.1056f*a-.0639f*bb).pow(3); val ss=(l-.0895f*a-1.2915f*bb).pow(3)
        val c=floatArrayOf(4.0767f*ll-3.3077f*mm+.2310f*ss,-1.2684f*ll+2.6098f*mm-.3413f*ss,-.0042f*ll-.7034f*mm+1.7076f*ss)
        for(i in 0..2) c[i]=c[i].coerceIn(0f,1f).pow(1/2.2f)
        val lum=.2126f*c[0]+.7152f*c[1]+.0722f*c[2]; val keep=smooth(.012f,.06f,lum)
        for(i in 0..2) c[i]*=keep
        if(b.center>0f) limit(c,.104f,b.center*(1-smooth(.20f,.52f,hypot(x-.5f,(y-.5f)*.95f))))
        limit(c,capOf(b),1f)
        val day=dayOf(b)
        if(day>0f) return onPaper(c,day)
        return c
    }
    private fun onPaper(c: FloatArray,day: Float): FloatArray {
        val r=c[0].coerceAtLeast(0f).pow(2.2f); val g=c[1].coerceAtLeast(0f).pow(2.2f); val b=c[2].coerceAtLeast(0f).pow(2.2f)
        val l=(.4122f*r+.5363f*g+.0514f*b).pow(1/3f); val m=(.2119f*r+.6807f*g+.1074f*b).pow(1/3f); val s=(.0883f*r+.2817f*g+.6299f*b).pow(1/3f)
        val light=.2105f*l+.7936f*m-.0041f*s; val w=smooth(.10f,.86f,light); val k=mix(.55f,.92f,w)
        val aa=(1.978f*l-2.4286f*m+.4506f*s)*k; val bb=(.0259f*l+.7828f*m-.8087f*s)*k; val ll=mix(.968f,.968f-day,w)
        val x=(ll+.3963f*aa+.2158f*bb).pow(3); val y=(ll-.1056f*aa-.0639f*bb).pow(3); val z=(ll-.0895f*aa-1.2915f*bb).pow(3)
        val p=floatArrayOf(4.0767f*x-3.3077f*y+.2310f*z,-1.2684f*x+2.6098f*y-.3413f*z,-.0042f*x-.7034f*y+1.7076f*z)
        val on=smooth(.02f,.34f,light); val paper=floatArrayOf(Ground.red,Ground.green,Ground.blue)
        for(i in 0..2) p[i]=mix(paper[i],p[i].coerceIn(0f,1f).pow(1/2.2f),on)
        return p
    }
    fun bitmap(w: Int,h: Int,aspect: Float,b: Beam): Bitmap {
        val pts=points(b.seed,b.time); val lab=pointLabs(b.labs); val out=IntArray(w*h)
        for(y in 0 until h) for(x in 0 until w) {
            val c=at((x+.5f)/w,(y+.5f)/h,aspect,b,pts,lab)
            out[y*w+x]=android.graphics.Color.rgb((c[0]*255+.5f).toInt(),(c[1]*255+.5f).toInt(),(c[2]*255+.5f).toInt())
        }
        return Bitmap.createBitmap(out,w,h,Bitmap.Config.ARGB_8888)
    }
    private val noiseTile by lazy {
        val random=java.util.Random(7); val n=192
        Bitmap.createBitmap(IntArray(n*n) {
            val v=random.nextGaussian().toFloat()*.5f
            val a=(abs(v)*46).toInt().coerceIn(0,90)
            android.graphics.Color.argb(a,if(v>0) 255 else 0,if(v>0) 244 else 0,if(v>0) 238 else 0)
        },n,n,Bitmap.Config.ARGB_8888)
    }
    fun draw(scope: DrawScope,rect: Rect,b: Beam,cache: Array<Any?>) = with(scope) {
        if(rect.width<1f || rect.height<1f) return@with
        // Eight small pictures a second, stretched and smoothed, are enough to see it drift.
        val still=b.copy(time=floor(b.time*8)/8,top=0f,bottom=0f,bed=Rect.Zero,grain=0f)
        val aspect=rect.width/rect.height
        if(cache[0]!=still || cache[1]!=(aspect*20).roundToInt() || cache[3]!=tone.bright) {
            val small=max(rect.width,rect.height)<220*density
            val w=if(small) 22 else if(b.time>0f) 34 else 46
            cache[2]=bitmap(w,(w/aspect).roundToInt().coerceIn(12,110),aspect,still)
            cache[0]=still; cache[1]=(aspect*20).roundToInt(); cache[3]=tone.bright
        }
        val path=Path().apply { addRoundRect(RoundRect(rect,CornerRadius(b.top),CornerRadius(b.top),CornerRadius(b.bottom),CornerRadius(b.bottom))) }
        clipPath(path) {
            val canvas=drawContext.canvas.nativeCanvas
            val target=android.graphics.RectF(rect.left,rect.top,rect.right,rect.bottom)
            canvas.drawBitmap(cache[2] as Bitmap,null,target,Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG))
            if(b.grain>0f && b.sink<=0f && !tone.bright) canvas.drawRect(target,Paint().apply {
                shader=android.graphics.BitmapShader(noiseTile,android.graphics.Shader.TileMode.REPEAT,android.graphics.Shader.TileMode.REPEAT)
                alpha=(b.grain/.4f*255).toInt().coerceIn(0,255)
            })
            if(b.bed.width>0f) canvas.drawRect(b.bed.left,b.bed.top,b.bed.right,b.bed.bottom,Paint().apply {
                color=if(tone.bright) android.graphics.Color.argb(120,251,246,241) else android.graphics.Color.argb(150,0,0,0); maskFilter=android.graphics.BlurMaskFilter(30*density,android.graphics.BlurMaskFilter.Blur.NORMAL)
            })
        }
    }
}

/** How many pixels a dp gets where there is nothing but soft light or smoke. A dense screen has twice as many, and nobody could tell. */
internal const val FINE=1.5f
/** A picture painted with fewer pixels and kept until something in it changes. Scrolling only moves it. */
internal class Coarse(val layer: GraphicsLayer) { var key: Any?=null }
@Composable internal fun rememberCoarse(): Coarse {
    val layer=rememberGraphicsLayer()
    return remember(layer) { layer.compositingStrategy=androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen; Coarse(layer) }
}
/** [paint] gets the measure everything has to shrink by. It starts at the corner of [area]. Without a [key] it is painted anew each time. */
internal fun DrawScope.coarse(into: Coarse,area: Rect,key: Any?,paint: DrawScope.(Float)->Unit) {
    val k=min(1f,FINE/density); val size=IntSize(ceil(area.width*k).toInt().coerceAtLeast(1),ceil(area.height*k).toInt().coerceAtLeast(1))
    val now=if(key==null) null else listOf(key,size,k,tone.bright)
    if(now==null || now!=into.key) { into.layer.record(Density(density*k),layoutDirection,size) { paint(k) }; into.key=now }
    withTransform({ translate(area.left,area.top); scale(1/k,1/k,Offset.Zero) }) { drawLayer(into.layer) }
}
@RequiresApi(33)
private fun DrawScope.wide(into: Coarse,rect: Rect,b: Beam,p: BeamPainter) {
    val soft=b.copy(top=0f,bottom=0f,bed=Rect.Zero)
    fun put() = coarse(into,rect,soft to b.bed.translate(-rect.left,-rect.top)) { k ->
        val bed=if(b.bed.width<=0f) Rect.Zero else b.bed.translate(-rect.left,-rect.top).let { Rect(it.left*k,it.top*k,it.right*k,it.bottom*k) }
        p.draw(this,Rect(0f,0f,rect.width*k,rect.height*k),soft.copy(bed=bed))
    }
    // The round corners stay as sharp as the screen.
    if(b.top<=0f && b.bottom<=0f) clipRect(rect.left,rect.top,rect.right,rect.bottom) { put() }
    else clipPath(Path().apply { addRoundRect(RoundRect(rect,CornerRadius(b.top),CornerRadius(b.top),CornerRadius(b.bottom),CornerRadius(b.bottom))) }) { put() }
}

/** One compiled program for all patches. Every draw call keeps its own copy of the uniforms. */
private val painter: Any? by lazy {
    if(Build.VERSION.SDK_INT>=33) runCatching { BeamPainter() }.onFailure { android.util.Log.w("StillOptics","AGSL light unavailable",it) }.getOrNull() else null
}
@Composable internal fun rememberLight(): DrawScope.(Rect,Beam)->Unit {
    val cache=remember { arrayOfNulls<Any>(4) }
    val coarse=rememberCoarse()
    return remember { { rect: Rect,beam: Beam ->
        if(beam.level>.004f && rect.width>1f && rect.height>1f) {
            val p=painter
            if(Build.VERSION.SDK_INT>=33 && p is BeamPainter) { if(min(rect.width,rect.height)>120*density && density>FINE) wide(coarse,rect,beam,p) else p.draw(this,rect,beam) } else SoftLight.draw(this,rect,beam,cache)
        }
    } }
}

/** Something glass can look through. */
@Stable internal class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
    var where: LayoutCoordinates?=null
}
@Composable internal fun rememberBackdrop(): Backdrop {
    val layer=rememberGraphicsLayer()
    return remember(layer) { layer.compositingStrategy=androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen; Backdrop(layer) }
}
/** Draws the content once and lets glass that lies above look at it. */
internal fun Modifier.seenThrough(target: Backdrop)=
    onGloballyPositioned { target.where=it; target.origin=it.positionInRoot() }.drawWithContent {
        target.layer.record(Density(density,fontScale),layoutDirection,IntSize(size.width.roundToInt(),size.height.roundToInt())) {
            val mine=this@drawWithContent.drawContext; val before=mine.canvas
            mine.canvas=drawContext.canvas
            try { this@drawWithContent.drawContent() } finally { mine.canvas=before }
        }
        drawLayer(target.layer)
    }
/** The light of the hour. Glass without anything behind it takes its colour from here. */
@Stable internal class Ambient(private val labs: State<Labs>,private val clock: ()->Float) { val light get()=labs.value; val time get()=clock() }
/** How far the light of a guide has flowed, for the small pieces of the app inside it. */
internal val LocalTide=staticCompositionLocalOf<()->Float> { { 0f } }
internal val LocalAmbient=staticCompositionLocalOf<Ambient?> { null }
/** A pool of the same light at the head of a black page. It gives the glass up there something to bend. */
@Composable internal fun PageLight(height: Dp,modifier: Modifier=Modifier,from: Float=0f) {
    val ambient=LocalAmbient.current ?: return
    val light=rememberLight(); val look=LocalLook.current
    Spacer(modifier.fillMaxWidth().height(height).drawBehind {
        light(size.toRect(),Beam(ambient.light,.62f,.62f,quiet=.5f,time=ambient.time,grain=look.grain,crop=1f,contrast=look.contrast))
        drawRect(Brush.verticalGradient(0f to Ground.copy(alpha=.15f+from),.45f to Ground.copy(alpha=.5f+from*.5f),1f to Ground))
    })
}
internal fun Modifier.backdrop(target: Backdrop,paint: DrawScope.()->Unit)=
    onGloballyPositioned { target.where=it; target.origin=it.positionInRoot() }.drawBehind {
        // An explicit density: inside a modifier the scope would otherwise ask itself for it, without end.
        target.layer.record(Density(density,fontScale),layoutDirection,IntSize(size.width.roundToInt(),size.height.roundToInt())) { paint() }
        drawLayer(target.layer)
    }

/** One patch of light in a day, a mood or a slider. */
@Composable internal fun LightPatch(labs: Labs,seed: Float,modifier: Modifier=Modifier,radius: Dp=14.dp,crop: Boolean=true,center: Boolean=true,level: Float=1f,bottom: Dp=radius,quiet: Float=0f,bed: Rect=Rect.Zero,into: Backdrop?=null,time: ()->Float={ 0f }) {
    val light=rememberLight()
    val look=LocalLook.current
    val fade=animateLabs(labs,look.calm)
    val paint: DrawScope.()->Unit={
        val small=center && size.width<=size.height*1.3f
        val k=if(small) 1f-((max(size.width,size.height)/density-72f)/98f).coerceIn(0f,1f) else 0f
        light(size.toRect(),Beam(fade.value,seed,level,quiet=quiet,grain=look.grain,crop=if(crop) 1f else 0f,center=k,
            top=min(radius.toPx(),size.minDimension/2),bottom=min(bottom.toPx(),size.minDimension/2),bed=bed,contrast=look.contrast,time=time()))
    }
    if(into==null) Spacer(modifier.drawBehind(paint)) else Spacer(modifier.backdrop(into,paint))
}

@Composable internal fun animateLabs(target: Labs,calm: Boolean): State<Labs> {
    val shown=remember { mutableStateOf(target) }
    LaunchedEffect(target,calm) {
        val from=shown.value
        if(from==target) return@LaunchedEffect
        if(calm) shown.value=target
        else androidx.compose.animation.core.animate(0f,1f,animationSpec=Springs.color) { v,_ -> shown.value=mixLabs(from,target,v) }
    }
    return shown
}

private val lensProgram: Any? by lazy {
    if(Build.VERSION.SDK_INT>=33) runCatching { RuntimeShader(LENS_SHADER) }.onFailure { android.util.Log.w("StillOptics","AGSL lens unavailable",it) }.getOrNull() else null
}
private class Lens {
    var key: Any?=null
    var effect: RenderEffect?=null
    var path=Path()
}
private val brighter=androidx.compose.ui.graphics.Paint().apply { blendMode=BlendMode.Lighten }
private val darker=androidx.compose.ui.graphics.Paint().apply { blendMode=BlendMode.Multiply }
/** Light that a small lens has caught by itself. On a dark place it still reads as glass. */
private inline fun DrawScope.inner(over: Boolean,paint: DrawScope.()->Unit) {
    if(over) { drawContext.canvas.saveLayer(size.toRect(),if(tone.bright) darker else brighter); paint(); drawContext.canvas.restore() } else paint()
}
/** Smoked optical glass. Content and clicks stay with the caller. */
internal fun Modifier.glass(source: Backdrop?,radius: Dp,tint: Float,lit: Float=0f,press: ()->Float={0f}): Modifier = composed {
    val look=LocalLook.current
    val layer=rememberGraphicsLayer()
    val lens=remember { Lens() }
    val ambient=if(source==null || lit>0f) LocalAmbient.current else null
    val glow=rememberLight()
    var position by remember { mutableStateOf(Offset.Zero) }
    val mine=remember { arrayOfNulls<LayoutCoordinates>(1) }
    // Moving together with what lies behind it changes nothing for the glass, so only the way between them counts.
    onGloballyPositioned { mine[0]=it; val there=source?.where; position=if(source==null) Offset.Zero else if(there!=null && there.isAttached) there.localPositionOf(it,Offset.Zero) else it.positionInRoot() }.drawBehind {
        // Asked for relative to each other, so a page that is still growing out of its icon does not matter.
        val apart=if(source==null) Offset.Zero else { val here=mine[0]; val there=source.where
            if(here!=null && there!=null && here.isAttached && there.isAttached) { position; there.localPositionOf(here,Offset.Zero)*-1f } else source.origin-(here?.takeIf { it.isAttached }?.positionInRoot() ?: position) }
        val r=min(radius.toPx(),size.minDimension/2)
        val shader=lensProgram
        if(Build.VERSION.SDK_INT>=33 && shader is RuntimeShader) {
            val pad=12.dp.toPx()
            val p=press()
            layer.record(Density(density,fontScale),layoutDirection,IntSize(ceil(size.width+pad*2).toInt(),ceil(size.height+pad*2).toInt())) {
                drawRect(Ground)
                if(source!=null) translate(pad+apart.x,pad+apart.y) { drawLayer(source.layer) }
                if(ambient!=null) inner(source!=null) { glow(size.toRect(),Beam(ambient.light,.36f,if(source==null) .34f+tint*.75f else lit,quiet=0f,time=ambient.time,grain=0f,crop=1f)) }
            }
            val key=listOf(size,r,tint,p,look.glass,look.contrast,tone.bright)
            if(key!=lens.key) {
                shader.setFloatUniform("size",size.width,size.height)
                shader.setFloatUniform("pad",pad)
                shader.setFloatUniform("radius",r)
                shader.setFloatUniform("density",density)
                shader.setFloatUniform("tint",tint)
                shader.setFloatUniform("press",p)
                shader.setFloatUniform("clear",look.glass)
                shader.setFloatUniform("contrast",if(look.contrast) 1f else 0f)
                shader.setFloatUniform("day",if(tone.bright) 1f else 0f)
                lens.effect=android.graphics.RenderEffect.createRuntimeShaderEffect(shader,"content").asComposeRenderEffect()
                lens.key=key
            }
            layer.renderEffect=lens.effect
            layer.topLeft=IntOffset(-pad.roundToInt(),-pad.roundToInt())
            drawLayer(layer)
        } else {
            val corner=CornerRadius(r)
            clipPath(lens.path.apply { reset(); addRoundRect(RoundRect(size.toRect(),corner)) }) {
                if(source!=null) translate(apart.x,apart.y) { drawLayer(source.layer) }
                if(ambient!=null) inner(source!=null) { glow(size.toRect(),Beam(ambient.light,.36f,if(source==null) .34f+tint*.75f else lit,quiet=0f,grain=0f,crop=1f)) }
                drawRect(Smoke.copy(alpha=(.66f-tint*.42f-look.glass*.14f+(if(look.contrast) .2f else 0f)).coerceIn(.2f,.9f)))
                drawRect(Color.White.copy(alpha=if(tone.bright) 0f else tint*.07f))
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=(if(tone.bright) .4f else .07f)+press()*.05f),Color.Transparent)))
            }
            drawRoundRect(Brush.linearGradient(if(tone.bright) listOf(Ink.copy(alpha=.10f),Ink.copy(alpha=.08f),Ink.copy(alpha=.26f)) else listOf(Ink.copy(alpha=.46f),Ink.copy(alpha=.10f),Ink.copy(alpha=.24f)),Offset.Zero,Offset(size.width,size.height)),
                topLeft=Offset(.6f,.6f)*density,size=Size(size.width-1.2f*density,size.height-1.2f*density),cornerRadius=corner,style=Stroke(1.dp.toPx()))
        }
    }
}
