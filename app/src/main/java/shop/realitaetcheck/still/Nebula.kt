package shop.realitaetcheck.still

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.*

// The sky over the dreams: every motif is a light, and lights that share dreams run into one another like mist.
// One program paints the mist and all lights at once, so a full sky costs about as much as one patch of light.

internal const val LIGHTS=7
internal const val WAYS=28

/** One light of the sky, in px. [on] is how far it has risen, [lit] whether it is meant right now. */
internal class Orb(val at: Offset,val r: Float,val labs: Labs,val on: Float,val lit: Float,val name: Float=0f)
/** A trail of smoke from a light over [mid] to a dream. It leaves in the colour of [from] and takes on the colour of what else was in that dream. */
internal class Trail(val a: Offset,val mid: Offset,val b: Offset,val from: Labs,val to: Labs,val strength: Float,val drawn: Float)

internal const val NEBULA_SHADER = """
uniform float2 ext;
uniform float density;
uniform float T;
uniform float grain;
uniform float day;
uniform float fog;
uniform float part;
uniform float3 paper;
uniform float4 orb[7];
uniform float lit[7];
uniform float3 deep[7];
uniform float3 mid[7];
uniform float3 warm[7];
uniform float3 high[7];
uniform float name[7];
uniform float4 way[28];
uniform float4 end[28];
uniform float3 dyeA[28];
uniform float3 dyeB[28];

float h1(float2 p) { return fract(52.9829189*fract(dot(p,float2(.06711056,.00583715)))); }
float h2(float2 p) { float3 q = fract(float3(p.x,p.y,p.x)*.1031); q += dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }
float vn(float2 p) {
    float2 i = floor(p); float2 f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(h2(i),h2(i+float2(1,0)),f.x),mix(h2(i+float2(0,1)),h2(i+float2(1,1)),f.x),f.y);
}
float3 toRgb(float3 L) {
    float l = L.x+.3963*L.y+.2158*L.z; float m = L.x-.1056*L.y-.0639*L.z; float s = L.x-.0895*L.y-1.2915*L.z;
    l = l*l*l; m = m*m*m; s = s*s*s;
    float3 c = float3(4.0767*l-3.3077*m+.2310*s,-1.2684*l+2.6098*m-.3413*s,-.0042*l-.7034*m+1.7076*s);
    return pow(clamp(c,0.0,1.0),float3(.4545));
}
float det2(float2 a,float2 b) { return a.x*b.y-b.x*a.y; }
// The nearest point of a bent way: where it is, seen from the pixel, and how far along.
float3 nearest(float2 p,float2 b0,float2 b1,float2 b2) {
    b0 -= p; b1 -= p; b2 -= p;
    float a = det2(b0,b2); float b = 2.0*det2(b1,b0); float d = 2.0*det2(b2,b1); float f = b*d-a*a;
    float2 d21 = b2-b1; float2 d10 = b1-b0; float2 d20 = b2-b0;
    float2 gf = 2.0*(b*d21+d*d10+a*d20); gf = float2(gf.y,-gf.x);
    float2 pp = -f*gf/max(dot(gf,gf),.0001); float2 q = b0-pp;
    float t = clamp((det2(q,d20)+2.0*det2(d10,q))/(2.0*a+b+d+.0001),0.0,1.0);
    return float3(mix(mix(b0,b1,t),mix(b1,b2,t),t),t);
}
// A slow current made of waves. Unlike value noise it has no grid, so nothing in the smoke breaks into pieces. Stays within -.5 to .5.
float2 current(float2 p,float t) {
    float2 a = float2(sin(p.y*1.31+p.x*.42+t),sin(p.x*1.17-p.y*.53-t*.83+1.9));
    float2 b = p+a*.55;
    return a*.30+float2(sin(b.y*2.07-b.x*.71-t*.61+4.1),sin(b.x*2.23+b.y*.87+t*.47+.7))*.20;
}
half4 main(float2 xy) {
    float2 u = xy/density;
    float2 w = current(u*.021,T*.16);
    float2 q = xy+w*62.0*density;
    float3 acc = float3(0.0); float sum = 0.0; float strong = 0.0; float near = 0.0;
    float3 body = float3(0.0); float cover = 0.0;
    for (int i = 0; i < 7; i++) {
        float r = orb[i].z; float on = orb[i].w;
        if (on > .001) {
            if (part < 1.5) {
            float2 d = (q-orb[i].xy)/(r*1.25+30.0*density);
            float g = exp(-dot(d,d)*1.15)*on;
            acc += mix(mid[i],warm[i],.30*g)*g; sum += g; strong += g*lit[i];
            float2 a = (xy-orb[i].xy)/(r*on); near += exp(-max(length(a)-1.0,0.0)*2.6)*on*mix(.15,1.0,lit[i]);
            }
            float2 e = (xy-orb[i].xy)/(r*on); float dd = dot(e,e);
            float edge = 1.0-smoothstep(1.0-2.4/(r*on),1.0,sqrt(dd));
            if (edge > 0.0 && (part < .5 || part > 1.5)) {
                float z = sqrt(max(0.0,1.0-dd)); float seed = float(i)*3.7;
                float turn = seed+T*.10; float2 s = float2(cos(turn),sin(turn));
                float swirl = vn(e*1.7+z*.9+seed+T*.07)-.5;
                // The light sits low inside the glass and climbs up its wall.
                float k = clamp(.46+.40*dot(float3(e,z),normalize(float3(.35+.25*s.x,.75+.15*s.y,.18)))+swirl*.42,0.0,1.0);
                float3 c = mix(deep[i],mid[i],smoothstep(0.0,.36,k));
                c = mix(c,warm[i],smoothstep(.30,.68,k)); c = mix(c,high[i],smoothstep(.62,1.0,k));
                c.x *= .80+.24*z;
                float rim = pow(1.0-z,2.6);
                if (day > 0.0) c = float3(mix(.93,.70,smoothstep(.25,.95,1.0-c.x*.7)),c.yz*1.05);
                float3 p = toRgb(c);
                float side = dot(normalize(e+.0001),normalize(float2(-.5,-.86)));
                p += mix(p,float3(1.0,.94,.90),.55)*rim*(.14+.80*max(side,0.0)+.34*max(-side,0.0))*(1.0-.6*day);
                float2 h = (e-float2(-.34,-.52))*float2(1.0,2.1); p += float3(1.0,.95,.92)*exp(-dot(h,h)*9.0)*.20;
                body = mix(body,p,edge); cover = max(cover,edge*smoothstep(0.0,.4,on)*mix(.30,1.0,lit[i]));
            }
        }
    }
    if (part > 1.5) {
        if (cover <= 0.0) return half4(0.0);
        float n0 = (h2(floor(xy*2.0/density))+h2(floor(xy*2.0/density)+57.0)-1.0)*.60+(vn(xy*2.0/density/2.6+3.0)-.5)*.55;
        float3 o0 = body*cover; o0 += o0*n0*grain*mix(1.0,.55*smoothstep(0.0,.5,cover),day);
        return half4(half3(clamp(o0,0.0,1.0)),max(cover,max(o0.r,max(o0.g,o0.b))));
    }
    // Smoke runs between the lights, with sand in it that streams from the light to the dream.
    float3 haze = float3(0.0); float thick = 0.0; float sand = 0.0;
    float2 curl = current(u*.024+9.0,T*.46);
    for (int i = 0; i < 28; i++) {
        float str = end[i].z;
        if (str > .004) {
            float2 lo = min(min(way[i].xy,way[i].zw),end[i].xy); float2 hi = max(max(way[i].xy,way[i].zw),end[i].xy);
            float2 out2 = max(lo-xy,xy-hi);
            if (max(out2.x,out2.y) < 54.0*density) {
                float3 k = nearest(xy,way[i].xy,way[i].zw,end[i].xy); float t = k.z; float s0 = length(end[i].xy-way[i].xy)/density;
                // Loose in the middle, tied at both ends.
                float free = 4.0*t*(1.0-t);
                // It wavers to and fro, in waves that wander from the light to the dream.
                float lane = float(i)*13.7; float s1 = t*s0; float2 along = (end[i].xy-way[i].xy)/max(s0*density,.001);
                // Fresh smoke is thin and strays further. It thickens where it has been for a while.
                float fresh = smoothstep(end[i].w-.5,end[i].w,t);
                float waver = (4.6*sin(s1*.050-T*.88+lane)+2.2*sin(s1*.092-T*1.37+lane*1.7))*(1.0+1.1*fresh);
                k = nearest(xy+(curl*min(28.0,s0*.22)+float2(-along.y,along.x)*waver*min(1.0,s0/60.0))*density*free,way[i].xy,way[i].zw,end[i].xy); t = k.z;
                float2 dir = normalize(mix(way[i].zw-way[i].xy,end[i].xy-way[i].zw,t)+.0001);
                float side = (k.x*dir.y-k.y*dir.x)/density; float off = length(k.xy)/density;
                float s = t*s0;
                float born = 1.0-smoothstep(end[i].w-.5,end[i].w,t);
                float wide = mix(4.2,7.6,free)*(1.0+.20*sin(s*.045-T*.62+lane))*mix(.38,1.0,born);
                float body2 = exp(-off*off/(wide*wide)); float veil2 = exp(-off*off/(wide*wide*6.5));
                float strand = .5+.27*sin(side*.62+sin(s*.030-T*.66+lane)*1.9+lane)+.23*sin(side*.31-s*.022+T*.52+lane*1.7);
                float g = (body2*mix(.66,1.10,strand)+veil2*.30)*str*born*mix(1.0,.55,smoothstep(.72,1.0,t));
                haze += mix(dyeA[i],dyeB[i],smoothstep(.15,.95,t+(strand-.5)*.18))*g; thick += g;
                float2 cell = float2(s*1.15-T*8.0+lane*7.0,side*1.15); float2 id = floor(cell); float2 in2 = fract(cell)-.5;
                float pick2 = h2(id+lane); sand += .55*smoothstep(.89,.99,pick2)*(1.0-smoothstep(.06,.46,length(in2)))*(body2+veil2*.45)*str*born;
            }
        }
    }
    float calm2 = 1.0;
    for (int i = 0; i < 7; i++) if (orb[i].w > .001) {
        float2 b = abs(xy-orb[i].xy-float2(0.0,orb[i].z+13.0*density))-float2(name[i],8.0*density);
        calm2 = min(calm2,mix(1.0,smoothstep(-2.0,9.0,max(b.x,b.y)/density)*.80+.20,orb[i].w));
    }
    // Smoke that drifts out of the picture thins out before its edge.
    float2 rim = min(xy,ext-xy)/density; calm2 *= smoothstep(0.0,18.0,rim.x)*smoothstep(0.0,8.0,rim.y);
    thick *= calm2; sand *= calm2; haze *= calm2;
    float2 e = abs(xy/ext-.5)*2.0+w*.10; float2 e3 = e*e*max(e,0.0);
    float fade = 1.0-smoothstep(.50,1.0,pow(max(e3.x+e3.y,0.0),.3333));
    float mist = 0.0; float3 c = float3(0.0);
    if (sum > .004) {
        float3 L = acc/sum;
        float veil = 1.0+.45*current(u*.018+3.0,T*.14).x;
        mist = (1.0-exp(-strong*.95*veil))*fade*fog; float halo = min(near,1.0);
        // Names lie on the mist, so it never grows brighter than they can bear.
        c = day > 0.0 ? toRgb(float3(.86,L.yz*.62)) : toRgb(float3(min(L.x,.50)*(mix(.52,.80,mist)+.34*halo),L.yz*(.92+.25*halo)));
    }
    float a = day > 0.0 ? mist*.72 : mist;
    if (thick > .002) {
        float3 L = haze/max(thick,.0001); float s = 1.0-exp(-thick*1.55);
        if (day > 0.0) { float3 k = toRgb(float3(mix(.84,.60,s),L.yz*1.08)); float m0 = mist*.72; float3 base = mix(paper,c,m0); base = mix(base,k,s*.92); base = mix(base,toRgb(float3(.46,L.yz)),clamp(sand,0.0,1.0)*.75);
            mist = max(mist,s); c = mix(paper,base,1.0)-paper*(1.0-max(mist*.72,.0001)); c = c/max(mist*.72,.0001); }
        else { float3 k = toRgb(float3(L.x*mix(.62,1.08,s),L.yz*1.12))*s; float3 under = c*mist; c = under*(1.0-s*.6)+k+toRgb(float3(min(L.x+.20,.95),L.yz*.75))*clamp(sand,0.0,1.4)*.85; mist = clamp(max(mist,s),.0001,1.0); c = c/mist; }
        a = day > 0.0 ? mist*.72 : mist;
    }
    float n = (h2(floor(xy*2.0/density))+h2(floor(xy*2.0/density)+57.0)-1.0)*.60+(vn(xy*2.0/density/2.6+3.0)-.5)*.55;
    float3 o = mix(c*a,body,cover); a = max(a,cover);
    if (day > 0.0) { o = mix(mix(paper,c,mist*.72),body,cover); a = max(smoothstep(0.0,.02,mist),cover); o = o*a; }
    o += o*n*grain*mix(1.0,.55*max(smoothstep(0.0,.5,max(mist,cover)),0.0),day);
    o += (h1(xy)-.5)/255.0*a;
    return half4(half3(clamp(o,0.0,1.0)),max(a,max(o.r,max(o.g,o.b))));
}
"""

