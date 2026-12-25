package shop.realitaetcheck.still

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

internal data class Palette(val name: String, val night: Long, val water: Long, val haze: Long, val light: Long, val fullField: Boolean = false)
internal const val DEFAULT_PALETTE = 5
internal val palettes = listOf(
    Palette("Samtnacht", 0xFF000000, 0xFF772041, 0xFF633651, 0xFFDD8A78),
    Palette("Goldstunde", 0xFF000000, 0xFF66512C, 0xFF8F5E43, 0xFFE6A66D),
    Palette("Blaue Stunde", 0xFF000000, 0xFF3B477C, 0xFF69486B, 0xFFC389A6),
    Palette("Abendrot", 0xFF000000, 0xFF762937, 0xFF79494F, 0xFFE38E66),
    Palette("Morgenwald", 0xFF000000, 0xFF255748, 0xFF4D6554, 0xFFB4AB76),
    Palette("Nachmittagslicht", 0xFF261F1A, 0xFF777C4E, 0xFFC47C54, 0xFFFFBD80, fullField = true),
    Palette("Pflaumendämmerung", 0xFF1D142B, 0xFF63527C, 0xFFAD5D72, 0xFFF9A480, fullField = true)
)
internal val Ink = Color(0xFFF8F3E9)
internal val Muted = Color(0xFFD8CCD0)
internal val Gold = Color(0xFFF0B7A7)
internal val Paper = Color(0xFF000000)

