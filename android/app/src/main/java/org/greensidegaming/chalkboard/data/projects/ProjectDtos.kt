package org.greensidegaming.chalkboard.data.projects

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProjectDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("budget_spent_cents") val budgetSpentCents: Int,
    @SerialName("budget_total_cents") val budgetTotalCents: Int,
    @SerialName("kind") val kind: String = "project",
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("status") val status: String = "active",
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class ProjectStepDto(
    @SerialName("id") val id: String,
    @SerialName("project_id") val projectId: String,
    @SerialName("name") val name: String,
    @SerialName("note") val note: String,
    @SerialName("done") val done: Boolean,
    @SerialName("order_idx") val orderIdx: Int,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class ProjectSupplyItemDto(
    @SerialName("id") val id: String,
    @SerialName("project_id") val projectId: String,
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: Int,
    @SerialName("grocery_item_id") val groceryItemId: String? = null,
    @SerialName("price_cents") val priceCents: Int? = null,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
)

@Serializable
data class ProjectSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("projects") val projects: List<ProjectDto>,
    @SerialName("steps") val steps: List<ProjectStepDto>,
    @SerialName("supplies") val supplies: List<ProjectSupplyItemDto>,
)

@Serializable
data class ProjectSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("projects") val projects: List<ProjectDto>,
    @SerialName("steps") val steps: List<ProjectStepDto>,
    @SerialName("supplies") val supplies: List<ProjectSupplyItemDto>,
)
