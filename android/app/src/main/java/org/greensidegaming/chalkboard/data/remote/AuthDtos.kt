package org.greensidegaming.chalkboard.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SignupRequest(
    @SerialName("household_name") val householdName: String,
    @SerialName("email") val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("password") val password: String,
)

@Serializable
data class LoginRequest(
    @SerialName("email") val email: String,
    @SerialName("password") val password: String,
)

@Serializable
data class CreateInviteRequest(
    @SerialName("email") val email: String? = null,
    @SerialName("role") val role: String? = null,
)

@Serializable
data class AcceptInviteRequest(
    @SerialName("code") val code: String,
    @SerialName("email") val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("password") val password: String,
)

@Serializable
data class AuthResponse(
    @SerialName("token") val token: String,
    @SerialName("user_id") val userId: String,
    @SerialName("household_id") val householdId: String,
)

@Serializable
data class InviteResponse(
    @SerialName("id") val id: String,
    @SerialName("code") val code: String,
)

@Serializable
data class MeDto(
    @SerialName("user_id") val userId: String,
    @SerialName("household_id") val householdId: String,
    @SerialName("role") val role: String,
    @SerialName("display_name") val displayName: String = "",
)

@Serializable
data class ErrorResponse(
    @SerialName("error") val error: String,
)

@Serializable
data class DeleteAccountRequest(val password: String)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class ResetPasswordRequest(val email: String, val code: String, val password: String)

@Serializable
data class SetPasswordRequest(val password: String)

@Serializable
data class SetNameRequest(@SerialName("display_name") val displayName: String)

@Serializable
data class HouseholdDto(
    @SerialName("household_id") val householdId: String,
    @SerialName("name") val name: String,
    @SerialName("role") val role: String,
    @SerialName("current") val current: Boolean,
)

@Serializable
data class HouseholdsResponse(
    @SerialName("households") val households: List<HouseholdDto> = emptyList(),
)

@Serializable
data class RenameHouseholdRequest(@SerialName("name") val name: String)

@Serializable
data class JoinHouseholdRequest(@SerialName("code") val code: String)

@Serializable
data class SwitchHouseholdRequest(@SerialName("household_id") val householdId: String)
