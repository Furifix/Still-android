@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package shop.realitaetcheck.still

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.util.Locale
import kotlin.math.*

internal val German = Locale.forLanguageTag("de-DE")

// ---- Tokens ------------------------------------------------------------------------------

/** Every colour that is not light itself. In the bright setting the light turns to pastel, so one ink reads everywhere. */
@Immutable internal class Tones(
    val bright: Boolean,val ink: Color,val muted: Color,val onLight: Color,val accent: Color,val dimmed: Color,val softened: Color,val chosen: Color,
    val smoke: Color,val rosewood: Color,val quiet: Color,val resting: Color,val ground: Color,val raised: Color,val recess: Color,
    val unlit: Color,val hairline: Color,val fault: Color,val off: Color,val knob: Color,val destination: Color,val scrim: Color
)
internal val Dark = Tones(false,Color(0xFFFBF4EE),Color(0xFFCBB9B6),Color(0xFFEADAD5),Color(0xFFF3B7A2),Color(0xFFB9A8A5),Color(0xFFCDBFBB),Color(0xFF7B5A5E),
    Color(0xFF130B0F),Color(0xFF5A2B33),Color(0xFF978886),Color(0xFF877B78),Color(0xFF000000),Color(0xFF000000),Color(0xFF1B1819),
    Color(0xFFFBF4EE).copy(alpha=.065f),Color(0xFFFBF4EE).copy(alpha=.14f),Color(0xFFFFB4AB),Color(0xFF2A2527),Color(0xFFA89996),Color(0xFFA39492),Color(0xA8000000))
internal val Bright = Tones(true,Color(0xFF2A1A1D),Color(0xFF6A5557),Color(0xFF543F43),Color(0xFF9A3F33),Color(0xFF74605F),Color(0xFF6A5557),Color(0xFFF0C3B2),
    Color(0xFFFFFAF6),Color(0xFFF2CDBF),Color(0xFF7C6968),Color(0xFF7C6968),Color(0xFFFBF6F1),Color(0xFFFFFCF9),Color(0xFFF2E9E3),
    Color(0xFF2A1A1D).copy(alpha=.055f),Color(0xFF2A1A1D).copy(alpha=.14f),Color(0xFFA3211B),Color(0xFFDCCFC9),Color(0xFFFFFFFF),Color(0xFF6A5557),Color(0x662A1A1D))
internal var tone by mutableStateOf(Dark)
/** What the phone and the person want. Tests hold it. */
internal object Theme { var held: Boolean?=null }

internal val Ink get()=tone.ink
/** Secondary text on the page. */
internal val Muted get()=tone.muted
/** Secondary text on light. */
internal val OnLight get()=tone.onLight
internal val Accent get()=tone.accent
/** Text on glass while an action has to wait. */
internal val Dimmed get()=tone.dimmed
/** Days without an entry, set on the light. */
internal val Softened get()=tone.softened
internal val Chosen get()=tone.chosen
/** The two tints of the smoked glass. */
internal val Smoke get()=tone.smoke
internal val Rosewood get()=tone.rosewood
internal val Quiet get()=tone.quiet
internal val Resting get()=tone.resting
internal val Ground get()=tone.ground
/** Sheets and anything that lies above the page, held by [floating]'s fine rim. */
internal val Raised get()=tone.raised
internal val Recess get()=tone.recess
/** A day without light. */
internal val Unlit get()=tone.unlit
internal val Hairline get()=tone.hairline
internal val Fault get()=tone.fault

internal object Springs {
    val action = spring<Float>(.92f,130f)
    val sink = spring<Float>(1f,90f)
    val sideways = spring<Float>(.95f,120f)
    val day = spring<Float>(.90f,170f)
    val color = spring<Float>(1f,9f,.002f)
    val press = spring<Float>(1f,900f)
    val switch = spring<Float>(.80f,420f)
    val slider = spring<Float>(.86f,420f)
    val voice = spring<Float>(1f,140f)
    val record = spring<Float>(.95f,105f)
    /** Out of an icon and back into it. */
    val grow = spring<Float>(.90f,230f)
    val shrink = spring<Float>(1f,340f)
    /** The dark behind the calendar arrives well after the calendar. */
}
/** What the person chose under Darstellung, plus what the system asks for. */
@Immutable internal data class Look(
    val calm: Boolean=false,val flow: Boolean=true,val contrast: Boolean=false,
    val grain: Float=.23f,val glass: Float=.3f,val body: Int=18
) {
    fun of(spec: AnimationSpec<Float>): AnimationSpec<Float> = if(calm) tween(160) else spec
}
internal val LocalLook = staticCompositionLocalOf { Look() }

