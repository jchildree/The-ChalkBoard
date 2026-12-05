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

    /** The new plan on success, or a message for the user. */
    suspend fun redeemFounder(code: String): Result<EntitlementDto> = runCatching {
        val res = api.redeemFounder(FounderRequest(code))
        when {
            res.isSuccessful -> res.body() ?: error("Something went wrong. Try again.")
            res.code() == 403 -> error("That code did not match.")
            res.code() == 404 -> error("Founder codes are not available.")
            res.code() == 429 -> error("Too many tries. Wait a while and try again.")
            else -> error("Something went wrong. Try again.")
        }
    }.recoverCatching { if (it is IllegalStateException) throw it else error("Could not reach the server.") }

    private val inactive = EntitlementDto(plan = "free", status = "inactive")
}