private const val SKY = """
uniform float2 extent;
uniform float time;
uniform float focus;
uniform float contrast;
uniform float fullField;
uniform float3 night;
uniform float3 water;
uniform float3 haze;
uniform float3 lightColor;

float pool(float2 p, float2 center, float2 radius, float tilt) {
    float2 d = p-center;
    d = float2(d.x + tilt*d.y, d.y - tilt*d.x) / radius;
    float energy = exp(-dot(d,d)*1.65);
    return smoothstep(.035,.98,energy);
}

float staticHash(float2 p) {
    return fract(52.9829189*fract(dot(p,float2(.06711056,.00583715))));
}

float softNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f*f*(3.0-2.0*f);
    return mix(mix(staticHash(i),staticHash(i+float2(1,0)),f.x),
               mix(staticHash(i+float2(0,1)),staticHash(i+1.0),f.x),f.y);
}

half4 main(float2 xy) {
    float2 p = xy / max(extent, float2(1.0));
    float wide = smoothstep(.83,1.35,extent.x/extent.y);
    float2 q = p;
    q.x += .048*sin(p.y*6.8+1.4) + .022*sin(p.y*5.2+p.x*2.7+time);
    q.y += .034*sin(p.x*5.2+.9) + .017*cos(p.x*5.7-p.y*2.0+time);
    q += .010*float2(cos(q.y*7.0-time*2.0),sin(q.x*6.0+time*2.0));
    float3 c = night;
    if (fullField < .999) {
        float2 center = float2(.74 + wide*.10,.606 - wide*.09);
        float upper = pool(q,center+float2(.21,-.19),float2(.45,.31),.35);
        float bed = pool(q,center+float2(-.18,.075),float2(.68,.27),-.13);
        float lower = pool(q,center+float2(.11,.164),float2(.52,.27),.37);
        float wing = pool(q,center+float2(-.38,.05),float2(.33,.19),-.15);
        float ember = pool(q,center+float2(-.030,-.018),float2(.49,.156),-.23);
        float seamY = center.y + .008 - .13*(q.x-center.x) - .047*sin((q.x-center.x)*7.0);
        float seam = exp(-pow(abs(q.y-seamY)*13.0,2.0))*ember;
        float undertow = pool(q,center+float2(-.36,.22),float2(.43,.17),.25);
        float wash = max(bed,lower*.65);
        c = mix(c,haze,upper*.59+wing*.23);
        c = mix(c,water,min(.84,wash*.68+lower*.17+undertow*.18));
        c = mix(c,lightColor,min(.70,ember*.31+seam*.34));
        float shadow = exp(-pow((q.y-(seamY+.109))*18.0,2.0)) *
                       pool(q,center+float2(-.17,.105),float2(.64,.22),-.17);
        c = mix(c,night,shadow*.74);
        float safeText = smoothstep(.24,.56,p.y);
        float vignette = 1.0-smoothstep(.72,1.005,p.y);
        c *= safeText*vignette*(1.0-focus*.73-contrast*.22);
        float luminance = dot(c,float3(.2126,.7152,.0722));
        float envelope = smoothstep(.013,.052,luminance);
        c *= envelope;
    }
    if (fullField > .001) {
        float canopy = pool(q, float2(.12,.48), float2(.78,.76), .26);
        float leftBank = pool(q, float2(.03,.71), float2(.33,.31), -.22);
        float horizon = pool(q, float2(.68,.40), float2(.91,.42), -.27);
        float lateLight = pool(q, float2(.91,.12), float2(.55,.38), -.44);
        float spill = pool(q, float2(.81,.79), float2(.69,.31), -.33);
        float opening = pool(q, float2(.61,.67), float2(.38,.25), .51);
        float3 scene = mix(night, water, .27 + canopy*.57);
        scene = mix(scene, haze, horizon*.62 + spill*.54);
        scene = mix(scene, lightColor, lateLight*.66 + opening*.29);
        scene = mix(scene, night, leftBank*.62);
        // Keep the text column and the edges quieter than the light spilling through the right side.
        float textBed = pool(p, float2(.15 + wide*.12,.34), float2(.75,.35), .08);
        float rim = smoothstep(.0,.13,p.y) * (1.0-smoothstep(.86,1.02,p.y));
        scene *= (.48 + rim*.53 - textBed*.21) * (1.0 - focus*.72 - contrast*.25);
        float textZone = smoothstep(.065,.14,p.y) * (1.0-smoothstep(.57,.73,p.y));
        float energy = dot(pow(clamp(scene,0.0,1.0),float3(2.2)),float3(.2126,.7152,.0722));
        float textExposure = min(1.0,pow(.136/max(energy,.001),.455));
        scene *= mix(1.0,textExposure,textZone);
        c = mix(c, scene, fullField);
    }
    float lift = smoothstep(.009,.17,dot(c,float3(.2126,.7152,.0722)));
    float grain = (staticHash(floor(xy))-.5)*.021 + (softNoise(xy/3.2)-.5)*.008;
    float dither = (staticHash(floor(xy)+float2(19,61))-.5)/255.0;
    return half4(clamp(c+(grain+dither)*lift,0.0,1.0),1.0);
}
"""

private const val LENS = """
uniform shader backdrop;
uniform float2 origin;
uniform float2 size;
uniform float radius;
uniform float thickness;
uniform float touch;
uniform float contrast;
uniform float fullField;

half4 main(float2 p) {
    float2 local = p-size*.5;
    float2 b = abs(local)-size*.5+radius;
    float edgeDist = length(max(b,0.0))+min(max(b.x,b.y),0.0)-radius;
    float mask = 1.0-smoothstep(-.65,.65,edgeDist);
    float2 corner = max(b,0.0)*sign(local);
    float2 axis = (b.x>b.y)?float2(sign(local.x),0.0):float2(0.0,sign(local.y));
    float2 normal = length(corner)>.001 ? normalize(corner) : axis;
    float rim = exp(min(0.0,edgeDist)/(thickness*.80));
    float2 samplePoint = p + origin + normal*rim*(thickness*(2.5+touch*.6));
    float d = thickness*.56;
    float3 result = backdrop.eval(samplePoint).rgb*.26;
    result += (backdrop.eval(samplePoint+float2(d,0)).rgb +
               backdrop.eval(samplePoint-float2(d,0)).rgb +
               backdrop.eval(samplePoint+float2(0,d)).rgb +
               backdrop.eval(samplePoint-float2(0,d)).rgb)*.185;
    float2 dispersion = normal*rim*thickness*.19;
    result.r = mix(result.r,backdrop.eval(samplePoint+dispersion).r,rim*.44);
    result.b = mix(result.b,backdrop.eval(samplePoint-dispersion).b,rim*.44);
    float fresnel = pow(rim,2.8);
    float specular = pow(max(0.0,dot(normal,normalize(float2(-.35,-1.0)))),3.0);
    float lower = pow(max(0.0,normal.y),2.0);
    float shade = mix(.61,.37,fullField)+contrast*.19+smoothstep(0.0,1.0,p.y/size.y)*.09;
    result = mix(result,mix(float3(.012,.006,.010),float3(.091,.059,.044),fullField),shade);
    float shimmer = exp(-pow((p.y/size.y + p.x/size.x*.16)*4.4,2.0));
    result += mix(float3(.95,.83,.85),float3(.99,.88,.71),fullField) *
        (.019+fresnel*(.071+specular*(.19+fullField*.08)+lower*.045)+touch*.036+shimmer*fullField*.058);
    return half4(result*mask,mask);
}
"""

