@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package shop.realitaetcheck.still

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val German = Locale.forLanguageTag("de-DE")
internal fun LocalDate.formatDe(pattern: String): String = format(DateTimeFormatter.ofPattern(pattern,German))

private val bodyFont = FontFamily(
    Font(R.font.instrument_sans,FontWeight.Normal,variationSettings=FontVariation.Settings(FontVariation.weight(420))),
    Font(R.font.instrument_sans,FontWeight.SemiBold,variationSettings=FontVariation.Settings(FontVariation.weight(620)))
)
internal val editorial = FontFamily(
    Font(R.font.cormorant_garamond,FontWeight.Normal,variationSettings=FontVariation.Settings(FontVariation.weight(530)))
)
internal fun textStyle(size: Int, line: Int = size+7, bold: Boolean = false) =
    TextStyle(fontFamily=bodyFont,fontSize=size.sp,lineHeight=line.sp,fontWeight=if(bold) FontWeight.SemiBold else FontWeight.Normal)
internal fun headlineStyle(size: Int,line: Int = size) =
    TextStyle(fontFamily=editorial,fontSize=size.sp,lineHeight=line.sp,letterSpacing=(-size*.025).sp)
internal val stillTypography = Typography(
    displayLarge=headlineStyle(57,59),displayMedium=headlineStyle(45,48),displaySmall=headlineStyle(36,39),
    headlineLarge=headlineStyle(32,35),headlineMedium=headlineStyle(28,32),headlineSmall=headlineStyle(25,29),
    titleLarge=headlineStyle(28,32),titleMedium=textStyle(16,23,true),titleSmall=textStyle(14,20,true),
    bodyLarge=textStyle(16,24),bodyMedium=textStyle(14,21),bodySmall=textStyle(12,18),
    labelLarge=textStyle(14,20,true),labelMedium=textStyle(12,17,true),labelSmall=textStyle(11,15,true)
)
internal val inkScheme = darkColorScheme(primary=Gold,onPrimary=Color(0xFF20231F),
    background=Paper,surface=Paper,onSurface=Ink,onBackground=Ink,surfaceVariant=Color(0xFF23191E),
    onSurfaceVariant=Muted,outline=Color(0xFF9A858C),error=Color(0xFFFFB4AB))

@Composable internal fun Label(text: String, modifier: Modifier = Modifier,color: Color = Muted) {
    Text(text,modifier,color=color,style=textStyle(11,17,true).copy(letterSpacing=1.85.sp))
}
@Composable internal fun Body(text: String,modifier: Modifier=Modifier,color: Color=Muted,size: Int=14) {
    Text(text,modifier,color=color,style=textStyle(size,size+8))
}
@Composable internal fun Heading(text: String,modifier: Modifier=Modifier,size: Int=41) {
    Text(text,modifier.semantics { heading() },color=Ink,style=headlineStyle(size,size+2))
}
@Composable internal fun FineLine(modifier: Modifier=Modifier) {
    Spacer(modifier.fillMaxWidth().height(1.dp).background(Color(0xFFF2CCD5).copy(alpha=.17f)))
}

