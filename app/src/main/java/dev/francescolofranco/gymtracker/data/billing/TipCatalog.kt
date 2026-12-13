package dev.francescolofranco.gymtracker.data.billing

import android.app.Activity
import kotlinx.coroutines.flow.Flow

enum class TipTier(
    val productId: String,
    val label: String,
    val description: String,
) {
    ESPRESSO("tip_coffee_small", "ESPRESSO", "A quick shot of fuel"),
    COFFEE("tip_coffee_medium", "COFFEE", "A proper cup on you"),
    DOUBLE_SHOT("tip_coffee_large", "DOUBLE SHOT", "Extra support for Ogma"),
    ;

    companion object {
        fun fromProductId(id: String): TipTier? = entries.firstOrNull { it.productId == id }
    }
}

data class TipProduct(
    val tier: TipTier,
    val formattedPrice: String,
    val priceAmountMicros: Long,
)

sealed interface TipCatalogResult {
    data class Ready(val products: List<TipProduct>) : TipCatalogResult
    data object Unavailable : TipCatalogResult
    data class Error(val message: String) : TipCatalogResult
}

sealed interface TipPurchaseEvent {
    data class ThankYou(val tier: TipTier?) : TipPurchaseEvent
    data object Pending : TipPurchaseEvent
    data object Cancelled : TipPurchaseEvent
    data class Error(val message: String) : TipPurchaseEvent
}

interface TipBillingClient {
    val events: Flow<TipPurchaseEvent>
    suspend fun loadProducts(): TipCatalogResult
    suspend fun launchPurchase(activity: Activity, productId: String): TipPurchaseEvent?
}