@Stable
internal class Atmosphere(
    val extent: State<androidx.compose.ui.unit.IntSize>,
    val phase: State<Float>,
    val focus: State<Float>,
    val contrast: Boolean,
    val fullField: State<Float>,
    val colors: List<State<Color>>
)

@Composable
internal fun rememberAtmosphere(palette: Int, reduced: Boolean, focus: Boolean, contrast: Boolean, size: State<androidx.compose.ui.unit.IntSize>): Atmosphere {
    val p = palettes[palette.coerceIn(palettes.indices)]
    val timing = tween<Color>(if (reduced) 0 else 960, easing = FastOutSlowInEasing)
    val colors = listOf(
        animateColorAsState(Color(p.night),timing,label="night"),
        animateColorAsState(Color(p.water),timing,label="water"),
        animateColorAsState(Color(p.haze),timing,label="haze"),
        animateColorAsState(Color(p.light),timing,label="light")
    )
    val phase = remember { mutableFloatStateOf(0f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(reduced,lifecycle) {
        if (!reduced) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var last = withFrameNanos { it }
            while (true) withFrameNanos { frame ->
                val delta = frame-last
                if (delta >= 32_000_000L) {
                    phase.floatValue = (phase.floatValue+delta.coerceAtMost(65_000_000L)*.0000000000748f) % 6.2831855f
                    last = frame
                }
            }
        }
    }
    val dim = animateFloatAsState(if (focus) 1f else 0f, tween(if (reduced) 0 else 440), label="focus")
    val fullField = animateFloatAsState(if(p.fullField) 1f else 0f, tween(if(reduced) 0 else 960),label="field coverage")
    return remember(size,contrast,colors) { Atmosphere(size,phase,dim,contrast,fullField,colors) }
}

@androidx.annotation.RequiresApi(33)
private fun RuntimeShader.applySky(a: Atmosphere, w: Float, h: Float) {
    setFloatUniform("extent",w,h)
    setFloatUniform("time",a.phase.value)
    setFloatUniform("focus",a.focus.value)
    setFloatUniform("contrast",if(a.contrast) 1f else 0f)
    setFloatUniform("fullField",a.fullField.value)
    listOf("night","water","haze","lightColor").zip(a.colors).forEach { (name,state) ->
        val c = state.value
        setFloatUniform(name,c.red,c.green,c.blue)
    }
}

@Composable
internal fun Sky(a: Atmosphere, modifier: Modifier = Modifier) {
    val material = remember { if(Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(SKY) }.getOrNull() else null }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val reported = remember { booleanArrayOf(false) }
    Canvas(modifier.fillMaxSize()) {
        val c = a.colors.map { it.value }
        drawRect(c[0])
        val native = drawContext.canvas.nativeCanvas
        val advanced = Build.VERSION.SDK_INT >= 33 && material != null && native.isHardwareAccelerated
        if(BuildConfig.DEBUG && !reported[0]) {
            android.util.Log.d("StillOptics",if(advanced) "AGSL atmosphere active" else "Fallback atmosphere active")
            reported[0]=true
        }
        if (Build.VERSION.SDK_INT >= 33 && material != null && advanced) {
            material.applySky(a,size.width,size.height)
            paint.shader = material
            native.drawRect(0f,0f,size.width,size.height,paint)
        } else {
            val fade = 1f - a.focus.value*.54f - if(a.contrast) .24f else 0f
            val drift = kotlin.math.sin(a.phase.value)*size.width*.03f
            if (a.fullField.value > 0f) {
                val light = a.fullField.value*fade
                drawRect(Brush.radialGradient(listOf(c[1].copy(alpha=.56f*light),Color.Transparent),
                    Offset(size.width*.12f,size.height*.48f),size.maxDimension*.8f))
                drawRect(Brush.radialGradient(listOf(c[3].copy(alpha=.49f*light),c[2].copy(alpha=.21f*light),Color.Transparent),
                    Offset(size.width*.92f+drift,size.height*.17f),size.maxDimension*.52f))
            }
            drawRect(Brush.radialGradient(listOf(c[1].copy(alpha=.80f*fade),Color.Transparent),
                Offset(size.width*.35f+drift,size.height*.68f),size.maxDimension*.57f))
            drawRect(Brush.radialGradient(listOf(c[3].copy(alpha=.55f*fade),c[2].copy(alpha=.33f*fade),Color.Transparent),
                Offset(size.width*.76f,size.height*.56f),size.maxDimension*.36f))
        }
    }
}

@Composable
internal fun Glass(a: Atmosphere, modifier: Modifier = Modifier, radius: Dp = 28.dp, press: State<Float>? = null, content: @Composable BoxScope.() -> Unit) {
    var position by remember { mutableStateOf(Offset.Zero) }
    val shaders = remember {
        if (Build.VERSION.SDK_INT >= 33) runCatching {
            val sky = RuntimeShader(SKY)
            val lens = RuntimeShader(LENS).apply { setInputShader("backdrop",sky) }
            sky to lens
        }.getOrNull() else null
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
    val reported = remember { booleanArrayOf(false) }
    val corner = with(LocalDensity.current) { radius.toPx() }
    val thickness = with(LocalDensity.current) { 5.dp.toPx() }
    Box(modifier.onGloballyPositioned { position = it.positionInRoot() }) {
        Canvas(Modifier.matchParentSize()) {
            val screen = a.extent.value
            val native = drawContext.canvas.nativeCanvas
            val r = minOf(corner,size.minDimension*.5f)
            if (Build.VERSION.SDK_INT >= 33 && shaders != null && native.isHardwareAccelerated && screen.width > 0) {
                if(BuildConfig.DEBUG && !reported[0]) {
                    android.util.Log.d("StillOptics","AGSL backdrop lens active")
                    reported[0]=true
                }
                val (sky,lens) = shaders
                sky.applySky(a,screen.width.toFloat(),screen.height.toFloat())
                lens.setFloatUniform("origin",position.x,position.y)
                lens.setFloatUniform("size",size.width,size.height)
                lens.setFloatUniform("radius",r)
                lens.setFloatUniform("thickness",thickness)
                lens.setFloatUniform("touch",press?.value ?: 0f)
                lens.setFloatUniform("contrast",if(a.contrast) 1f else 0f)
                lens.setFloatUniform("fullField",a.fullField.value)
                paint.shader = lens
                native.drawRect(0f,0f,size.width,size.height,paint)
            } else {
                val shape = androidx.compose.ui.geometry.CornerRadius(r)
                val coverage = a.fullField.value
                drawRoundRect(Brush.verticalGradient(listOf(
                    lerp(Color(0xDE282026),Color(0xA4725140),coverage),
                    lerp(Color(0xF00E080D),Color(0xBA35261D),coverage)
                )),cornerRadius=shape)
                drawRoundRect(Color.White.copy(alpha=.21f),cornerRadius=shape,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        }
        content()
    }
}
