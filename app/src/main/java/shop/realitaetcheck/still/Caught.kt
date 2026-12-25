package shop.realitaetcheck.still

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.*

// A light can be caught from a photo. Only three hues are kept, packed into the number that names a palette.
// How bright each of them may be stays Still's own business, so words remain readable on every one.

private const val CAUGHT = 1 shl 30
internal fun isCaught(palette: Int)=palette>=CAUGHT
/** What a stored number may be: one of the palettes, or a caught light. */
internal fun paletteFrom(stored: Int)=if(isCaught(stored)) stored else stored.coerceIn(palettes.indices)
internal fun paletteName(palette: Int)=if(isCaught(palette)) tr("Eingefangenes Licht") else tr(palettes[palette.coerceIn(palettes.indices)].name)

/** A colour of the photo, and where in it, from 0 to 1. */
internal class Spot(val x: Float,val y: Float,val color: Int)
internal class Catch(val palette: Int,val spots: List<Spot>)

private const val CHROMA_STEP = .025f
private fun pack(colors: List<FloatArray>): Int = colors.foldIndexed(CAUGHT) { i,all,c ->
    val hue=((atan2(c[2],c[1])/(2*PI.toFloat())+1f)%1f*64f).roundToInt()%64
    val chroma=(hypot(c[1],c[2])/CHROMA_STEP).roundToInt().coerceIn(0,7)
    all or ((hue shl 3 or chroma) shl i*9)
}
private val opened=ConcurrentHashMap<Int,Labs>()
internal fun caughtLabs(palette: Int): Labs {
    if(opened.size>400) opened.clear()
    return opened.getOrPut(palette) {
        val v=FloatArray(18)
        // Shadow, deep, mid, warm, light, ground: from which hue, how bright, how much colour at most.
        val roles=arrayOf(floatArrayOf(0f,.15f,.6f,.04f),floatArrayOf(0f,.31f,1.2f,.11f),floatArrayOf(1f,.48f,1.25f,.16f),floatArrayOf(2f,.69f,1.2f,.15f),floatArrayOf(2f,.86f,.8f,.09f),floatArrayOf(0f,.14f,.5f,.03f))
        roles.forEachIndexed { i,r ->
            val bits=palette shr r[0].toInt()*9 and 511
            val hue=(bits shr 3)/64f*2*PI.toFloat(); val chroma=min((bits and 7)*CHROMA_STEP*r[2],r[3])
            v[i*3]=r[1]; v[i*3+1]=chroma*cos(hue); v[i*3+2]=chroma*sin(hue)
        }
        Labs(v)
    }
}

/** The three colours that carry a picture, from dark to light. Colourful places count more than grey ones. */
internal fun catchLight(pixels: IntArray,width: Int): Catch {
    require(pixels.isNotEmpty())
    val labs=Array(pixels.size) { toLab(pixels[it].toLong() and 0xFFFFFFFFL) }
    val weight=FloatArray(labs.size) { .03f+hypot(labs[it][1],labs[it][2]) }
    val order=labs.indices.sortedBy { labs[it][0] }
    var centres=List(3) { labs[order[((it+.5f)/3f*order.size).toInt()]].copyOf() }
    repeat(8) {
        val sum=List(3) { FloatArray(4) }
        labs.forEachIndexed { i,c ->
            val k=(0..2).minBy { apart(c,centres[it]) }
            for(j in 0..2) sum[k][j]+=c[j]*weight[i]; sum[k][3]+=weight[i]
        }
        centres=centres.mapIndexed { k,old -> if(sum[k][3]>0f) FloatArray(3) { sum[k][it]/sum[k][3] } else old }
    }
    centres=centres.sortedBy { it[0] }
    val height=max(1,pixels.size/width)
    val taken=ArrayList<Int>()
    // Of all places with that colour, one near the middle and away from the others: that is where somebody looks.
    fun off(i: Int,x: Float,y: Float)=hypot((i%width+.5f)/width-x,(i/width+.5f)/height-y)
    return Catch(pack(centres),centres.map { c ->
        val i=labs.indices.minBy { i -> apart(labs[i],c)+.012f*off(i,.5f,.5f)+taken.sumOf { t -> max(0f,.3f-off(i,(t%width+.5f)/width,(t/width+.5f)/height)).toDouble() }.toFloat()*.08f }
        taken+=i
        Spot((i%width+.5f)/width,(i/width+.5f)/height,pixels[i])
    })
}
private fun apart(a: FloatArray,b: FloatArray): Float { val l=a[0]-b[0]; val x=a[1]-b[1]; val y=a[2]-b[2]; return .5f*l*l+3f*(x*x+y*y) }
internal fun catchLight(photo: Bitmap): Catch {
    val small=Bitmap.createScaledBitmap(photo.takeIf { it.config!=Bitmap.Config.HARDWARE } ?: photo.copy(Bitmap.Config.ARGB_8888,false),48,48,true)
    return catchLight(IntArray(48*48).also { small.getPixels(it,0,48,0,0,48,48) },48)
}

