package org.greensidegaming.chalkboard.data.remote

import org.greensidegaming.chalkboard.data.billing.EntitlementDto
import org.greensidegaming.chalkboard.data.billing.VerifyPurchaseRequest
import org.greensidegaming.chalkboard.data.calendar.CalendarSyncRequest
import org.greensidegaming.chalkboard.data.calendar.CalendarSyncResponse
import org.greensidegaming.chalkboard.data.chalky.ChalkyChatRequest
import org.greensidegaming.chalkboard.data.chalky.ChalkyChatResponse
import org.greensidegaming.chalkboard.data.pricing.RecordPricesRequest
import org.greensidegaming.chalkboard.data.pricing.TypicalPricesResponse
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergensDto
import org.greensidegaming.chalkboard.data.health.HealthLogsSyncRequest
import org.greensidegaming.chalkboard.data.health.HealthLogsSyncResponse
import org.greensidegaming.chalkboard.data.cookbook.RecipeSyncRequest
import org.greensidegaming.chalkboard.data.cookbook.RecipeSyncResponse
import org.greensidegaming.chalkboard.data.health.HealthStepsRequest
import org.greensidegaming.chalkboard.data.health.HealthStepsResponse
import org.greensidegaming.chalkboard.data.inbox.RequestSyncRequest
import org.greensidegaming.chalkboard.data.inbox.RequestSyncResponse
import org.greensidegaming.chalkboard.data.inbox.ocr.OcrRequest
import org.greensidegaming.chalkboard.data.inbox.ocr.OcrResponse
import org.greensidegaming.chalkboard.data.projects.ProjectSyncRequest
import org.greensidegaming.chalkboard.data.projects.ProjectSyncResponse
import org.greensidegaming.chalkboard.data.shopping.AggregateRequest
import org.greensidegaming.chalkboard.data.shopping.AggregateResponse
import org.greensidegaming.chalkboard.data.shopping.AislesConf
import org.greensidegaming.chalkboard.data.shopping.LearnAisleRequest
import org.greensidegaming.chalkboard.data.cookbook.CommunityListResponse
import org.greensidegaming.chalkboard.data.cookbook.CommunityRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.DedupCheckRequest
import org.greensidegaming.chalkboard.data.cookbook.DedupResponse
import org.greensidegaming.chalkboard.data.cookbook.FlagResponse
import org.greensidegaming.chalkboard.data.cookbook.ImportUrlRequest
import org.greensidegaming.chalkboard.data.cookbook.ImportRecipeResponse
import org.greensidegaming.chalkboard.data.cookbook.ImportedRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.PublishCommunityRequest
import org.greensidegaming.chalkboard.data.cookbook.RecipeDto
import retrofit2.http.Query
import org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncRequest
import org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncResponse
import org.greensidegaming.chalkboard.data.shopping.ShoppingListSyncRequest
import org.greensidegaming.chalkboard.data.shopping.ShoppingListSyncResponse
import org.greensidegaming.chalkboard.data.sync.SyncRequest
import org.greensidegaming.chalkboard.data.sync.SyncResponse
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Streaming

interface ChalkboardApi {

    @POST("v1/sync")
    suspend fun sync(@Body request: SyncRequest): Response<SyncResponse>

    @POST("v1/calendar/sync")
    suspend fun syncCalendar(@Body request: CalendarSyncRequest): Response<CalendarSyncResponse>

    @POST("v1/projects/sync")
    suspend fun syncProjects(@Body request: ProjectSyncRequest): Response<ProjectSyncResponse>

    @POST("v1/recipes/sync")
    suspend fun syncRecipes(@Body request: RecipeSyncRequest): Response<RecipeSyncResponse>

    @POST("v1/documents/sync")
    suspend fun syncDocuments(@Body request: org.greensidegaming.chalkboard.data.inbox.DocumentSyncRequest): Response<org.greensidegaming.chalkboard.data.inbox.DocumentSyncResponse>

    @retrofit2.http.PUT("v1/documents/files/{id}")
    suspend fun uploadDocumentFile(@retrofit2.http.Path("id") id: String, @Body body: okhttp3.RequestBody): Response<Unit>

