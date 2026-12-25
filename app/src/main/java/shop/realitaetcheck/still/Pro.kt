package shop.realitaetcheck.still

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.billingclient.api.*

/** The one thing Still sells: a subscription, because every answer of an AI costs money. Its prices live in the shop, never in the app. */
internal const val PRO_PRODUCT="still_pro"
internal enum class Term(val period: String) { MONTH("P1M"),YEAR("P1Y") }
internal class Plan(val term: Term,val price: String,val token: String)

/** The plain monthly and yearly plan. Trials and discounts are offers of their own and would need words of their own. */
internal fun plansOf(product: ProductDetails?): List<Plan> = product?.subscriptionOfferDetails.orEmpty().filter { it.offerId==null }.mapNotNull { offer ->
    val phase=offer.pricingPhases.pricingPhaseList.lastOrNull() ?: return@mapNotNull null
    Term.entries.firstOrNull { it.period==phase.billingPeriod }?.let { Plan(it,phase.formattedPrice,offer.offerToken) }
}.distinctBy { it.term }.sortedBy { it.term }

/** Google Play behind one small wall. Until the product exists there, [plans] stays empty and nothing can be bought. */
@Stable internal class Shop(context: Context,private val owned: (Boolean)->Unit) : PurchasesUpdatedListener {
    var plans by mutableStateOf(emptyList<Plan>())
        private set
    var asking by mutableStateOf(true)
        private set
    private var product: ProductDetails?=null
    private val client=BillingClient.newBuilder(context.applicationContext).setListener(this)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).build()
    fun open(prices: Boolean=true) {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if(result.responseCode!=BillingClient.BillingResponseCode.OK) { asking=false; return }
                if(prices) {
                    val wanted=QueryProductDetailsParams.newBuilder().setProductList(listOf(QueryProductDetailsParams.Product.newBuilder().setProductId(PRO_PRODUCT).setProductType(BillingClient.ProductType.SUBS).build())).build()
                    client.queryProductDetailsAsync(wanted) { _,found -> product=found.productDetailsList.firstOrNull(); plans=plansOf(product); asking=false }
                }
                restore()
            }
            override fun onBillingServiceDisconnected() { asking=false }
        })
    }
    /** Play only names subscriptions that still run. One that has ended closes Pro again; no answer changes nothing. */
    fun restore() {
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { result,found ->
            if(result.responseCode==BillingClient.BillingResponseCode.OK) take(found,true)
        }
    }
    fun buy(activity: Activity,plan: Plan) {
        val what=product ?: return
        client.launchBillingFlow(activity,BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(what).setOfferToken(plan.token).build())).build())
    }
    override fun onPurchasesUpdated(result: BillingResult,found: MutableList<Purchase>?) { if(result.responseCode==BillingClient.BillingResponseCode.OK) take(found.orEmpty(),false) }
    private fun take(found: List<Purchase>,whole: Boolean) {
        val mine=found.filter { PRO_PRODUCT in it.products && it.purchaseState==Purchase.PurchaseState.PURCHASED }
        mine.filterNot { it.isAcknowledged }.forEach { client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(it.purchaseToken).build()) {} }
        if(mine.isNotEmpty()) owned(true) else if(whole) owned(false)
    }
    fun close() = client.endConnection()
}
/** Turn this on once the subscription exists in the Play Console. Until then nothing that works today is locked. */
internal const val SELLING=false

/** A subscription can end while the app is closed, so whoever has one is looked up once per start. */
@Composable internal fun StillSubscribed(vm: JournalModel) {
    val context=LocalContext.current
    DisposableEffect(Unit) { val shop=Shop(context) { vm.option(Preference.bought,it) }; runCatching { shop.open(prices=false) }; onDispose { runCatching { shop.close() } } }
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
    Gain("question",tr("Persönliche Nachfragen"),tr("Eine KI fragt zu deinem Text nach, bis zu %s Mal am Tag.",AI_PER_DAY))
    Gain("dreams",tr("Traumdeutung"),tr("Eine mögliche Lesart für einen Traum."))
    Gain("turn",tr("Titel, Zusammenfassung, Rückblick"),tr("Auf Wunsch geschrieben, nie von allein."))
}
@Composable private fun ColumnScope.Buy(vm: JournalModel,options: Options) {
    val shop=rememberShop(vm)
    val context=LocalContext.current; val activity=context.activity()
    @Composable fun Manage() = TextAction(tr("Abo verwalten"),Modifier.align(Alignment.CenterHorizontally).padding(top=4.dp),color=Muted) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/account/subscriptions?sku=$PRO_PRODUCT&package=${context.packageName}"))) }
    }
    if(options.bought) { Text(tr("Still Pro ist freigeschaltet. Danke dir."),Modifier.padding(top=12.dp),color=Ink,style=Type.text(620)); Manage(); return }
    Body(tr("Pro ist ein Abo, weil jede KI-Antwort Geld kostet."),Modifier.padding(top=8.dp))
    shop.plans.forEach { plan ->
        GlassAction(when(plan.term) { Term.MONTH -> tr("%s im Monat",plan.price); Term.YEAR -> tr("%s im Jahr",plan.price) },Modifier.fillMaxWidth().padding(top=12.dp),enabled=activity!=null) { activity?.let { shop.buy(it,plan) } }
    }
    if(shop.plans.isNotEmpty()) Body(tr("Verlängert sich automatisch. Jederzeit bei Google Play kündbar."),Modifier.padding(top=10.dp))
    else {
        GlassAction(if(shop.asking) tr("Preis wird geladen …") else tr("Noch nicht erhältlich"),Modifier.fillMaxWidth().padding(top=14.dp),enabled=false) {}
        if(!shop.asking) Body(tr("Bald im Play Store."),Modifier.padding(top=8.dp))
    }
    TextAction(tr("Kauf wiederherstellen"),Modifier.align(Alignment.CenterHorizontally).padding(top=4.dp),color=Muted) { shop.restore() }
    val sheets=LocalSheets.current
    TextAction(tr("Datenschutzerklärung"),Modifier.align(Alignment.CenterHorizontally),color=Muted) { sheets.show(tr("Datenschutzerklärung")) { PrivacyPolicy() } }
}
@Composable internal fun ColumnScope.ProSheet(vm: JournalModel,reason: String,close: ()->Unit) {
    val options by vm.options.collectAsStateWithLifecycle()
    Body(reason,Modifier.padding(bottom=10.dp),color=Ink,style=Type.text())
    Gains()
    Body(tr("Schreiben, Sprechen, Kalender, Sperre und Export bleiben frei."),Modifier.padding(top=8.dp))
    Buy(vm,options)
    TextAction(tr("Bei der freien Version bleiben"),Modifier.align(Alignment.CenterHorizontally),onClick=close)
}
@Composable internal fun ColumnScope.ProPage(vm: JournalModel,options: Options) {
    Title(tr("Still Pro"),Modifier.padding(top=8.dp,bottom=10.dp))
    Body(tr("Schreiben, Sprechen, Kalender, Sperre und Export bleiben frei."),Modifier.padding(bottom=12.dp))
    Gains()
    if(options.walled) Buy(vm,options)
    if(BuildConfig.TESTER) { Section(tr("Zum Testen")); SwitchRow(tr("Bezahlschranke"),options.paywall,sub=if(options.paywall) tr("An: Pro-Funktionen sind gesperrt, bis sie gekauft sind") else tr("Aus: alles ist offen")) { vm.option(Preference.paywall,it) } }
}
