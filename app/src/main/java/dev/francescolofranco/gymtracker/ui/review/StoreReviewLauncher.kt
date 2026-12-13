package dev.francescolofranco.gymtracker.ui.review

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

internal const val PLAY_STORE_PACKAGE = "com.android.vending"

internal data class StoreListingTarget(
    val uri: String,
    val targetPackage: String? = null,
)

/** Ordered store targets: Play Store app directly, any market handler, then Play Store web listing. */
internal fun storeListingTargets(packageName: String): List<StoreListingTarget> {
    val encodedId = URLEncoder.encode(packageName, StandardCharsets.UTF_8.name())
    return listOf(
        StoreListingTarget(
            uri = "market://details?id=$encodedId",
            targetPackage = PLAY_STORE_PACKAGE,
        ),
        StoreListingTarget(
            uri = "market://details?id=$encodedId",
            targetPackage = null,
        ),
        StoreListingTarget(
            uri = "https://play.google.com/store/apps/details?id=$encodedId",
            targetPackage = null,
        ),
    )
}

internal fun tryOpenStoreTargets(
    packageName: String,
    launch: (StoreListingTarget) -> Boolean,
): Boolean = storeListingTargets(packageName).any(launch)

/** Opens Ogma's Google Play Store listing so the user can rate or leave a review. */
fun openStoreReviews(
    context: Context,
    packageName: String = context.packageName,
): Boolean = tryOpenStoreTargets(packageName) { target ->
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target.uri)).apply {
        target.targetPackage?.let(::setPackage)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