private fun sans(weight: Int) = Font(R.font.instrument_sans,FontWeight(weight),variationSettings=FontVariation.Settings(FontVariation.weight(weight)))
private val textFace = FontFamily(sans(450),sans(550),sans(620))
private fun news(size: Int) = FontFamily(Font(R.font.newsreader,FontWeight.Normal,
    variationSettings=FontVariation.Settings(FontVariation.weight(400),FontVariation.Setting("opsz",size.toFloat()))))
private val newsLarge = news(44)

internal fun textStyle(size: Int,line: Int=(size*1.45f).roundToInt(),weight: Int=450) =
    TextStyle(fontFamily=textFace,fontSize=size.sp,lineHeight=line.sp,fontWeight=FontWeight(weight),lineBreak=LineBreak.Paragraph)
/**
 * Four sizes for everything in the sans, so two things of the same rank can never differ.
 * small: navigation, weekdays, a second line under a second line. note: dates, hints, headings of a group, links.
 * text: rows, buttons, choices, reading. head: the one emphasised line of a sheet or a row.
 * Only the entry itself (Textgröße in the settings), the quote of the week and the clock step outside.
 */
internal object Type {
    fun small(weight: Int=450)=textStyle(13,18,weight)
    fun note(weight: Int=450)=textStyle(15,22,weight)
    fun text(weight: Int=450)=textStyle(17,24,weight)
    fun head(weight: Int=620)=textStyle(20,28,weight)
    fun quote()=textStyle(24,33,550)
}
/** The serif: 22 and 26 while writing, 30 for titles, 38 and 44 on a tablet. */
internal fun titleStyle(size: Int,line: Int=(size*1.12f).roundToInt()) =
    TextStyle(fontFamily=newsLarge,fontSize=size.sp,lineHeight=line.sp,letterSpacing=(-size*.018f).sp,lineBreak=LineBreak.Heading)

internal val stillTypography = Typography(
    displayLarge=titleStyle(38),displayMedium=titleStyle(30),displaySmall=titleStyle(26),
    headlineLarge=Type.quote(),headlineMedium=Type.quote(),headlineSmall=Type.head(550),
    titleLarge=Type.head(),titleMedium=Type.text(620),titleSmall=Type.note(620),
    bodyLarge=Type.text(),bodyMedium=Type.note(),bodySmall=Type.note(),
    labelLarge=Type.note(620),labelMedium=Type.note(550),labelSmall=Type.small(550)
)
internal fun schemeOf(t: Tones): ColorScheme { val base=if(t.bright) lightColorScheme() else darkColorScheme()
    return base.copy(primary=t.accent,onPrimary=t.ground,primaryContainer=t.chosen,onPrimaryContainer=t.ink,secondaryContainer=t.chosen,onSecondaryContainer=t.ink,tertiaryContainer=t.chosen,onTertiaryContainer=t.ink,
        background=t.ground,surface=t.ground,onSurface=t.ink,onBackground=t.ink,surfaceVariant=t.recess,surfaceContainerHighest=t.recess,surfaceContainerHigh=t.raised,
        onSurfaceVariant=t.muted,outline=t.quiet,outlineVariant=t.hairline,error=t.fault) }

// ---- Text --------------------------------------------------------------------------------