@RequiresApi(33)
private class NebulaPainter {
    private val shader=RuntimeShader(NEBULA_SHADER)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val place=FloatArray(LIGHTS*4); private val lit=FloatArray(LIGHTS)
    private val tones=Array(4) { FloatArray(LIGHTS*3) }; private val name=FloatArray(LIGHTS)
    private val way=FloatArray(WAYS*4); private val end=FloatArray(WAYS*4); private val dyeA=FloatArray(WAYS*3); private val dyeB=FloatArray(WAYS*3)
    /** [k] shrinks everything. [part] 0 paints all, 1 only mist and smoke, 2 only the lights themselves. */
    fun draw(canvas: android.graphics.Canvas,density: Float,wide: Float,high: Float,past: Float,k: Float,part: Int,orbs: List<Orb>,trails: List<Trail>,time: Float,grain: Float,fog: Float) {
        place.fill(0f); end.fill(0f)
        trails.take(WAYS).forEachIndexed { i,t ->
            way[i*4]=(t.a.x+past)*k; way[i*4+1]=t.a.y*k; way[i*4+2]=(t.mid.x+past)*k; way[i*4+3]=t.mid.y*k; end[i*4]=(t.b.x+past)*k; end[i*4+1]=t.b.y*k; end[i*4+2]=t.strength; end[i*4+3]=t.drawn*1.5f
            for(c in 0..2) { dyeA[i*3+c]=t.from.v[9+c]; dyeB[i*3+c]=t.to.v[9+c] }
        }
        shader.setFloatUniform("way",way); shader.setFloatUniform("end",end); shader.setFloatUniform("dyeA",dyeA); shader.setFloatUniform("dyeB",dyeB)
        orbs.take(LIGHTS).forEachIndexed { i,o ->
            place[i*4]=(o.at.x+past)*k; place[i*4+1]=o.at.y*k; place[i*4+2]=o.r*k; place[i*4+3]=o.on; lit[i]=o.lit; name[i]=o.name*k
            for(t in 0..3) for(c in 0..2) tones[t][i*3+c]=o.labs.v[(t+1)*3+c]
        }
        shader.setFloatUniform("ext",wide*k,high*k); shader.setFloatUniform("part",part.toFloat())
        shader.setFloatUniform("density",density*k)
        shader.setFloatUniform("T",time)
        shader.setFloatUniform("grain",grain)
        shader.setFloatUniform("day",if(tone.bright) 1f else 0f)
        shader.setFloatUniform("paper",Ground.red,Ground.green,Ground.blue)
        shader.setFloatUniform("fog",fog); shader.setFloatUniform("orb",place); shader.setFloatUniform("lit",lit); shader.setFloatUniform("name",name)
        shader.setFloatUniform("deep",tones[0]); shader.setFloatUniform("mid",tones[1]); shader.setFloatUniform("warm",tones[2]); shader.setFloatUniform("high",tones[3])
        paint.shader=shader
        if(part<2) canvas.drawRect(0f,0f,wide*k,high*k,paint)
        else orbs.take(LIGHTS).forEach { o -> val r=(o.r*o.on+1.5f)*k; if(o.on>.001f) canvas.drawRect((o.at.x+past)*k-r,o.at.y*k-r,(o.at.x+past)*k+r,o.at.y*k+r,paint) }
    }
}
private val nebula: Any? by lazy {
    if(Build.VERSION.SDK_INT>=33) runCatching { NebulaPainter() }.onFailure { android.util.Log.w("StillOptics","AGSL sky unavailable",it) }.getOrNull() else null
}
internal fun Labs.color(i: Int)=Color(v[i*3],v[i*3+1],v[i*3+2],1f,androidx.compose.ui.graphics.colorspace.ColorSpaces.Oklab).convert(androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb)

