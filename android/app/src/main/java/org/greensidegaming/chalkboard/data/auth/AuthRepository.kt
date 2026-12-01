package org.greensidegaming.chalkboard.data.auth

import org.greensidegaming.chalkboard.data.remote.ResetPasswordRequest
import org.greensidegaming.chalkboard.data.remote.ForgotPasswordRequest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import org.greensidegaming.chalkboard.data.remote.DeleteAccountRequest
import org.greensidegaming.chalkboard.data.remote.AcceptInviteRequest
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.remote.CreateInviteRequest
import org.greensidegaming.chalkboard.data.remote.LoginRequest
import org.greensidegaming.chalkboard.data.remote.SignupRequest
import org.greensidegaming.chalkboard.data.sync.PendingMutationCleaner
import kotlinx.coroutines.flow.Flow

sealed class AuthResult {
    data class Success(val token: String, val userId: String, val householdId: String) : AuthResult()
    object InvalidCredentials : AuthResult()
    object Duplicate : AuthResult()
    object InvalidInvite : AuthResult()
    data class Error(val message: String) : AuthResult()
}

sealed class InviteResult {
    data class Success(val id: String, val code: String) : InviteResult()
    data class Error(val message: String) : InviteResult()
}

class AuthRepository(
    private val api: ChalkboardApi,
    private val tokenStore: TokenStore,
    private val pendingCleaner: PendingMutationCleaner,
) {
    val isLoggedIn: Flow<Boolean> = tokenStore.isLoggedIn

    val role: Flow<String?> = tokenStore.role

    val displayName: Flow<String?> = tokenStore.displayName

    /** Caches the signed-in user's role; offline failures keep the last known role. */
    suspend fun refreshRole() {
        try {
            api.me().body()?.let {
                tokenStore.saveRole(it.role)
                tokenStore.saveDisplayName(it.displayName)
            }
        } catch (_: Exception) {
        }
    }

    suspend fun signup(
        householdName: String,
        email: String,
        displayName: String,
        password: String,
    ): AuthResult {
        return try {
            val response = api.signup(SignupRequest(householdName, email, displayName, password))
            when (response.code()) {
                201 -> {
                    val body = response.body() ?: return AuthResult.Error("empty response")
                    tokenStore.saveSession(body.token, body.userId, body.householdId)
                    AuthResult.Success(body.token, body.userId, body.householdId)
                }
                409 -> AuthResult.Duplicate
                else -> AuthResult.Error("signup failed: ${response.code()}")
            }
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "network error")
        }
    }

    suspend fun login(email: String, password: String): AuthResult {
        return try {
            val response = api.login(LoginRequest(email, password))
            when (response.code()) {
                200 -> {
                    val body = response.body() ?: return AuthResult.Error("empty response")
                    tokenStore.saveSession(body.token, body.userId, body.householdId)
                    AuthResult.Success(body.token, body.userId, body.householdId)
                }
                401 -> AuthResult.InvalidCredentials
                else -> AuthResult.Error("login failed: ${response.code()}")
            }
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "network error")
        }
    }

    suspend fun logout() {
        try {
            api.logout()
        } finally {
            pendingCleaner.clearAllPending()
            tokenStore.clear()
        }
    }

    /** Deletes this account on the server, then wipes the phone. Returns null, or why it failed. */
    suspend fun deleteAccount(password: String): String? {
        val response = try {
            api.deleteAccount(DeleteAccountRequest(password))
        } catch (_: Exception) {
            return "Could not reach the server. Nothing was deleted."
        }
        if (response.code() == 403) return "That password is not right."
        if (!response.isSuccessful) return "Could not delete the account (${response.code()})."
        // Clearing the token removes the calling screen; finish the wipe even so.
        withContext(NonCancellable) {
            pendingCleaner.clearAllPending()
            tokenStore.clear()
        }
        return null
    }

    // Both return null on success or a message for the screen.
    suspend fun requestResetCode(email: String): String? = try {
        val response = api.forgotPassword(ForgotPasswordRequest(email))
        when {
            response.isSuccessful -> null
            response.code() == 503 -> "Email reset is not set up on this server. Ask a family admin to set a new password."
            response.code() == 429 -> "Too many tries. Wait a minute."
            else -> "Could not send a code. Check the email address."
        }
    } catch (_: Exception) {
        "Could not reach the server."
    }

    suspend fun resetPassword(email: String, code: String, password: String): String? = try {
        val response = api.resetPassword(ResetPasswordRequest(email, code, password))
        when {
            response.isSuccessful -> null
            response.code() == 429 -> "Too many tries. Wait a minute."
            response.code() == 400 -> "That code is wrong or has expired."
            else -> "Could not reset the password (${response.code()})."
        }
    } catch (_: Exception) {
        "Could not reach the server."
    }

    suspend fun createInvite(email: String? = null, role: String? = null): InviteResult {
        return try {
            val response = api.createInvite(CreateInviteRequest(email, role))
            when (response.code()) {
                201 -> {
                    val body = response.body() ?: return InviteResult.Error("empty response")
                    InviteResult.Success(body.id, body.code)
                }
                else -> InviteResult.Error("invite failed: ${response.code()}")
            }
        } catch (e: Exception) {
            InviteResult.Error(e.message ?: "network error")
        }
    }

    suspend fun acceptInvite(
        code: String,
        email: String,
        displayName: String,
        password: String,
    ): AuthResult {
        return try {
            val response = api.acceptInvite(AcceptInviteRequest(code, email, displayName, password))
            when (response.code()) {
                201 -> {
                    val body = response.body() ?: return AuthResult.Error("empty response")
                    tokenStore.saveSession(body.token, body.userId, body.householdId)
                    AuthResult.Success(body.token, body.userId, body.householdId)
                }
                400 -> AuthResult.InvalidInvite
                409 -> AuthResult.Duplicate
                else -> AuthResult.Error("accept invite failed: ${response.code()}")
            }
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "network error")
        }
    }
}
