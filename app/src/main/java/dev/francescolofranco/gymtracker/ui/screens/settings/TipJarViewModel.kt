package dev.francescolofranco.gymtracker.ui.screens.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.francescolofranco.gymtracker.data.billing.TipBillingClient
import dev.francescolofranco.gymtracker.data.billing.TipCatalogResult
import dev.francescolofranco.gymtracker.data.billing.TipProduct
import dev.francescolofranco.gymtracker.data.billing.TipPurchaseEvent
import dev.francescolofranco.gymtracker.data.billing.TipTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TipJarUiState(
    val loading: Boolean = false,
    val products: List<TipProduct> = emptyList(),
    val unavailable: Boolean = false,
    val purchasingProductId: String? = null,
    val completedTier: TipTier? = null,
    val message: String? = null,
    val error: String? = null,
)

class TipJarController(
    private val billingClient: TipBillingClient,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(TipJarUiState())
    val state: StateFlow<TipJarUiState> = _state.asStateFlow()

    init {
        scope.launch {
            billingClient.events.collect(::applyPurchaseEvent)
        }
    }

    fun loadProducts(force: Boolean = false) {
        val current = _state.value
        if (current.loading || (!force && current.products.isNotEmpty())) return

        scope.launch {
            _state.update { it.copy(loading = true, unavailable = false, error = null) }
            when (val result = billingClient.loadProducts()) {
                is TipCatalogResult.Ready -> {
                    _state.update {
                        it.copy(
                            loading = false,
                            products = result.products,
                            unavailable = false,
                            error = null,
                        )
                    }
                }
                TipCatalogResult.Unavailable -> {
                    _state.update {
                        it.copy(
                            loading = false,
                            unavailable = true,
                            error = null,
                        )
                    }
                }
                is TipCatalogResult.Error -> {
                    _state.update {
                        it.copy(
                            loading = false,
                            unavailable = false,
                            error = result.message,
                        )
                    }
                }
            }
        }
    }

    fun purchase(activity: Activity, productId: String) {
        purchase(productId) { billingClient.launchPurchase(activity, productId) }
    }

    internal fun purchase(
        productId: String,
        launch: suspend () -> TipPurchaseEvent?,
    ) {
        if (_state.value.purchasingProductId != null) return

        scope.launch {
            _state.update {
                it.copy(
                    purchasingProductId = productId,
                    error = null,
                    completedTier = null,
                )
            }
            val immediateEvent = launch()
            if (immediateEvent != null) {
                applyPurchaseEvent(immediateEvent)
            }
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null, error = null) }
    }

    fun dismissThankYou() {
        _state.update { it.copy(completedTier = null) }
    }

    private fun applyPurchaseEvent(event: TipPurchaseEvent) {
        when (event) {
            is TipPurchaseEvent.ThankYou -> {
                _state.update {
                    it.copy(
                        purchasingProductId = null,
                        completedTier = event.tier,
                        message = "Thank you for supporting Ogma!",
                        error = null,
                    )
                }
            }
            TipPurchaseEvent.Pending -> {
                _state.update {
                    it.copy(
                        purchasingProductId = null,
                        message = "Your tip is pending — thank you!",
                        error = null,
                    )
                }
            }
            TipPurchaseEvent.Cancelled -> {
                _state.update { it.copy(purchasingProductId = null) }
            }
            is TipPurchaseEvent.Error -> {
                _state.update {
                    it.copy(
                        purchasingProductId = null,
                        error = event.message,
                    )
                }
            }
        }
    }
}

@HiltViewModel
class TipJarViewModel @Inject constructor(
    billingClient: TipBillingClient,
) : ViewModel() {

    private val controller = TipJarController(billingClient, viewModelScope)
    val state: StateFlow<TipJarUiState> = controller.state

    fun loadProducts(force: Boolean = false) = controller.loadProducts(force)

    fun purchase(activity: Activity, productId: String) = controller.purchase(activity, productId)

    fun consumeMessage() = controller.consumeMessage()

    fun dismissThankYou() = controller.dismissThankYou()
}