    @retrofit2.http.Streaming
    @retrofit2.http.GET("v1/documents/files/{id}")
    suspend fun downloadDocumentFile(@retrofit2.http.Path("id") id: String): Response<okhttp3.ResponseBody>

    @POST("v1/pantry/sync")
    suspend fun syncPantry(@Body request: org.greensidegaming.chalkboard.data.inbox.PantrySyncRequest): Response<org.greensidegaming.chalkboard.data.inbox.PantrySyncResponse>

    @POST("v1/workouts/sync")
    suspend fun syncWorkouts(@Body request: org.greensidegaming.chalkboard.data.health.WorkoutSyncRequest): Response<org.greensidegaming.chalkboard.data.health.WorkoutSyncResponse>

    @POST("v1/tasks/sync")
    suspend fun syncTasks(@Body request: org.greensidegaming.chalkboard.data.tasks.TaskSyncRequest): Response<org.greensidegaming.chalkboard.data.tasks.TaskSyncResponse>

    @POST("v1/requests/sync")
    suspend fun syncRequests(@Body request: RequestSyncRequest): Response<RequestSyncResponse>

    @POST("v1/household/allergens/sync")
    suspend fun syncAllergens(@Body request: AllergensDto): Response<AllergensDto>

    @POST("v1/household/favorites/sync")
    suspend fun syncFavorites(@Body request: org.greensidegaming.chalkboard.data.cookbook.FavoritesDto): Response<org.greensidegaming.chalkboard.data.cookbook.FavoritesDto>

    @POST("v1/health/logs/sync")
    suspend fun syncHealthLogs(@Body request: HealthLogsSyncRequest): Response<HealthLogsSyncResponse>

    @POST("v1/health/steps")
    suspend fun postHealthSteps(@Body request: HealthStepsRequest): Response<HealthStepsResponse>

    @POST("v1/chalky/chat")
    suspend fun chalkyChat(@Body request: ChalkyChatRequest): Response<ChalkyChatResponse>

    @POST("v1/inbox/ocr")
    suspend fun scanReceipt(@Body request: OcrRequest): Response<OcrResponse>

    @POST("v1/contact")
    suspend fun contact(@Body request: org.greensidegaming.chalkboard.data.cookbook.ContactRequest): Response<Unit>

    @GET("v1/me")
    suspend fun me(): Response<MeDto>

    @GET("v1/me/households")
    suspend fun myHouseholds(): Response<HouseholdsResponse>

    @retrofit2.http.PATCH("v1/household")
    suspend fun renameHousehold(@Body request: RenameHouseholdRequest): Response<Unit>

    @POST("v1/me/households/join")
    suspend fun joinHousehold(@Body request: JoinHouseholdRequest): Response<AuthResponse>

    @POST("v1/me/households/switch")
    suspend fun switchHousehold(@Body request: SwitchHouseholdRequest): Response<AuthResponse>

    @GET("v1/entitlement")
    suspend fun getEntitlement(): Response<EntitlementDto>

    @POST("v1/entitlement/verify")
    suspend fun verifyPurchase(@Body request: VerifyPurchaseRequest): Response<EntitlementDto>

    @POST("v1/entitlement/founder")
    suspend fun redeemFounder(@Body request: org.greensidegaming.chalkboard.data.billing.FounderRequest): Response<EntitlementDto>

    @GET("v1/prices")
    suspend fun getPrices(): Response<TypicalPricesResponse>

    @POST("v1/prices")
    suspend fun recordPrices(@Body request: RecordPricesRequest): Response<Unit>

    @POST("v1/households")
    suspend fun signup(@Body request: SignupRequest): Response<AuthResponse>

