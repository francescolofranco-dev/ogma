package dev.francescolofranco.gymtracker.ui.screens.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import dev.francescolofranco.gymtracker.R
import dev.francescolofranco.gymtracker.data.billing.TipProduct
import dev.francescolofranco.gymtracker.ui.components.GymIcons
import dev.francescolofranco.gymtracker.ui.theme.BrandLime
import dev.francescolofranco.gymtracker.ui.theme.DarkOnPrimary
import dev.francescolofranco.gymtracker.ui.theme.DarkOnSurface
import dev.francescolofranco.gymtracker.ui.theme.EditorialBorder
import dev.francescolofranco.gymtracker.ui.theme.OliveSubtext
import dev.francescolofranco.gymtracker.ui.theme.OswaldFontFamily
import dev.francescolofranco.gymtracker.ui.theme.SlateSubtext
import dev.francescolofranco.gymtracker.ui.theme.SpaceGroteskFontFamily
import dev.francescolofranco.gymtracker.ui.theme.SurfaceCard
import dev.francescolofranco.gymtracker.ui.theme.SurfaceChip
import dev.francescolofranco.gymtracker.ui.theme.SurfaceControl
import dev.francescolofranco.gymtracker.ui.theme.SurfaceDeep
import dev.francescolofranco.gymtracker.ui.theme.SurfaceElevated

@Composable
fun TipJarDialog(
    state: TipJarUiState,
    onPurchase: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(SurfaceCard)
                .border(1.dp, BrandLime.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceChip),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = GymIcons.Coffee,
                        contentDescription = null,
                        tint = BrandLime,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tip_jar_title).uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = OswaldFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.0.sp,
                        ),
                        color = DarkOnSurface,
                    )
                    Text(
                        text = stringResource(R.string.tip_jar_dialog_subtitle),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 12.sp,
                        ),
                        color = SlateSubtext,
                    )
                }
            }

            Text(
                text = stringResource(R.string.tip_jar_voluntary_note),
                style = MaterialTheme.typography.bodySmall,
                color = SlateSubtext,
            )

            if (state.completedTier != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(SurfaceDeep)
                        .border(1.dp, BrandLime.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tip_jar_thank_you_title).uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = OswaldFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                        ),
                        color = BrandLime,
                    )
                    Text(
                        text = stringResource(R.string.tip_jar_thank_you_body),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = 12.sp,
                        ),
                        color = DarkOnSurface,
                    )
                }
            }

            when {
                state.loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = BrandLime,
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = stringResource(R.string.tip_jar_loading),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 12.sp,
                            ),
                            color = OliveSubtext,
                        )
                    }
                }
                state.products.isNotEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.products.forEach { product ->
                            TipProductRow(
                                product = product,
                                purchasing = state.purchasingProductId == product.tier.productId,
                                enabled = state.purchasingProductId == null,
                                onClick = { onPurchase(product.tier.productId) },
                            )
                        }
                    }
                }
                else -> {
                    val fallbackMessage = state.error ?: stringResource(R.string.tip_jar_unavailable)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = fallbackMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 12.sp,
                            ),
                            color = OliveSubtext,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SurfaceControl)
                                .clickable(onClick = onRetry)
                                .semantics { role = Role.Button },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.tip_jar_retry).uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = OswaldFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = BrandLime,
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(BrandLime)
                    .clickable(onClick = onDismiss)
                    .semantics { role = Role.Button },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.tip_jar_close).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = OswaldFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = DarkOnPrimary,
                )
            }
        }
    }
}

@Composable
private fun TipProductRow(
    product: TipProduct,
    purchasing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(SurfaceElevated)
            .border(1.dp, EditorialBorder, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = product.tier.label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OswaldFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                ),
                color = DarkOnSurface,
            )
            Text(
                text = product.tier.description,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 12.sp,
                ),
                color = OliveSubtext,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(2.dp))
                .background(SurfaceChip)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (purchasing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = BrandLime,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = product.formattedPrice,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = BrandLime,
                )
            }
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