@Composable internal fun Body(text: String,modifier: Modifier=Modifier,color: Color=Muted,style: TextStyle=Type.note(),align: TextAlign?=null,lines: Int=Int.MAX_VALUE) {
    Text(text,modifier,color=color,style=style,textAlign=align,maxLines=lines,overflow=TextOverflow.Ellipsis)
}
/** The one serif line of a screen. */
@Composable internal fun Title(text: String,modifier: Modifier=Modifier,size: Int=30) {
    Text(text,modifier.semantics { heading() },color=Ink,style=titleStyle(size))
}
@Composable internal fun FineLine(modifier: Modifier=Modifier) { Spacer(modifier.fillMaxWidth().height(1.dp).background(Hairline)) }

// ---- Icons, drawn as one family ------------------------------------------------------------

private fun ring(x: Float,y: Float,r: Float)="M${x-r} $y a$r $r 0 1 1 ${2*r} 0 a$r $r 0 1 1 ${-2*r} 0 Z"
private fun pill(x: Float,y: Float,w: Float,h: Float,r: Float)=
    "M${x+r} $y H${x+w-r} A$r $r 0 0 1 ${x+w} ${y+r} V${y+h-r} A$r $r 0 0 1 ${x+w-r} ${y+h} H${x+r} A$r $r 0 0 1 $x ${y+h-r} V${y+r} A$r $r 0 0 1 ${x+r} $y Z"