    @POST("v1/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("v1/auth/logout")
    suspend fun logout(): Response<Unit>

    @POST("v1/auth/forgot")
    suspend fun forgotPassword(@Body request: ForgotPasswordRequest): Response<Unit>

    @POST("v1/auth/reset")
    suspend fun resetPassword(@Body request: ResetPasswordRequest): Response<Unit>

    @retrofit2.http.PUT("v1/household/members/{id}/name")
    suspend fun setMemberName(@retrofit2.http.Path("id") id: String, @Body request: SetNameRequest): Response<Unit>

    @retrofit2.http.PUT("v1/household/members/{id}/password")
    suspend fun setMemberPassword(@retrofit2.http.Path("id") id: String, @Body request: SetPasswordRequest): Response<Unit>

    @POST("v1/me/delete")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): Response<Unit>

    @GET("v1/google/status")
    suspend fun googleStatus(): Response<GoogleStatusResponse>

    @GET("v1/google/connect-url")
    suspend fun googleConnectUrl(): Response<GoogleConnectUrlResponse>

    @POST("v1/invites")
    suspend fun createInvite(@Body request: CreateInviteRequest): Response<InviteResponse>

    @GET("v1/invites")
    suspend fun listInvites(): Response<org.greensidegaming.chalkboard.data.family.InvitesResponse>

    @retrofit2.http.DELETE("v1/invites/{id}")
    suspend fun revokeInvite(@retrofit2.http.Path("id") id: String): Response<Unit>

    @GET("v1/household/members")
    suspend fun listMembers(): Response<org.greensidegaming.chalkboard.data.family.MembersResponse>

    @retrofit2.http.PATCH("v1/household/members/{id}")
    suspend fun setMemberRole(
        @retrofit2.http.Path("id") id: String,
        @Body request: org.greensidegaming.chalkboard.data.family.SetRoleRequest,
    ): Response<Unit>

    @retrofit2.http.DELETE("v1/household/members/{id}")
    suspend fun removeMember(@retrofit2.http.Path("id") id: String): Response<Unit>

    @POST("v1/invites/accept")
    suspend fun acceptInvite(@Body request: AcceptInviteRequest): Response<AuthResponse>

    @POST("v1/shopping/aggregate")
    suspend fun aggregateShopping(@Body request: AggregateRequest): Response<AggregateResponse>

    @GET("v1/shopping/aisles")
    suspend fun getAisles(): Response<AislesConf>

    @POST("v1/shopping/aisles/learn")
    suspend fun learnAisle(@Body request: LearnAisleRequest): Response<Unit>

    @PUT("v1/shopping/aisles")
    suspend fun putAisles(@Body request: AislesConf): Response<AislesConf>

    @POST("v1/recipes/import")
    suspend fun importRecipe(@Body request: ImportUrlRequest): Response<ImportRecipeResponse>

    @POST("v1/recipes/dedup-check")
    suspend fun dedupCheck(@Body request: DedupCheckRequest): Response<DedupResponse>

    @GET("v1/recipes/community")
    suspend fun listCommunityRecipes(
        @Query("q") search: String = "",
        @Query("cuisine") cuisine: String = "",
        @Query("protein") protein: String = "",
        @Query("dietary") dietary: String = "",
        @Query("cursor") cursor: String = "",
        @Query("limit") limit: Int = 20,
    ): Response<CommunityListResponse>

    @POST("v1/recipes/community")
    suspend fun publishToCommunity(@Body body: PublishCommunityRequest): Response<RecipeDto>

    @POST("v1/recipes/community/{id}/flag")
    suspend fun flagCommunityRecipe(@Path("id") id: String): Response<FlagResponse>

    @POST("v1/recipes/community/{id}/clone")
    suspend fun cloneCommunityRecipe(
        @Path("id") id: String,
        @Query("force") force: Boolean = false,
    ): Response<CommunityRecipeDto>

    @Streaming
    @GET("v1/recipes/export.pdf")
    suspend fun exportRecipesPdf(): Response<ResponseBody>

    @POST("v1/meal-plan/sync")
    suspend fun syncMealPlan(@Body request: MealPlanSyncRequest): Response<MealPlanSyncResponse>

    @POST("v1/shopping/list/sync")
    suspend fun syncShoppingList(@Body request: ShoppingListSyncRequest): Response<ShoppingListSyncResponse>
}
