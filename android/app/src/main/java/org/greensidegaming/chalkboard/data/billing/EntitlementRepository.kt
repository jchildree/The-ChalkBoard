package org.greensidegaming.chalkboard.data.billing

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi

class EntitlementRepository(private val api: ChalkboardApi) {

    suspend fun get(): EntitlementDto = runCatching {
        val res = api.getEntitlement()
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    /** Null when the plan could not be read, so callers can tell "free" from "unknown". */
    suspend fun getOrNull(): EntitlementDto? = runCatching {
        val res = api.getEntitlement()
        res.body().takeIf { res.isSuccessful }
    }.getOrNull()

    suspend fun subscribe(purchaseToken: String): EntitlementDto = runCatching {
        val res = api.verifyPurchase(VerifyPurchaseRequest(purchaseToken))
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    private val inactive = EntitlementDto(plan = "free", status = "inactive")
}