private val outlines = mapOf(
    "settings" to "M4 7h9M17 7h3M4 17h3M11 17h9 ${ring(15f,7f,2.2f)} ${ring(9f,17f,2.2f)}",
    "camera" to "M4.5 9.2a2.2 2.2 0 0 1 2.2-2.2h1.5l1.5-2.2h4.6L15.8 7h1.5a2.2 2.2 0 0 1 2.2 2.2v7.6a2.2 2.2 0 0 1-2.2 2.2H6.7a2.2 2.2 0 0 1-2.2-2.2z M15.2 12.8a3.2 3.2 0 1 1-6.4 0a3.2 3.2 0 1 1 6.4 0z",
    "image" to "${pill(4.5f,5f,15f,14f,3f)} M5 16.2l4.2-4.4 3.6 3.6 2.2-2.2 4.2 4 M15.9 9.3a1 1 0 1 1-2 0a1 1 0 1 1 2 0z",
    "share" to "M12 14.5V4.5 M8 8.2l4-3.9 4 3.9 M5 13.5v3.8a2.2 2.2 0 0 0 2.2 2.2h9.6a2.2 2.2 0 0 0 2.2-2.2v-3.8",
    "pen" to "M15.6 4.6a2 2 0 0 1 2.9 0l.9.9a2 2 0 0 1 0 2.9L9 18.8 4.5 19.5 5.2 15z",
    "export" to "M12 15V4M7.5 8.5 12 4l4.5 4.5M5 14.5V18a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2v-3.5",
    "mic" to "${pill(9f,3f,6f,11f,3f)} M5.5 11a6.5 6.5 0 0 0 13 0M12 17.5V21",
    "back" to "M19 12H5M11 6l-6 6 6 6","check" to "M5 12.5l4.5 4.5L19 7.5","search" to "${ring(11f,11f,6.5f)} M16 16l4 4",
    "bookmark" to "M7 4h10v16l-5-3.6L7 20z","chevron" to "M9.5 6l6 6-6 6","previous" to "M14.5 6l-6 6 6 6","down" to "M6 9.5l6 6 6-6","up" to "M6 14.5l6-6 6 6",
    "close" to "M6.5 6.5l11 11M17.5 6.5l-11 11","plus" to "M12 5v14M5 12h14","turn" to "M19 12a7 7 0 1 1-2.2-5.1M17.5 3.5v3.8h-3.8",
    "clock" to "${ring(12f,12f,8f)} M12 7.5V12l3 2",
    "more" to "M5 8h14M5 16h9","focus" to "M9 4H4v5M15 4h5v5M20 15v5h-5M9 20H4v-5",
    "lock" to "M8 11V8a4 4 0 0 1 8 0v3 ${pill(5f,11f,14f,9.5f,3f)}",
    "dreams" to "M20.2 14.4A8.4 8.4 0 1 1 9.6 3.8a6.8 6.8 0 0 0 10.6 10.6z","shield" to "M12 3.5l7 2.6v5.4c0 4.4-2.9 7.6-7 9-4.1-1.4-7-4.6-7-9V6.1z M9 12l2.2 2.2L15.2 10",
    "question" to "M9 9.2a3 3 0 1 1 4.4 2.7c-1 .6-1.4 1.1-1.4 2.3M12 17.8v.1","day" to "${pill(4f,5.5f,16f,14f,3.2f)} M4.5 10h15M8.5 3.5v3.5M15.5 3.5v3.5",
    "trash" to "M5 7h14M9.5 7V4.5h5V7M7 7l.8 12.5h8.4L17 7"
)
private val solids = mapOf(
    "stop" to pill(7f,7f,10f,10f,2.5f),
    "today" to "M4.2 14.2a7.8 7.8 0 1 1 15.6 0z ${pill(3f,16.6f,18f,2f,1f)}",
    "journal" to listOf(4f to 3.5f,13f to 3.5f,4f to 13f,13f to 13f).joinToString(" ") { (x,y) -> pill(x,y,7f,7.8f,2.4f) },
    "dreams" to "M20.9 14.6A9 9 0 1 1 9.4 3.1a7 7 0 0 0 11.5 11.5z",
    "reflections" to listOf(3.5f,10f,16.5f).joinToString(" ") { pill(it,5f,4.2f,14f,2.1f) }
)
@Composable internal fun Glyph(id: String,modifier: Modifier=Modifier,color: Color=Ink,size: Dp=22.dp,filled: Boolean=false) {
    val solid=id in solids
    val path=remember(id) { PathParser().parsePathString(outlines[id] ?: solids.getValue(id)).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width/24f,this.size.height/24f,Offset.Zero) {
            if(solid || filled) drawPath(path,color)
            if(!solid) drawPath(path,color,style=Stroke(1.7f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}

// ---- Controls ------------------------------------------------------------------------------

@Composable internal fun pressure(source: MutableInteractionSource): State<Float> {
    val pressed by source.collectIsPressedAsState()
    return animateFloatAsState(if(pressed) 1f else 0f,Springs.press,label="press")
}
/** Shrinks to 97 % under a finger, lifts a ring when a keyboard is on it. */
internal fun Modifier.pressable(source: MutableInteractionSource,press: State<Float>,radius: Dp): Modifier = composed {
    val focused by source.collectIsFocusedAsState()
    val calm=LocalLook.current.calm
    graphicsLayer { val s=if(calm) 1f else 1f-.03f*press.value; scaleX=s; scaleY=s }
        .drawWithContent {
            drawContent()
            if(focused) drawRoundRect(Accent,cornerRadius=CornerRadius(radius.toPx()),style=Stroke(2.dp.toPx()))
        }
}

/** 44 dp to see, 48 dp to hit. */
@Composable internal fun RoundButton(icon: String,label: String,source: Backdrop?,modifier: Modifier=Modifier,selected: Boolean=false,tint: Float=.15f,onClick: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    val feel=LocalHapticFeedback.current
    val place=rememberPlace()
    Box(modifier.size(48.dp).clickable(touch,null,role=Role.Button,onClickLabel=label) { place.mark(); feel.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
        .semantics { contentDescription=label; if(selected) this.selected=true },contentAlignment=Alignment.Center) {
        Box(Modifier.place(place).size(44.dp).pressable(touch,press,22.dp).glass(source,22.dp,tint,.46f) { press.value },contentAlignment=Alignment.Center) {
            Glyph(icon,color=Ink,size=21.dp,filled=selected)
        }
    }
}

@Composable internal fun GlassAction(label: String,modifier: Modifier=Modifier,icon: String?=null,source: Backdrop?=null,tint: Float=.45f,enabled: Boolean=true,height: Dp=64.dp,color: Color=Ink,onClick: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    val feel=LocalHapticFeedback.current
    val place=rememberPlace()
    Row(modifier.place(place).heightIn(min=height).pressable(touch,press,height/2).glass(source,height/2,if(enabled) tint else 0f) { press.value }
        .clickable(touch,null,enabled=enabled,role=Role.Button) { place.mark(); feel.performHapticFeedback(HapticFeedbackType.ContextClick); onClick() }
        .padding(horizontal=20.dp,vertical=10.dp),
        horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically) {
        val shade=if(enabled) color else Quiet
        if(icon!=null) Glyph(icon,color=shade,size=20.dp)
        Text(label,color=shade,style=Type.text(620),textAlign=TextAlign.Center)
    }
}

@Composable internal fun TextAction(label: String,modifier: Modifier=Modifier,enabled: Boolean=true,icon: String?=null,color: Color=Ink,trailing: String?=null,onClick: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    val place=rememberPlace()
    Row(modifier.place(place).heightIn(min=48.dp).pressable(touch,press,14.dp).clickable(touch,null,enabled=enabled,role=Role.Button) { place.mark(); onClick() },
        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
        val shade=if(enabled) color else Quiet
        if(icon!=null) Glyph(icon,color=shade,size=19.dp)
        Text(label,Modifier.weight(1f,false),color=shade,style=Type.note(620))
        if(trailing!=null) Glyph(trailing,color=if(enabled) Muted else Quiet,size=16.dp)
    }
}

/** A choice in plain words: the active one is bright and heavier, the others step back. */
@Composable internal fun Words(options: List<String>,selected: Int,label: String,modifier: Modifier=Modifier,onLight: Boolean=false,onSelect: (Int)->Unit) {
    val feel=LocalHapticFeedback.current
    Row(modifier.offset(x=(-13).dp).selectableGroup().semantics { contentDescription=label }) {
        options.forEachIndexed { index,name ->
            val on=index==selected
            val shade by animateColorAsState(if(on) Ink else if(onLight) Softened else if(LocalLook.current.contrast) Muted else Resting,tween(200),label="word")
            Box(Modifier.heightIn(min=48.dp).clip(RoundedCornerShape(14.dp)).selectable(on,role=Role.Tab) {
                if(!on) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(index) }
            }.padding(horizontal=13.dp),contentAlignment=Alignment.Center) {
                // The heavier cut reserves its width, so neighbours never move.
                Text(name,Modifier.alpha(0f).clearAndSetSemantics {},style=Type.text(620),maxLines=1)
                Text(name,color=shade,style=Type.text(if(on) 620 else 550),maxLines=1)
            }
        }
    }
}

@Composable internal fun Knob(on: Boolean) { val look=LocalLook.current; val place by animateFloatAsState(if(on) 1f else 0f,look.of(Springs.switch),label="knob"); Knob({ place }) { 0f } }
@Composable internal fun Knob(at: ()->Float,press: ()->Float) {
    val look=LocalLook.current
    Canvas(Modifier.size(64.dp,34.dp)) {
        val place=at()
        val on=place.coerceIn(0f,1f)
        drawRoundRect(lerp(tone.off,if(tone.bright) tone.accent else tone.chosen,on),cornerRadius=CornerRadius(17.dp.toPx()))
        if(look.contrast) drawRoundRect(Muted,cornerRadius=CornerRadius(17.dp.toPx()),style=Stroke(1.dp.toPx()))
        val w=(34+6*press()).dp.toPx(); val inset=4.dp.toPx()
        drawRoundRect(lerp(tone.knob,if(tone.bright) tone.raised else Ink,on),Offset(inset+(size.width-inset*2-w)*place,inset),Size(w,26.dp.toPx()),CornerRadius(13.dp.toPx()))
    }
}
@Composable internal fun SwitchRow(title: String,checked: Boolean,modifier: Modifier=Modifier,sub: String="",enabled: Boolean=true,change: (Boolean)->Unit) {
    val feel=LocalHapticFeedback.current
    val look=LocalLook.current
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    val density=LocalDensity.current
    var drag by remember { mutableStateOf<Float?>(null) }
    val place by animateFloatAsState(drag ?: if(checked) 1f else 0f,if(drag!=null) snap() else look.of(Springs.switch),label="switch")
    fun set(value: Boolean) {
        feel.performHapticFeedback(if(value) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        change(value)
    }
    Row(modifier.fillMaxWidth().heightIn(min=if(sub.isEmpty()) 60.dp else 68.dp)
        .draggable(rememberDraggableState { delta -> drag=((drag ?: place)+delta/with(density) { 22.dp.toPx() }).coerceIn(0f,1f) },
            Orientation.Horizontal,enabled=enabled,onDragStopped={ val on=(drag ?: 0f)>.5f; drag=null; if(on!=checked) set(on) })
        .toggleable(checked,touch,null,enabled,Role.Switch) { set(it) }.padding(vertical=10.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title,color=if(enabled) Ink else Quiet,style=Type.text(620))
            if(sub.isNotEmpty()) Text(sub,color=Muted,style=Type.note())
        }
        Knob({ place },{ press.value })
    }
}

/** A window of light, a slim handle, the dark rest. Every slider carries its own seed. */
@Composable internal fun StillSlider(label: String,value: Float,steps: Int,shown: String,seed: Float,labs: Labs,modifier: Modifier=Modifier,change: (Float)->Unit) {
    val feel=LocalHapticFeedback.current
    val look=LocalLook.current
    val touch=remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    var held by remember { mutableStateOf<Float?>(null) }
    val at by animateFloatAsState(held ?: value,if(held!=null) snap() else look.of(Springs.slider),label="slider")
    val grip by animateFloatAsState(if(held!=null) 1f else 0f,Springs.press,label="grip")
    val now by rememberUpdatedState(value)
    val send by rememberUpdatedState(change)
    fun near(v: Float)=((v*steps).roundToInt()/steps.toFloat()).coerceIn(0f,1f)
    fun put(v: Float) { val n=near(v); if(n!=now) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); send(n) } }
    val light=rememberLight()
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.clearAndSetSemantics {}) {
            Text(label,Modifier.weight(1f),color=Ink,style=Type.text(620))
            Text(shown,color=Muted,style=Type.note())
        }
        Canvas(Modifier.fillMaxWidth().height(56.dp)
            .semantics(mergeDescendants=true) {
                contentDescription=label; stateDescription=shown
                progressBarRangeInfo=ProgressBarRangeInfo(value,0f..1f,steps-1)
                setProgress { put(it); true }
            }
            .onKeyEvent { e ->
                val step=when(e.key) { Key.DirectionRight,Key.DirectionUp -> 1; Key.DirectionLeft,Key.DirectionDown -> -1; else -> 0 }
                if(step==0 || e.type!=KeyEventType.KeyDown) false else { put(now+step/steps.toFloat()); true }
            }.focusable(interactionSource=touch)
            .pointerInput(steps) {
                awaitEachGesture {
                    val down=awaitFirstDown()
                    val slop=awaitHorizontalTouchSlopOrCancellation(down.id) { change,_ -> change.consume() }
                    if(slop==null) {
                        // A tap anywhere on the strip counts, a vertical scroll does not.
                        val up=currentEvent.changes.firstOrNull { it.id==down.id }
                        if(up!=null && !up.pressed && !up.isConsumed && (up.position-down.position).getDistance()<viewConfiguration.touchSlop) put(up.position.x/size.width)
                    } else {
                        fun follow(x: Float) { held=(x/size.width).coerceIn(0f,1f); put(held!!) }
                        follow(slop.position.x)
                        try { horizontalDrag(slop.id) { it.consume(); follow(it.position.x) } } finally { held=null }
                    }
                }
            }) {
            val bar=38.dp.toPx(); val top=(size.height-bar)/2; val gap=5.dp.toPx(); val handle=4.dp.toPx()
            val x=(at*size.width).coerceIn(14.dp.toPx(),size.width-10.dp.toPx())
            light(Rect(0f,top,x-gap,top+bar),Beam(labs,seed,quiet=0f,grain=look.grain,top=12.dp.toPx().coerceAtMost((x-gap)/2),bottom=12.dp.toPx().coerceAtMost((x-gap)/2),contrast=look.contrast))
            val from=x+handle+gap
            if(from<size.width-4) drawPath(Path().apply { addRoundRect(RoundRect(Rect(from,top,size.width,top+bar),
                CornerRadius(6.dp.toPx()),CornerRadius(12.dp.toPx()),CornerRadius(12.dp.toPx()),CornerRadius(6.dp.toPx()))) },Recess)
            val h=44.dp.toPx()*(1+.12f*grip)
            drawRoundRect(if(focused) Accent else Ink,Offset(x,(size.height-h)/2),Size(handle,h),CornerRadius(2.dp.toPx()))
        }
    }
}

