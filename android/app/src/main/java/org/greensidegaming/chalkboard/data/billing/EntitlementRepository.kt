package org.greensidegaming.chalkboard.data.billing

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi

class EntitlementRepository(private val api: ChalkboardApi) {

    suspend fun get(): EntitlementDto = runCatching {
        val res = api.getEntitlement()
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    suspend fun subscribe(purchaseToken: String): EntitlementDto = runCatching {
        val res = api.verifyPurchase(VerifyPurchaseRequest(purchaseToken))
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    private val inactive = EntitlementDto(plan = "free", status = "inactive")
}