/** Below Android 13 plain gradients stand in: no mist, the same places and colours. */
internal fun DrawScope.nebula(into: Coarse,orbs: List<Orb>,trails: List<Trail>,time: Float,grain: Float,fog: Float=1f) {
    val p=nebula
    if(Build.VERSION.SDK_INT>=33 && p is NebulaPainter) {
        // It draws past its own sides, so no trail is cut there. Smoke is soft and needs few pixels, the lights keep their sharp rim.
        val past=PAST*density; val whole=density; val area=Rect(-past,0f,size.width+past,size.height)
        coarse(into,area,null) { k -> p.draw(drawContext.canvas.nativeCanvas,whole,area.width,area.height,past,k,if(k<1f) 1 else 0,orbs,trails,time,grain,fog) }
        if(density>FINE) translate(-past,0f) { p.draw(drawContext.canvas.nativeCanvas,whole,area.width,area.height,past,1f,2,orbs,trails,time,grain,fog) }
        return
    }
    for(o in orbs) if(o.on>.01f) {
        val far=o.r*1.7f+38*density
        drawCircle(Brush.radialGradient(listOf(o.labs.glow().copy(alpha=(if(tone.bright) .20f else .46f)*o.on*o.lit*fog),Color.Transparent),o.at,far),far,o.at)
    }
    val path=Path()
    for(t in trails) if(t.strength>.01f && t.drawn>.01f) {
        val far=t.b-t.a; val sway=.07f*sin(time*.8f+t.mid.x*.03f); val mid=t.mid+Offset(-far.y,far.x)*sway
        val q=t.a+(mid-t.a)*t.drawn; val k=t.drawn; val e=t.a*((1-k)*(1-k))+mid*(2*k*(1-k))+t.b*(k*k)
        path.reset(); path.moveTo(t.a.x,t.a.y); path.quadraticTo(q.x,q.y,e.x,e.y)
        for((wide,a) in listOf(15f to .10f,8f to .18f,3f to .46f)) drawPath(path,Brush.linearGradient(listOf(t.from.color(3),t.to.color(3)),t.a,t.b),alpha=(a*t.strength*smooth(0f,.9f,t.drawn)).coerceIn(0f,1f),style=androidx.compose.ui.graphics.drawscope.Stroke(wide*density,cap=StrokeCap.Round))
    }
    for(o in orbs) if(o.on>.01f) {
        val r=o.r*o.on; val low=o.at+Offset(r*.30f,r*.62f)
        drawCircle(Brush.radialGradient(listOf(o.labs.color(4),o.labs.color(3),o.labs.color(2),o.labs.color(1)),low,r*1.9f),r,o.at,alpha=mix(.30f,1f,o.lit))
        drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha=.5f),Color.White.copy(alpha=.04f),Color.White.copy(alpha=.16f)),o.at-Offset(r*.6f,r),o.at+Offset(r*.6f,r)),r-.5f*density,o.at,alpha=mix(.30f,1f,o.lit),style=androidx.compose.ui.graphics.drawscope.Stroke(density))
    }
}