@Composable internal fun RowLink(title: String,sub: String="",modifier: Modifier=Modifier,line: Boolean=false,leading: (@Composable ()->Unit)?=null,trailing: (@Composable ()->Unit)?=null,arrow: String?="chevron",color: Color=Ink,chosen: Boolean?=null,enabled: Boolean=true,onClick: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    Column(modifier.fillMaxWidth()) {
        if(line) FineLine()
        val place=rememberPlace()
        Row(Modifier.place(place).fillMaxWidth().heightIn(min=if(sub.isEmpty()) 60.dp else 68.dp).pressable(touch,press,14.dp)
            .clickable(touch,null,enabled=enabled,role=if(chosen==null) Role.Button else Role.RadioButton) { place.mark(); onClick() }.semantics { if(chosen!=null) selected=chosen }.padding(vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title,color=if(enabled) color else Quiet,style=Type.text(620))
                if(sub.isNotEmpty()) Text(sub,color=Muted,style=Type.note())
            }
            trailing?.invoke()
            if(chosen==true) Glyph("check",color=Accent,size=20.dp) else if(chosen==null && arrow!=null) Glyph(arrow,color=Muted,size=18.dp)
        }
    }
}

/** Label above, text on a recessed strip, help or fault right below. */
@Composable internal fun Field(value: String,change: (String)->Unit,label: String,modifier: Modifier=Modifier,help: String="",fault: String="",keyboard: KeyboardOptions=KeyboardOptions.Default,masked: VisualTransformation=VisualTransformation.None,single: Boolean=true,hint: String=tr("Hier tippen"),done: (()->Unit)?=null,trailing: (@Composable ()->Unit)?=null) {
    val touch=remember { MutableInteractionSource() }
    val focused by touch.collectIsFocusedAsState()
    Column(modifier.fillMaxWidth().padding(vertical=7.dp)) {
        Text(label,Modifier.padding(bottom=6.dp).clearAndSetSemantics {},color=Muted,style=Type.note(550))
        BasicTextField(value,change,Modifier.fillMaxWidth().semantics { contentDescription=label; if(fault.isNotEmpty()) error(fault) },singleLine=single,textStyle=Type.text().copy(color=Ink),
            cursorBrush=SolidColor(Accent),keyboardOptions=keyboard,keyboardActions=androidx.compose.foundation.text.KeyboardActions(onDone=done?.let { act -> { act() } }),visualTransformation=masked,interactionSource=touch,decorationBox={ inner ->
                Row(Modifier.fillMaxWidth().heightIn(min=54.dp).clip(RoundedCornerShape(14.dp)).background(Recess)
                    .border(if(focused || fault.isNotEmpty()) 1.5.dp else 1.dp,if(fault.isNotEmpty()) Fault else if(focused) Accent else Quiet.copy(alpha=.55f),RoundedCornerShape(14.dp))
                    .padding(start=16.dp,end=if(trailing==null) 16.dp else 4.dp,top=4.dp,bottom=4.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).padding(vertical=8.dp)) { if(value.isEmpty()) Text(hint,Modifier.clearAndSetSemantics {},color=Quiet,style=Type.text(),maxLines=1,overflow=TextOverflow.Ellipsis); inner() }
                    trailing?.invoke()
                }
            })
        val note=fault.ifEmpty { help }
        if(note.isNotEmpty()) Text(note,Modifier.padding(top=6.dp).semantics { if(fault.isNotEmpty()) liveRegion=LiveRegionMode.Polite },color=if(fault.isNotEmpty()) Fault else Muted,style=Type.note())
    }
}

/** A mood is always a circle. */
@Composable internal fun MoodDot(palette: Int,seed: Float,size: Dp=44.dp,modifier: Modifier=Modifier) =
    LightPatch(labsOf(palette),seed,modifier.size(size),radius=size/2,center=false,level=1.05f)