/** Lets tests and films hand in a picture where nobody can hold a camera. */
internal var givenPhoto: Bitmap?=null

@Composable internal fun ColumnScope.CatchLight(current: Int?,release: ()->Unit,take: (Int)->Unit) {
    val context=LocalContext.current; val look=LocalLook.current; val feel=LocalHapticFeedback.current; val scope=rememberCoroutineScope()
    var photo by remember { mutableStateOf(givenPhoto) }
    var caught by remember { mutableStateOf<Catch?>(null) }
    var missed by remember { mutableStateOf(false) }
    val turn=remember { Animatable(0f) }
    LaunchedEffect(photo) {
        val p=photo ?: return@LaunchedEffect
        turn.snapTo(0f); missed=false
        caught=withContext(Dispatchers.Default) { catchLight(p) }
        if(look.calm) turn.snapTo(1f) else { turn.animateTo(1f,tween(2600,delayMillis=250,easing=LinearEasing)) }
        feel.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { it?.let { p -> photo=p } }
    val album=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if(uri!=null) scope.launch {
        val read=withContext(Dispatchers.IO) { runCatching { smallPhoto(context,uri) }.getOrNull() }
        if(read==null) missed=true else photo=read
    } }
    fun choose() { runCatching { album.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.onFailure { missed=true } }
    val lens=remember { Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(context.packageManager)!=null }
    val p=photo; val c=caught
    if(p==null) {
        Body(tr("Still behält nur die Farben, nie das Foto."),Modifier.padding(bottom=16.dp),style=Type.text())
        if(lens) GlassAction(tr("Fotografieren"),Modifier.fillMaxWidth(),"camera") { runCatching { camera.launch(null) }.onFailure { choose() } }
        GlassAction(tr("Foto auswählen"),Modifier.fillMaxWidth().padding(top=if(lens) 10.dp else 0.dp),"image",tint=if(lens) .15f else .45f) { choose() }
        if(current!=null) TextAction(tr("Wieder der Stimmung folgen"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=release)
    } else {
        Melt(p,c,{ turn.value },Modifier.fillMaxWidth().aspectRatio(1f))
        GlassAction(tr("Dieses Licht nehmen"),Modifier.fillMaxWidth().padding(top=16.dp),enabled=c!=null) { c?.let { take(it.palette) } }
        TextAction(tr("Anderes Foto"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp)) { photo=null; caught=null }
    }
    if(missed) Text(tr("Dieses Bild ließ sich nicht öffnen."),Modifier.padding(top=10.dp).semantics { liveRegion=LiveRegionMode.Polite },color=Fault,style=Type.note(550))
}
private fun smallPhoto(context: Context,uri: Uri)=ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)) { d,info,_ ->
    val k=720f/max(info.size.width,info.size.height); if(k<1f) d.setTargetSize(max(1,(info.size.width*k).roundToInt()),max(1,(info.size.height*k).roundToInt()))
    d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
}

/** The photo gives up three colours, blurs, and what stays is light. */
@Composable internal fun Melt(photo: Bitmap,caught: Catch?,turn: ()->Float,modifier: Modifier=Modifier) {
    val name=tr("Eingefangenes Licht"); val picture=remember(photo) { photo.asImageBitmap() }
    Box(modifier.clip(RoundedCornerShape(28.dp)).background(Recess).semantics { contentDescription=name }) {
        if(caught!=null) LightPatch(labsOf(caught.palette),.42f,Modifier.fillMaxSize(),28.dp,center=false,level=1.05f)
        Image(picture,null,Modifier.fillMaxSize().graphicsLayer {
            val t=ease(turn(),.42f,1f); alpha=1f-ease(turn(),.62f,1f); scaleX=1f+.22f*t; scaleY=scaleX; clip=true
            if(Build.VERSION.SDK_INT>=31 && t>0f) renderEffect=BlurEffect(t*46.dp.toPx()+.1f,t*46.dp.toPx()+.1f,TileMode.Clamp)
        },contentScale=ContentScale.Crop)
        if(caught!=null) Canvas(Modifier.fillMaxSize()) { caught.spots.forEachIndexed { i,s ->
            val on=ease(turn(),.04f+.1f*i,.2f+.1f*i); val off=ease(turn(),.5f,.8f)
            if(on>0f && off<1f) {
                // The picture is cropped to fill the square, and its places move along with it.
                val k=max(size.width/photo.width,size.height/photo.height)
                val at=Offset(size.width/2+(s.x-.5f)*photo.width*k,size.height/2+(s.y-.5f)*photo.height*k)
                val edge=30.dp.toPx(); val here=Offset(at.x.coerceIn(edge,size.width-edge),at.y.coerceIn(edge,size.height-edge))
                val r=(22.dp.toPx())*on*(1f+off*1.6f)
                drawCircle(Color(s.color),r,here,alpha=1f-off); drawCircle(Color.White,r,here,alpha=(1f-off)*.95f,style=Stroke(2.5.dp.toPx()))
            }
        } }
    }
}
private fun ease(t: Float,from: Float,to: Float): Float { val x=((t-from)/(to-from)).coerceIn(0f,1f); return x*x*(3f-2f*x) }