internal const val CURTAINS=30
private const val PAST=20f

/** Northern lights over a horizon: each kept night is a curtain, as tall as the dream was long, in the colours of its mood. */
internal const val AURORA_SHADER = """
uniform float2 ext;
uniform float density;
uniform float T;
uniform float grain;
uniform float day;
uniform float count;
uniform float4 night[30];
uniform float3 foot[30];
uniform float3 body[30];
uniform float3 head[30];

float h2(float2 p) { float3 q = fract(float3(p.x,p.y,p.x)*.1031); q += dot(q,q.yzx+33.33); return fract((q.x+q.y)*q.z); }
float vn(float2 p) {
    float2 i = floor(p); float2 f = fract(p); f = f*f*(3.0-2.0*f);
    return mix(mix(h2(i),h2(i+float2(1,0)),f.x),mix(h2(i+float2(0,1)),h2(i+float2(1,1)),f.x),f.y);
}
float3 toRgb(float3 L) {
    float l = L.x+.3963*L.y+.2158*L.z; float m = L.x-.1056*L.y-.0639*L.z; float s = L.x-.0895*L.y-1.2915*L.z;
    l = l*l*l; m = m*m*m; s = s*s*s;
    float3 c = float3(4.0767*l-3.3077*m+.2310*s,-1.2684*l+2.6098*m-.3413*s,-.0042*l-.7034*m+1.7076*s);
    return pow(clamp(c,0.0,1.0),float3(.4545));
}
half4 main(float2 xy) {
    float2 u = xy/density; float up = (ext.y-xy.y)/density; float high = ext.y/density;
    // The curtains waver to and fro in waves that climb with the smoke, wider the higher they hang.
    float sway = (vn(float2(up*.018-T*.14,u.x*.012+4.0))-.5)*20.0*smoothstep(0.0,high,up)
        +(5.6*sin(up*.034-T*.88+u.x*.021)+2.8*sin(up*.061-T*1.31+u.x*.013+2.0))*smoothstep(0.0,78.0,up);
    float ray = .66+.55*vn(float2((u.x+sway)*.34,T*.34+up*.004));
    float3 acc = float3(0.0); float sum = 0.0;
    for (int i = 0; i < 30; i++) {
        if (float(i) < count) {
            float d = u.x+sway-night[i].x; float tall = night[i].y*(.95+.05*sin(T*.57+float(i)*2.1));
            float core = exp(-d*d/30.0); float across = .92*core+.30*exp(-d*d/420.0);
            // Rays belong to the curtain. The shine around it stays soft.
            float beam = mix(.92,ray,core);
            float t = up/max(tall,1.0);
            float g = across*night[i].z*mix(.16,1.0,night[i].w);
            if (g > .002) {
                g *= (1.0-smoothstep(.52,1.10,t+(beam-.9)*.16))*mix(1.0,beam,smoothstep(0.0,.5,t));
                float3 c = mix(foot[i],body[i],smoothstep(.02,.42,t)); c = mix(c,head[i],smoothstep(.40,1.0,t));
                acc += c*g; sum += g;
            }
        }
    }
    float a = (1.0-exp(-sum*1.7))*smoothstep(0.0,20.0,min(u.x,ext.x/density-u.x));
    if (a <= .003) return half4(0.0);
    float3 L = acc/max(sum,.0001);
    float3 c = day > 0.0 ? toRgb(float3(mix(.90,.72,a),L.yz*.95)) : toRgb(float3(L.x*mix(.62,1.06,a),L.yz*1.05));
    float n = (h2(floor(xy*2.0/density))+h2(floor(xy*2.0/density)+57.0)-1.0)*.60+(vn(xy*2.0/density/2.6+3.0)-.5)*.55;
    c += c*n*grain*mix(1.0,.5,day);
    return half4(half3(clamp(c,0.0,1.0)*a),a);
}
"""
/** One night: where it stands, how tall it is, how far it has risen and whether it is meant. Lengths in dp. */
internal class Curtain(val x: Float,val tall: Float,val labs: Labs,val on: Float,val lit: Float)

