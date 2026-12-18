package org.greensidegaming.chalkboard.data.family

import org.greensidegaming.chalkboard.data.remote.SetNameRequest
import org.greensidegaming.chalkboard.data.remote.SetPasswordRequest
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.remote.CreateInviteRequest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MemberDto(
    @SerialName("id") val id: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("login_name") val loginName: String,
    @SerialName("role") val role: String,
)

@Serializable
data class MembersResponse(
    @SerialName("members") val members: List<MemberDto> = emptyList(),
)

@Serializable
data class PendingInviteDto(
    @SerialName("id") val id: String,
    @SerialName("code") val code: String,
    @SerialName("role") val role: String,
)

@Serializable
data class InvitesResponse(
    @SerialName("invites") val invites: List<PendingInviteDto> = emptyList(),
)

@Serializable
data class SetRoleRequest(
    @SerialName("role") val role: String,
)

class FamilyRepository(private val api: ChalkboardApi) {

    // Every call returns null on success or a short message for the screen.
    suspend fun members(): Pair<List<MemberDto>, String?> = try {
        val r = api.listMembers()
        if (r.isSuccessful) (r.body()?.members ?: emptyList()) to null else emptyList<MemberDto>() to "Could not load family"
    } catch (e: Exception) {
        emptyList<MemberDto>() to "No connection"
    }

    suspend fun invites(): List<PendingInviteDto> = try {
        api.listInvites().body()?.invites ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    suspend fun createInvite(role: String): Pair<PendingInviteDto?, String?> = try {
        val r = api.createInvite(CreateInviteRequest(role = role))
        val body = r.body()
        if (r.isSuccessful && body != null) PendingInviteDto(body.id, body.code, role) to null
        else null to "Could not create invite"
    } catch (e: Exception) {
        null to "No connection"
    }

    suspend fun revokeInvite(id: String): String? = call { api.revokeInvite(id) }

    suspend fun setRole(id: String, role: String): String? = call { api.setMemberRole(id, SetRoleRequest(role)) }

    suspend fun setName(id: String, name: String): String? = call { api.setMemberName(id, SetNameRequest(name.trim())) }

    suspend fun setPassword(id: String, password: String): String? =
        call { api.setMemberPassword(id, SetPasswordRequest(password)) }

    suspend fun remove(id: String): String? = call { api.removeMember(id) }

    private suspend fun call(block: suspend () -> retrofit2.Response<Unit>): String? = try {
        val r = block()
        when {
            r.isSuccessful -> null
            r.code() == 409 -> "The household needs at least one admin"
            else -> "That did not work"
        }
    } catch (e: Exception) {
        "No connection"
    }
}
