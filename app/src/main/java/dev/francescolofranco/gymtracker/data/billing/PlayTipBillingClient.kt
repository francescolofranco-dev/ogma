package dev.francescolofranco.gymtracker.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class PlayTipBillingClient @Inject constructor(
    @ApplicationContext private val context: Context,
) : TipBillingClient, PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectMutex = Mutex()
    private val productCache = ConcurrentHashMap<String, ProductDetails>()
    private val _events = MutableSharedFlow<TipPurchaseEvent>(extraBufferCapacity = 8)
    override val events: Flow<TipPurchaseEvent> = _events.asSharedFlow()

    private val billingClient: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener(this)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .enableAutoServiceReconnection()
            .build()
    }

    override suspend fun loadProducts(): TipCatalogResult {
        if (!ensureConnected()) return TipCatalogResult.Unavailable

        val productList = TipTier.entries.map { tier ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(tier.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = withContext(Dispatchers.IO) {
            billingClient.queryProductDetails(params)
        }
        val code = result.billingResult.responseCode
        if (code != BillingClient.BillingResponseCode.OK) {
            return if (isUnavailableCode(code)) {
                TipCatalogResult.Unavailable
            } else {
                TipCatalogResult.Error("Couldn't load tip options (${result.billingResult.debugMessage.ifBlank { "error $code" }}).")
            }
        }

        val detailsById = result.productDetailsList
            .orEmpty()
            .associateBy { it.productId }
        detailsById.forEach { (id, details) -> productCache[id] = details }

        val products = TipTier.entries.mapNotNull { tier ->
            val details = detailsById[tier.productId] ?: return@mapNotNull null
            val offer = details.resolveOneTimeOffer() ?: return@mapNotNull null
            TipProduct(
                tier = tier,
                formattedPrice = offer.formattedPrice,
                priceAmountMicros = offer.priceAmountMicros,
            )
        }

        return if (products.isEmpty()) {
            TipCatalogResult.Unavailable
        } else {
            TipCatalogResult.Ready(products)
        }
    }

    override suspend fun launchPurchase(activity: Activity, productId: String): TipPurchaseEvent? {
        var details = productCache[productId]
        if (details == null) {
            loadProducts()
            details = productCache[productId]
        }
        if (details == null) {
            return TipPurchaseEvent.Error("Tip option is unavailable right now.")
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (details.oneTimePurchaseOfferDetails == null) {
            details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken?.let { token ->
                productParamsBuilder.setOfferToken(token)
            }
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val result = withContext(Dispatchers.Main.immediate) {
            billingClient.launchBillingFlow(activity, flowParams)
        }
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> null
            BillingClient.BillingResponseCode.USER_CANCELED -> TipPurchaseEvent.Cancelled
            else -> TipPurchaseEvent.Error("Couldn't start checkout. Please try again.")
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases.orEmpty().forEach { purchase -> handlePurchase(purchase) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _events.tryEmit(TipPurchaseEvent.Cancelled)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch { consumeUnconsumedPurchases() }
                _events.tryEmit(
                    TipPurchaseEvent.Error("Previous tip is still finalizing. Please try again in a moment."),
                )
            }
            else -> {
                _events.tryEmit(
                    TipPurchaseEvent.Error("Couldn't complete the tip. Please try again."),
                )
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                scope.launch {
                    val consumeResult = billingClient.consumePurchase(
                        ConsumeParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build(),
                    )
                    val code = consumeResult.billingResult.responseCode
                    if (code == BillingClient.BillingResponseCode.OK ||
                        code == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
                    ) {
                        val tier = purchase.productsList
                            .firstNotNullOfOrNull { TipTier.fromProductId(it.productId) }
                        _events.tryEmit(TipPurchaseEvent.ThankYou(tier))
                    } else {
                        _events.tryEmit(TipPurchaseEvent.Error("Couldn't complete the tip. Please try again."))
                    }
                }
            }
            Purchase.PurchaseState.PENDING -> {
                _events.tryEmit(TipPurchaseEvent.Pending)
            }
            else -> Unit
        }
    }

    private suspend fun ensureConnected(): Boolean = connectMutex.withLock {
        if (billingClient.isReady) return true

        val connected = suspendCancellableCoroutine { cont ->
            val resumed = AtomicBoolean(false)
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    if (resumed.compareAndSet(false, true) && cont.isActive) {
                        cont.resume(billingResult.responseCode == BillingClient.BillingResponseCode.OK)
                    }
                }

                override fun onBillingServiceDisconnected() {
                    if (resumed.compareAndSet(false, true) && cont.isActive) {
                        cont.resume(false)
                    }
                }
            })
        }
        if (connected) {
            scope.launch { consumeUnconsumedPurchases() }
        }
        return connected
    }

    private suspend fun consumeUnconsumedPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        val result = billingClient.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return

        result.purchasesList
            .filter { purchase ->
                purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    purchase.productsList.any { TipTier.fromProductId(it.productId) != null }
            }
            .forEach { purchase ->
                billingClient.consumePurchase(
                    ConsumeParams.newBuilder()
                        .setPurchaseToken(purchase.purchaseToken)
                        .build(),
                )
            }
    }

    private fun ProductDetails.resolveOneTimeOffer(): ProductDetails.OneTimePurchaseOfferDetails? =
        oneTimePurchaseOfferDetails ?: oneTimePurchaseOfferDetailsList?.firstOrNull()

    private fun isUnavailableCode(code: Int): Boolean =
        code == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ||
            code == BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE ||
            code == BillingClient.BillingResponseCode.NETWORK_ERROR ||
            code == BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED
}
