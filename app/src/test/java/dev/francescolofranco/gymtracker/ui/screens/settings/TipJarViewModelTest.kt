package dev.francescolofranco.gymtracker.ui.screens.settings

import android.app.Activity
import dev.francescolofranco.gymtracker.data.billing.TipBillingClient
import dev.francescolofranco.gymtracker.data.billing.TipCatalogResult
import dev.francescolofranco.gymtracker.data.billing.TipProduct
import dev.francescolofranco.gymtracker.data.billing.TipPurchaseEvent
import dev.francescolofranco.gymtracker.data.billing.TipTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TipJarViewModelTest {

    private class FakeTipBillingClient : TipBillingClient {
        private val _events = MutableSharedFlow<TipPurchaseEvent>(extraBufferCapacity = 8)
        override val events: Flow<TipPurchaseEvent> = _events.asSharedFlow()

        var loadCalls = 0
        var nextCatalogResult: TipCatalogResult = TipCatalogResult.Ready(
            listOf(
                TipProduct(TipTier.ESPRESSO, "£1.99", 1_990_000L),
                TipProduct(TipTier.COFFEE, "£3.99", 3_990_000L),
                TipProduct(TipTier.DOUBLE_SHOT, "£7.99", 7_990_000L),
            ),
        )

        override suspend fun loadProducts(): TipCatalogResult {
            loadCalls++
            return nextCatalogResult
        }

        override suspend fun launchPurchase(activity: Activity, productId: String): TipPurchaseEvent? = null

        fun emitEvent(event: TipPurchaseEvent) {
            _events.tryEmit(event)
        }
    }

    @Test
    fun `loadProducts populates products and skips redundant reload unless forced`() = runBlocking {
        val fake = FakeTipBillingClient()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = TipJarController(fake, scope)

            controller.loadProducts()
            assertEquals(1, fake.loadCalls)
            assertFalse(controller.state.value.loading)
            assertFalse(controller.state.value.unavailable)
            assertEquals(3, controller.state.value.products.size)

            controller.loadProducts()
            assertEquals(1, fake.loadCalls)

            controller.loadProducts(force = true)
            assertEquals(2, fake.loadCalls)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `loadProducts sets unavailable and clears it on retry success`() = runBlocking {
        val fake = FakeTipBillingClient().apply {
            nextCatalogResult = TipCatalogResult.Unavailable
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = TipJarController(fake, scope)

            controller.loadProducts()
            assertTrue(controller.state.value.unavailable)
            assertNull(controller.state.value.error)

            fake.nextCatalogResult = TipCatalogResult.Ready(
                listOf(TipProduct(TipTier.COFFEE, "£3.99", 3_990_000L)),
            )
            controller.loadProducts(force = true)
            assertFalse(controller.state.value.unavailable)
            assertEquals(1, controller.state.value.products.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `loadProducts surfaces error message`() = runBlocking {
        val fake = FakeTipBillingClient().apply {
            nextCatalogResult = TipCatalogResult.Error("Billing error")
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = TipJarController(fake, scope)
            controller.loadProducts()

            assertFalse(controller.state.value.loading)
            assertFalse(controller.state.value.unavailable)
            assertEquals("Billing error", controller.state.value.error)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `purchase handles thank you, pending, cancelled, errors, and duplicate taps`() = runBlocking {
        val fake = FakeTipBillingClient()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val controller = TipJarController(fake, scope)
            var launchCalls = 0

            // Start purchase and verify duplicate tap is ignored while in flight
            controller.purchase(TipTier.ESPRESSO.productId) {
                launchCalls++
                null
            }
            assertEquals(TipTier.ESPRESSO.productId, controller.state.value.purchasingProductId)

            controller.purchase(TipTier.COFFEE.productId) {
                launchCalls++
                null
            }
            assertEquals(1, launchCalls)

            // Complete purchase via async event
            fake.emitEvent(TipPurchaseEvent.ThankYou(TipTier.ESPRESSO))
            assertNull(controller.state.value.purchasingProductId)
            assertEquals(TipTier.ESPRESSO, controller.state.value.completedTier)
            assertEquals("Thank you for supporting Ogma!", controller.state.value.message)

            controller.consumeMessage()
            controller.dismissThankYou()
            assertNull(controller.state.value.message)
            assertNull(controller.state.value.completedTier)

            // Pending purchase
            controller.purchase(TipTier.COFFEE.productId) { null }
            fake.emitEvent(TipPurchaseEvent.Pending)
            assertNull(controller.state.value.purchasingProductId)
            assertEquals("Your tip is pending — thank you!", controller.state.value.message)
            controller.consumeMessage()

            // Cancelled purchase
            controller.purchase(TipTier.COFFEE.productId) { TipPurchaseEvent.Cancelled }
            assertNull(controller.state.value.purchasingProductId)
            assertNull(controller.state.value.error)

            // Immediate launch error
            controller.purchase(TipTier.DOUBLE_SHOT.productId) {
                TipPurchaseEvent.Error("Checkout failed")
            }
            assertNull(controller.state.value.purchasingProductId)
            assertEquals("Checkout failed", controller.state.value.error)

            // Async billing error
            controller.consumeMessage()
            controller.purchase(TipTier.DOUBLE_SHOT.productId) { null }
            fake.emitEvent(TipPurchaseEvent.Error("Network error"))
            assertNull(controller.state.value.purchasingProductId)
            assertEquals("Network error", controller.state.value.error)
        } finally {
            scope.cancel()
        }
    }
}
