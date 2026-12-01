package org.greensidegaming.chalkboard.data.billing

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi

class EntitlementRepository(private val api: ChalkboardApi) {

    suspend fun get(): EntitlementDto = runCatching {
        val res = api.getEntitlement()
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    // ponytail: real Play Billing purchase/acknowledge is device-only and cannot
    // build or run on this box. The backend verify endpoint is a stub that trusts
    // the token; swap in a real purchase flow + server-side Play verification when
    // the Android app runs on a device with Play services.
    suspend fun subscribe(plan: String, purchaseToken: String): EntitlementDto = runCatching {
        val res = api.verifyPurchase(VerifyPurchaseRequest(plan, purchaseToken))
        res.body().takeIf { res.isSuccessful } ?: inactive
    }.getOrDefault(inactive)

    private val inactive = EntitlementDto(plan = "free", status = "inactive")
}
