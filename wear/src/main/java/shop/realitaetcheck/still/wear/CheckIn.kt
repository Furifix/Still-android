package shop.realitaetcheck.still.wear

import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.wear.compose.foundation.rotary.*
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import java.time.LocalDate
import java.util.UUID
import kotlin.math.*

/** The names under which the phone keeps them, and the light of each. */
internal enum class Mood(val stored: String,val label: Int,val deep: Long,val mid: Long,val warm: Long,val light: Long) {
    CALM("Ruhig",R.string.calm,0xFF16245C,0xFF3E3E8C,0xFF8F63A8,0xFFE8A6BC),
    LIGHT("Leicht",R.string.light,0xFF5A2A48,0xFFB5546A,0xFFEE8F68,0xFFFFC79B),
    AWAKE("Wach",R.string.awake,0xFF0C4038,0xFF2C7A62,0xFFA9B050,0xFFFFE48A),
    HEAVY("Schwer",R.string.heavy,0xFF141C3A,0xFF2A2F5C,0xFF4E4F80,0xFF8C88B0),
    RESTLESS("Unruhig",R.string.restless,0xFF4A0C3A,0xFF9A1440,0xFFE0452E,0xFFFFA24F),
    MIXED("Gemischt",R.string.mixed,0xFF33225C,0xFF7A3A78,0xFFD26A78,0xFFFFB59A)
}
private val Ink=Color(0xFFFBF4EE)
@OptIn(ExperimentalTextApi::class)
private fun face(size: Int,weight: Int=550)=TextStyle(color=Ink,fontSize=size.sp,lineHeight=(size*1.2f).sp,textAlign=TextAlign.Center,
    fontFamily=FontFamily(Font(R.font.instrument_sans,FontWeight(weight),variationSettings=FontVariation.Settings(FontVariation.weight(weight)))))

/** One feeling, one tap. The watch keeps nothing: it hands the mood to the phone, which seals it. */
class CheckIn : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Watch { mood,done -> send(this,mood,done) } }
    }
}
/** Waits in the system until the phone is near, and the phone takes it out again as soon as it is stored. */
private fun send(context: Context,mood: Mood,done: (Boolean)->Unit) {
    val at=System.currentTimeMillis()
    val item=PutDataMapRequest.create("/still/mood/${UUID.randomUUID()}").apply { dataMap.putString("mood",mood.stored); dataMap.putString("day",LocalDate.now().toString()); dataMap.putLong("at",at) }.asPutDataRequest().setUrgent()
    runCatching {
        Wearable.getDataClient(context).putDataItem(item).addOnFailureListener { done(false) }.addOnSuccessListener {
            Wearable.getNodeClient(context).connectedNodes.addOnSuccessListener { done(it.isNotEmpty()) }.addOnFailureListener { done(false) }
        }
    }.onFailure { done(false) }
}

