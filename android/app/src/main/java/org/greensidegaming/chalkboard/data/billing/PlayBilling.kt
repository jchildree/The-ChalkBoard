package org.greensidegaming.chalkboard.data.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

const val PLUS_PRODUCT_ID = "plus"

class PlayBilling(context: Context) {

    private val _purchases = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val purchases: SharedFlow<String> = _purchases.asSharedFlow()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, list ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                list.orEmpty()
                    .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    .forEach { _purchases.tryEmit(it.purchaseToken) }
            }
        }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    private suspend fun ready(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {}
            })
        }
    }

    suspend fun existingToken(): String? {
        if (!ready()) return null
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        return client.queryPurchasesAsync(params).purchasesList
            .firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }?.purchaseToken
    }

    /** True when this phone's Google account bought Plus and then turned off renewal. */
    suspend fun isCancelled(): Boolean {
        if (!ready()) return false
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        return client.queryPurchasesAsync(params).purchasesList
            .any { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAutoRenewing }
    }

    /** Opens Google's purchase sheet. Returns a message for the user when it cannot. */
    suspend fun launch(activity: Activity): String? {
        if (!ready()) return "Google Play is not available on this phone."
        val product = QueryProductDetailsParams.Product.newBuilder()
            .setProductId(PLUS_PRODUCT_ID)
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val details = client.queryProductDetails(
            QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build(),
        ).productDetailsList?.firstOrNull()
        val offer = details?.subscriptionOfferDetails?.firstOrNull()
            ?: return "Plus is not available to buy yet."
        val flow = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offer.offerToken)
                        .build(),
                ),
            )
            .build()
        val result = client.launchBillingFlow(activity, flow)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) null else "Could not open the purchase screen."
    }
}
