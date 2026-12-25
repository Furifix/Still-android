package shop.realitaetcheck.still

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.billingclient.api.*

/** The one thing Still sells. Its price lives in the shop, never in the app. */
internal const val PRO_PRODUCT="still_pro"

/** Google Play behind one small wall. Until the product exists there, [price] stays empty and nothing can be bought. */
@Stable internal class Shop(context: Context,private val owned: (Boolean)->Unit) : PurchasesUpdatedListener {
    var price by mutableStateOf<String?>(null)
        private set
    var asking by mutableStateOf(true)
        private set
    private var product: ProductDetails?=null
    private val client=BillingClient.newBuilder(context.applicationContext).setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).build()
    fun open() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if(result.responseCode!=BillingClient.BillingResponseCode.OK) { asking=false; return }
                val wanted=QueryProductDetailsParams.newBuilder().setProductList(listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(PRO_PRODUCT).setProductType(BillingClient.ProductType.INAPP).build())).build()
                client.queryProductDetailsAsync(wanted) { _,found -> product=found.productDetailsList.firstOrNull(); price=product?.oneTimePurchaseOfferDetails?.formattedPrice; asking=false }
                restore()
            }
            override fun onBillingServiceDisconnected() { asking=false }
        })
    }
    fun restore() {
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()) { result,found ->
            if(result.responseCode==BillingClient.BillingResponseCode.OK) take(found,true)
        }
    }
    fun buy(activity: Activity) {
        val what=product ?: return
        client.launchBillingFlow(activity,BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(what).build())).build())
    }
    override fun onPurchasesUpdated(result: BillingResult,found: MutableList<Purchase>?) { if(result.responseCode==BillingClient.BillingResponseCode.OK) take(found.orEmpty(),false) }
    private fun take(found: List<Purchase>,whole: Boolean) {
        val mine=found.filter { PRO_PRODUCT in it.products && it.purchaseState==Purchase.PurchaseState.PURCHASED }
        mine.filterNot { it.isAcknowledged }.forEach { client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(it.purchaseToken).build()) {} }
        if(mine.isNotEmpty()) owned(true) else if(whole) owned(false)
    }
    fun close() = client.endConnection()
}
@Composable private fun rememberShop(vm: JournalModel): Shop {
    val context=LocalContext.current
    val shop=remember { Shop(context) { vm.option(Preference.bought,it) } }
    DisposableEffect(shop) { runCatching { shop.open() }; onDispose { runCatching { shop.close() } } }
    return shop
}
private tailrec fun Context.activity(): Activity?=when(this) { is Activity -> this; is android.content.ContextWrapper -> baseContext.activity(); else -> null }

@Composable private fun Gain(icon: String,title: String,text: String) = Row(Modifier.fillMaxWidth().padding(vertical=11.dp).semantics(mergeDescendants=true) {},horizontalArrangement=Arrangement.spacedBy(16.dp)) {
    Glyph(icon,color=Accent,size=22.dp)
    Column(Modifier.weight(1f)) { Text(title,color=Ink,style=Type.text(620)); Body(text) }
}
@Composable private fun Gains() {
    Gain("question",tr("Persönliche Nachfragen"),tr("Eine KI liest genau den Text, den du ihr gibst, und fragt nach. Bis zu %s Mal am Tag.",AI_PER_DAY))
    Gain("letter",tr("Beliebig viele Briefe"),tr("Ohne Pro können %s zugleich verschlossen sein.",FREE_LETTERS))
    Gain("turn",tr("Titel, Zusammenfassung, Rückblick"),tr("Auf Wunsch geschrieben, nie von allein."))
}
@Composable private fun ColumnScope.Buy(vm: JournalModel,options: Options) {
    val shop=rememberShop(vm)
    val activity=LocalContext.current.activity()
    val price=shop.price
    if(options.bought) { Text(tr("Still Pro ist freigeschaltet. Danke dir."),Modifier.padding(top=12.dp),color=Ink,style=Type.text(620)); return }
    GlassAction(if(price!=null) tr("Für %s freischalten",price) else if(shop.asking) tr("Preis wird geladen …") else tr("Noch nicht erhältlich"),Modifier.fillMaxWidth().padding(top=14.dp),enabled=price!=null && activity!=null) { activity?.let(shop::buy) }
    if(price==null && !shop.asking) Body(tr("Still Pro gibt es, sobald die App im Play Store dafür freigegeben ist."),Modifier.padding(top=8.dp))
    TextAction(tr("Kauf wiederherstellen"),Modifier.align(Alignment.CenterHorizontally).padding(top=4.dp),color=Muted) { shop.restore() }
}
@Composable internal fun ColumnScope.ProSheet(vm: JournalModel,reason: String,close: ()->Unit) {
    val options by vm.options.collectAsStateWithLifecycle()
    Body(reason,Modifier.padding(bottom=10.dp),color=Ink,style=Type.text())
    Gains()
    Buy(vm,options)
    TextAction(tr("Bei der freien Version bleiben"),Modifier.align(Alignment.CenterHorizontally),onClick=close)
}
@Composable internal fun ColumnScope.ProPage(vm: JournalModel,options: Options) {
    Title(tr("Still Pro"),Modifier.padding(top=8.dp,bottom=10.dp))
    Body(tr("Schreiben, Sprechen, alle Fragen, Kalender, Sperre und Sicherung sind frei und bleiben es. Pro ist für alle, die weiter gehen wollen."),Modifier.padding(bottom=12.dp))
    Gains()
    if(options.paywall) Buy(vm,options)
    Section(tr("Zum Testen"))
    SwitchRow(tr("Bezahlschranke"),options.paywall,sub=if(options.paywall) tr("An: Pro-Funktionen sind gesperrt, bis sie gekauft sind") else tr("Aus: alles ist offen")) { vm.option(Preference.paywall,it) }
}