@Composable internal fun Watch(start: Mood=Mood.CALM,keep: (Mood,(Boolean)->Unit)->Unit) {
    val moods=Mood.entries
    val pager=rememberPagerState(start.ordinal) { moods.size }
    val feel=LocalHapticFeedback.current
    val context=LocalContext.current
    val still=remember { Settings.Global.getFloat(context.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f }
    var kept by rememberSaveable { mutableStateOf<String?>(null) }
    var near by rememberSaveable { mutableStateOf(true) }
    val grown by animateFloatAsState(if(kept!=null) 1f else 0f,if(still) snap() else spring(.8f,180f),label="kept")
    val time by if(still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition("flow").animateFloat(0f,(2*PI).toFloat(),infiniteRepeatable(tween(16000,easing=LinearEasing)),"time")
    val focus=remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    LaunchedEffect(pager) { var first=true; snapshotFlow { pager.currentPage }.collect { if(!first) feel.performHapticFeedback(HapticFeedbackType.SegmentTick); first=false } }
    val where=pager.currentPage+pager.currentPageOffsetFraction
    val a=moods[floor(where).toInt().coerceIn(moods.indices)]; val b=moods[ceil(where).toInt().coerceIn(moods.indices)]; val f=where-floor(where)
    fun mix(of: (Mood)->Long)=lerp(Color(of(a)),Color(of(b)),f)
    val shape=if(LocalConfiguration.current.isScreenRound) androidx.compose.foundation.shape.CircleShape else RectangleShape
    val ask=stringResource(R.string.ask); val keepIt=stringResource(R.string.keep)
    val touch=remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color.Black).drawBehind {
        // The same light as on the phone: it rests low in the round and rises when a mood is kept.
        val r=size.minDimension*(.62f+.5f*grown); val c=Offset(size.width/2+sin(time)*size.width*.05f,size.height*(.98f-.42f*grown)+cos(time)*size.height*.02f)
        drawCircle(Brush.radialGradient(0f to mix(Mood::warm),.38f to mix(Mood::mid),.74f to mix(Mood::deep).copy(alpha=.8f),1f to Color.Transparent,center=c,radius=r*1.25f),r*1.25f,c)
        val l=Offset(c.x+cos(time*2)*size.width*.12f,c.y+size.height*.14f)
        drawCircle(Brush.radialGradient(0f to mix(Mood::light).copy(alpha=.75f),1f to Color.Transparent,center=l,radius=r*.72f),r*.72f,l)
        // The name keeps a calm ground in every light.
        val calm=lerp(Color.Black,mix(Mood::deep),grown.coerceIn(0f,1f)*.8f)
        drawRect(Color.Black.copy(alpha=.3f*grown.coerceIn(0f,1f)))
        drawRect(Brush.radialGradient(0f to calm.copy(alpha=.42f+.36f*grown.coerceIn(0f,1f)),1f to calm.copy(alpha=0f),center=center,radius=size.minDimension*(.42f+.28f*grown)))
    }) {
        if(kept==null) {
            HorizontalPager(pager,Modifier.fillMaxSize().rotaryScrollable(RotaryScrollableDefaults.snapBehavior(pager,rememberPagerSnap(pager)),focus).clickable(touch,null,onClickLabel=keepIt,role=Role.Button) {
                val mood=moods[pager.currentPage]; feel.performHapticFeedback(HapticFeedbackType.Confirm); kept=mood.name; keep(mood) { near=it }
            },beyondViewportPageCount=1) { page ->
                Box(Modifier.fillMaxSize().clip(shape),contentAlignment=Alignment.Center) { BasicText(stringResource(moods[page].label),Modifier.padding(horizontal=14.dp),style=face(28,620),maxLines=1) }
            }
            Column(Modifier.fillMaxSize().padding(vertical=26.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceBetween) {
                BasicText(ask,Modifier.widthIn(max=128.dp),style=face(14))
                Row(Modifier.clearAndSetSemantics {},horizontalArrangement=Arrangement.spacedBy(5.dp)) { moods.indices.forEach { i -> Box(Modifier.size(if(i==pager.currentPage) 14.dp else 5.dp,5.dp).background(Ink.copy(alpha=if(i==pager.currentPage) 1f else .55f),androidx.compose.foundation.shape.CircleShape)) } }
            }
        } else Column(Modifier.fillMaxSize().clickable(touch,null,role=Role.Button,onClickLabel=stringResource(R.string.again)) { kept=null }.padding(horizontal=30.dp).graphicsLayer { alpha=grown.coerceIn(0f,1f) }.semantics { liveRegion=LiveRegionMode.Polite },
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            BasicText(stringResource(R.string.kept),style=face(24,620),maxLines=1)
            BasicText(stringResource(if(near) R.string.sends else R.string.waits),Modifier.padding(top=6.dp),style=face(14))
        }
    }
}
@Composable private fun rememberPagerSnap(pager: PagerState): RotarySnapLayoutInfoProvider=remember(pager) { object : RotarySnapLayoutInfoProvider {
    override val averageItemSize get()=pager.layoutInfo.pageSize.toFloat()
    override val currentItemIndex get()=pager.currentPage
    override val currentItemOffset get()=pager.currentPageOffsetFraction*pager.layoutInfo.pageSize
    override val totalItemCount get()=pager.pageCount
} }