/** A month as nothing but light. No number of entries, no word of them. */
@Composable internal fun ColumnScope.ShareMonth(month: YearMonth,notes: List<Note>,personal: Personal) {
    val context=LocalContext.current; val scope=rememberCoroutineScope(); val layer=androidx.compose.ui.graphics.rememberGraphicsLayer()
    var failed by remember { mutableStateOf(false) }
    val title=month.atDay(1).titleDe("MMMM yyyy")
    Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max=270.dp).fillMaxWidth(.78f).aspectRatio(9f/16f).clip(RoundedCornerShape(24.dp)).semantics(mergeDescendants=true) { contentDescription=title }) {
        // Laid out at 1080 by 1920 whatever the screen, then shown smaller.
        CompositionLocalProvider(LocalDensity provides Density(3f,1f)) {
            MonthCard(month,notes,personal,Modifier.layout { m,box ->
                val w=1080; val h=1920; val placed=m.measure(Constraints.fixed(w,h)); val k=box.maxWidth/w.toFloat()
                layout(box.maxWidth,(h*k).roundToInt()) { placed.placeWithLayer(0,0) { scaleX=k; scaleY=k; transformOrigin=TransformOrigin(0f,0f) } }
            }.drawWithContent { layer.record { this@drawWithContent.drawContent() }; drawLayer(layer) })
        }
    }
    GlassAction(tr("Bild teilen"),Modifier.fillMaxWidth().padding(top=18.dp),"share") { scope.launch {
        failed=runCatching { sendPicture(context,layer.toImageBitmap().asAndroidBitmap(),title) }.isFailure
    } }
    if(failed) Text(tr("Das Bild ließ sich nicht erstellen."),Modifier.padding(top=10.dp).semantics { liveRegion=LiveRegionMode.Polite },color=Fault,style=Type.note(550))
}
@Composable internal fun MonthCard(month: YearMonth,notes: List<Note>,personal: Personal,modifier: Modifier=Modifier) {
    val days=remember(month,notes) { notes.filter { YearMonth.from(LocalDate.parse(it.day))==month }.groupBy { LocalDate.parse(it.day).dayOfMonth } }
    val lead=month.atDay(1).dayOfWeek.value-1; val rows=ceil((lead+month.lengthOfMonth())/7f).toInt()
    val night=Color(0xFF050304); val words=Color(0xFFFBF3EE)
    // The colour the month had most often lights the picture from below.
    val main=remember(days,personal) { days.values.map { personal.colorOf(it.first()) }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key }
    Box(modifier.background(night)) {
    if(main!=null) LightPatch(labsOf(main),.38f,Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.5f).drawWithContent { drawContent(); drawRect(Brush.verticalGradient(0f to night,.75f to night.copy(alpha=0f))) },0.dp,crop=false,center=false,level=1.05f)
    Column(Modifier.fillMaxSize().padding(horizontal=26.dp).padding(bottom=54.dp),verticalArrangement=Arrangement.Center) {
        Text(month.atDay(1).titleDe("MMMM"),Modifier.padding(bottom=26.dp),color=words,style=titleStyle(46,52),maxLines=1)
        for(r in 0 until rows) Row(Modifier.padding(bottom=6.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) { for(i in 0..6) {
            val d=r*7+i-lead+1; val note=days[d]?.firstOrNull()
            Box(Modifier.weight(1f).aspectRatio(.82f)) {
                if(note!=null) LightPatch(labsOf(personal.colorOf(note)),.17f+.61f*((d*37)%23)/23f,Modifier.fillMaxSize(),12.dp)
                else if(d in 1..month.lengthOfMonth()) Box(Modifier.fillMaxSize().background(words.copy(alpha=.07f),RoundedCornerShape(12.dp)))
            }
        } }
    }
    Text("Still",Modifier.align(Alignment.BottomStart).padding(start=26.dp,bottom=40.dp),color=words,style=Type.text(620))
    }
}
private suspend fun sendPicture(context: Context,picture: Bitmap,title: String) {
    val file=withContext(Dispatchers.IO) {
        val folder=File(context.cacheDir,"shared").apply { deleteRecursively(); mkdirs() }
        File(folder,"still.png").also { f -> f.outputStream().use { check((if(picture.config==Bitmap.Config.HARDWARE) picture.copy(Bitmap.Config.ARGB_8888,false) else picture).compress(Bitmap.CompressFormat.PNG,100,it)) } }
    }
    val uri=FileProvider.getUriForFile(context,context.packageName+".pictures",file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData=ClipData.newRawUri(title,uri) },title))
}
