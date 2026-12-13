package dev.francescolofranco.gymtracker.ui.review

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreReviewLauncherTest {

    @Test
    fun storeListingTargets_ordersPlayAppMarketAndWebFallback() {
        val targets = storeListingTargets("dev.lofrancolabs.gymtracker")

        assertEquals(
            listOf(
                StoreListingTarget(
                    uri = "market://details?id=dev.lofrancolabs.gymtracker",
                    targetPackage = PLAY_STORE_PACKAGE,
                ),
                StoreListingTarget(
                    uri = "market://details?id=dev.lofrancolabs.gymtracker",
                    targetPackage = null,
                ),
                StoreListingTarget(
                    uri = "https://play.google.com/store/apps/details?id=dev.lofrancolabs.gymtracker",
                    targetPackage = null,
                ),
            ),
            targets,
        )
    }

    @Test
    fun tryOpenStoreTargets_stopsOnFirstSuccess() {
        val attempted = mutableListOf<StoreListingTarget>()

        val opened = tryOpenStoreTargets("dev.lofrancolabs.gymtracker") { target ->
            attempted += target
            true
        }

        assertTrue(opened)
        assertEquals(1, attempted.size)
        assertEquals(PLAY_STORE_PACKAGE, attempted.first().targetPackage)
    }

    @Test
    fun tryOpenStoreTargets_fallsBackToWebWhenMarketFails() {
        val attempted = mutableListOf<StoreListingTarget>()

        val opened = tryOpenStoreTargets("dev.lofrancolabs.gymtracker") { target ->
            attempted += target
            target.uri.startsWith("https://")
        }

        assertTrue(opened)
        assertEquals(3, attempted.size)
        assertTrue(attempted.last().uri.startsWith("https://play.google.com/store/apps/details?id="))
    }

    @Test
    fun tryOpenStoreTargets_returnsFalseWhenAllTargetsFail() {
        val attempted = mutableListOf<StoreListingTarget>()

        val opened = tryOpenStoreTargets("dev.lofrancolabs.gymtracker") { target ->
            attempted += target
            false
        }

        assertFalse(opened)
        assertEquals(3, attempted.size)
    }
}