private val outlines = mapOf(
    "today" to "M12 2 A10 10 0 1 1 12 22 A10 10 0 0 1 12 2 M2 12 H22",
    "journal" to "M4 19.5 A2.5 2.5 0 0 1 6.5 17 H20 M6.5 2 H20 V22 H6.5 A2.5 2.5 0 0 1 4 19.5 V4.5 A2.5 2.5 0 0 1 6.5 2 Z M8 6 H16 M8 10 H14",
    "reflections" to "M2 12 C5 6 8 4 12 4 C16 4 19 6 22 12 C19 18 16 20 12 20 C8 20 5 18 2 12 Z M12 9 A3 3 0 1 1 12 15 A3 3 0 0 1 12 9",
    "settings" to "M4 7 H20 M4 17 H20 M8 4 V10 M16 14 V20",
    "pen" to "M12 20 H21 M16.5 3.5 A2.12 2.12 0 0 1 19.5 6.5 L9 17 L4 18 L5 13 Z",
    "mic" to "M9 10 V5 A3 3 0 0 1 15 5 V10 A3 3 0 0 1 9 10 Z M5 10 A7 7 0 0 0 19 10 M12 17 V22 M8 22 H16",
    "check" to "M4 12 L9 17 L20 6",
    "arrow" to "M4 12 H20 M13 5 L20 12 L13 19",
    "back" to "M20 12 H4 M11 5 L4 12 L11 19",
    "chevron" to "M9 6 L15 12 L9 18",
    "calendar" to "M6 3 V7 M18 3 V7 M3 10 H21 M5 5 H19 Q21 5 21 7 V19 Q21 21 19 21 H5 Q3 21 3 19 V7 Q3 5 5 5 Z",
    "search" to "M10 3 A7 7 0 1 1 10 17 A7 7 0 0 1 10 3 M15 15 L21 21",
    "bookmark" to "M6 4 Q6 3 8 3 H16 Q18 3 18 5 V21 L12 17 L6 21 Z",
    "trash" to "M3 6 H21 M8 6 V4 H16 V6 M6 6 L7 21 H17 L18 6 M10 10 V17 M14 10 V17",
    "close" to "M6 6 L18 18 M6 18 L18 6",
    "stop" to "M7 5 H17 Q19 5 19 7 V17 Q19 19 17 19 H7 Q5 19 5 17 V7 Q5 5 7 5 Z",
    "lock" to "M5 10 H19 Q20 10 20 12 V19 Q20 21 18 21 H6 Q4 21 4 19 V12 Q4 10 5 10 Z M8 10 V7 A4 4 0 0 1 16 7 V10",
    "plus" to "M12 5 V19 M5 12 H19",
    "focus" to "M8 3 H3 V8 M16 3 H21 V8 M21 16 V21 H16 M8 21 H3 V16",
    "orbit" to "M12 2 C13 8 16 11 22 12 C16 13 13 16 12 22 C11 16 8 13 2 12 C8 11 11 8 12 2 Z"
)
@Composable internal fun Glyph(id: String, modifier: Modifier=Modifier, color: Color=Ink, solid: Boolean=false) {
    val parsed = remember(id) { PathParser().parsePathString(outlines.getValue(id)).toPath() }
    Canvas(modifier.size(21.dp).clearAndSetSemantics {}) {
        scale(size.width/24f,size.height/24f,Offset.Zero) {
            if(solid) drawPath(parsed,color.copy(alpha=.31f))
            drawPath(parsed,color,style=Stroke(1.65f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}

@Composable
internal fun IconAction(icon: String,label: String,modifier: Modifier=Modifier,selected: Boolean=false,enabled: Boolean=true,onClick: ()->Unit) {
    Box(modifier.size(48.dp).clip(CircleShape).clickable(enabled=enabled,role=Role.Button,onClick=onClick)
        .semantics { contentDescription=label },contentAlignment=Alignment.Center) {
        Glyph(icon,color=if(selected) Gold else if(enabled) Ink else Muted.copy(alpha=.5f),solid=selected)
    }
}

@Composable
internal fun TextAction(label: String, modifier: Modifier=Modifier, enabled: Boolean=true, icon: String?=null, onClick: ()->Unit) {
    Row(modifier.defaultMinSize(minHeight=48.dp).clip(RoundedCornerShape(14.dp))
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=10.dp),
        horizontalArrangement=Arrangement.spacedBy(9.dp),verticalAlignment=Alignment.CenterVertically) {
        if(icon!=null) Glyph(icon,Modifier.size(17.dp),if(enabled) Gold else Muted.copy(alpha=.5f))
        Text(label,color=if(enabled) Gold else Muted.copy(alpha=.5f),style=textStyle(13,19,true))
    }
}

@Composable
internal fun Primary(label: String,icon: String,modifier: Modifier=Modifier,reduced: Boolean=false,enabled: Boolean=true,onClick: ()->Unit) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if(pressed && !reduced) .97f else 1f,
        spring(dampingRatio=.86f,stiffness=650f),label="button")
    val shade=if(enabled) Gold else Gold.copy(alpha=.5f)
    Row(modifier.scale(scale).defaultMinSize(minHeight=54.dp).clip(RoundedCornerShape(17.dp))
        .background(shade).clickable(enabled=enabled,interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
        .padding(horizontal=19.dp,vertical=10.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
        Glyph(icon,Modifier.size(18.dp),Color(0xFF271819))
        Spacer(Modifier.width(10.dp))
        Text(label,color=Color(0xFF271819),style=textStyle(14,20,true))
    }
}

@Composable
internal fun WritingAction(a: Atmosphere,label: String,modifier: Modifier,reduced: Boolean,enabled: Boolean,onClick: ()->Unit) {
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val pressure=animateFloatAsState(if(pressed && !reduced) 1f else 0f,
        spring(dampingRatio=.86f,stiffness=550f),label="writing lens")
    val color=if(enabled) Ink else Muted
    val shape=RoundedCornerShape(22.dp)
    Glass(a,modifier.scale(1f-.024f*pressure.value),radius=22.dp,press=pressure) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight=62.dp)
            .clip(shape).background(Gold.copy(alpha=if(enabled) .11f else .03f))
            .clickable(enabled=enabled, interactionSource=source, indication=null, role=Role.Button, onClick=onClick)
            .padding(horizontal=16.dp,vertical=10.dp),
            horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Glyph("pen",Modifier.size(19.dp),color=Gold)
            Text(label,Modifier.weight(1f),color=color,style=textStyle(15,21,true))
            Glyph("chevron",Modifier.size(16.dp),color=color)
        }
    }
}

@Composable
internal fun LensAction(a: Atmosphere,icon: String,label: String,reduced: Boolean, enabled: Boolean=true, onClick: ()->Unit) {
    val source=remember { MutableInteractionSource() }
    val pressing by source.collectIsPressedAsState()
    val progress=animateFloatAsState(if(pressing && !reduced) 1f else 0f,
        spring(dampingRatio=.85f,stiffness=550f),label="lens")
    Glass(a,Modifier.size(54.dp).scale(1f-.035f*progress.value),radius=18.dp,press=progress) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
            .clickable(enabled=enabled,interactionSource=source,indication=null,role=Role.Button,onClick=onClick)
            .semantics { contentDescription=label },contentAlignment=Alignment.Center) { Glyph(icon) }
    }
}