@RequiresApi(33)
private class AuroraPainter {
    private val shader=RuntimeShader(AURORA_SHADER); private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val place=FloatArray(CURTAINS*4); private val tones=Array(3) { FloatArray(CURTAINS*3) }
    fun draw(scope: DrawScope,wide: Float,high: Float,all: List<Curtain>,time: Float,grain: Float) {
        all.take(CURTAINS).forEachIndexed { i,n ->
            place[i*4]=n.x+PAST; place[i*4+1]=n.tall; place[i*4+2]=n.on; place[i*4+3]=n.lit
            for(t in 0..2) for(c in 0..2) tones[t][i*3+c]=n.labs.v[(4-t)*3+c]
        }
        shader.setFloatUniform("ext",wide,high); shader.setFloatUniform("density",scope.density); shader.setFloatUniform("T",time)
        shader.setFloatUniform("grain",grain); shader.setFloatUniform("day",if(tone.bright) 1f else 0f); shader.setFloatUniform("count",min(all.size,CURTAINS).toFloat())
        shader.setFloatUniform("night",place); shader.setFloatUniform("foot",tones[0]); shader.setFloatUniform("body",tones[1]); shader.setFloatUniform("head",tones[2])
        paint.shader=shader; scope.drawContext.canvas.nativeCanvas.drawRect(0f,0f,wide,high,paint)
    }
}
private val aurora: Any? by lazy {
    if(Build.VERSION.SDK_INT>=33) runCatching { AuroraPainter() }.onFailure { android.util.Log.w("StillOptics","AGSL aurora unavailable",it) }.getOrNull() else null
}
internal fun DrawScope.aurora(into: Coarse,all: List<Curtain>,time: Float,grain: Float) {
    val p=aurora
    if(Build.VERSION.SDK_INT>=33 && p is AuroraPainter) { // it draws past its own edges, so no curtain is cut
        val past=PAST*density; val area=Rect(-past,0f,size.width+past,size.height)
        return coarse(into,area,null) { k -> p.draw(this,area.width*k,area.height*k,all,time,grain) }
    }
    for(n in all) for((wide,a) in listOf(34f to .22f,9f to .85f)) {
        val tall=n.tall*n.on*density; val w=wide*density
        drawRoundRect(Brush.verticalGradient(listOf(Color.Transparent,n.labs.color(2),n.labs.color(3),n.labs.color(4)),size.height-tall,size.height),Offset((n.x+2.4f*sin(time*.8f+n.x*.05f))*density-w/2,size.height-tall),
            androidx.compose.ui.geometry.Size(w,tall),androidx.compose.ui.geometry.CornerRadius(w/2),alpha=a*mix(.2f,1f,n.lit))
    }
}
