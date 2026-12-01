# Plan 34: Google Calendar Status + OCR Error State

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the broken Google OAuth callback (auth bug), add a status endpoint so the Android app
can show "Connected" / "Not connected" accurately, wire the CalendarScreen button, and add a
distinguishable error state for OCR scan failures.

**Architecture:**
- Backend: `handleGoogleCallback` is moved out of the auth-required group and rewritten to look up
  the household from the `state` query param (no Bearer token needed on a browser redirect). A new
  `GET /v1/google/connect-url` returns the OAuth redirect URL as JSON (auth-required) so Android
  can open it in a browser. A new `GET /v1/google/status` (auth-required) returns connection state.
- Android: Two new Retrofit endpoints; `CalendarViewModel` fetches status on init; `CalendarScreen`
  shows the live indicator and opens a browser intent on button click. `InboxViewModel.scanReceipt`
  distinguishes network failure from an empty OCR result.

**Tech Stack:** Go (chi), Kotlin (Compose, Retrofit, coroutines). No new dependencies.

---

## File map

| Action | File |
|--------|------|
| Modify | `backend/internal/google/store.go` |
| Modify | `backend/internal/httpapi/google_handlers.go` |
| Modify | `backend/internal/httpapi/auth_handlers.go` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/ChalkboardApi.kt` |
| Create | `android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/GoogleDtos.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarViewModel.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarScreen.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxViewModel.kt` |
| Modify | `android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxScreen.kt` |

---

## Wave 1: Backend - Google OAuth fixes + new endpoints

### Task 1: Add HasAccount to google.Store

**Files:**
- Modify: `backend/internal/google/store.go`

- [ ] **Step 1: Add HasAccount method**

After the `ListAccounts` method, add:

```go
// HasAccount reports whether a household has a connected Google account.
// Uses RLS: caller must have set app.household_id on the connection.
func (s *Store) HasAccount(ctx context.Context, householdID string) (bool, error) {
    var n int
    err := s.pool.QueryRow(ctx,
        "SELECT COUNT(*) FROM google_accounts WHERE household_id = $1",
        householdID).Scan(&n)
    return n > 0, err
}
```

---

### Task 2: Rewrite Google handlers

**Files:**
- Modify: `backend/internal/httpapi/google_handlers.go`

- [ ] **Step 1: Replace the file content**

```go
package httpapi

import (
	"log"
	"net/http"

	"golang.org/x/oauth2"

	"github.com/chalkboard/api/internal/google"
)

// GoogleDeps carries the OAuth config, account store, and token key the Google
// handlers and poll worker need. Nil when the integration is not configured.
type GoogleDeps struct {
	OAuth    *oauth2.Config
	Accounts *google.Store
	Key      []byte
}

// handleGoogleConnectURL returns the Google consent URL as JSON so the Android
// client can open it in a browser without needing to follow a redirect.
// Auth-required: the household ID from the principal becomes the OAuth state param.
func (s *Server) handleGoogleConnectURL(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	url := s.google.OAuth.AuthCodeURL(principal.HouseholdID,
		oauth2.AccessTypeOffline, oauth2.ApprovalForce)
	writeJSON(w, http.StatusOK, map[string]string{"url": url})
}

// handleGoogleCallback exchanges the auth code for a refresh token, encrypts it,
// and stores it under the household identified by the state param.
// NOT auth-required: this endpoint receives a browser redirect from Google.
// The state param carries the household ID set by handleGoogleConnectURL.
func (s *Server) handleGoogleCallback(w http.ResponseWriter, r *http.Request) {
	householdID := r.URL.Query().Get("state")
	if householdID == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing state"})
		return
	}

	code := r.URL.Query().Get("code")
	if code == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "missing code"})
		return
	}

	tok, err := s.google.OAuth.Exchange(r.Context(), code)
	if err != nil {
		log.Printf("google callback: exchange failed")
		writeJSON(w, http.StatusBadGateway, map[string]string{"error": "google exchange failed"})
		return
	}
	if tok.RefreshToken == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "no refresh token returned"})
		return
	}

	enc, err := google.EncryptToken(s.google.Key, tok.RefreshToken)
	if err != nil {
		log.Printf("google callback: encrypt: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	if err := s.google.Accounts.SaveAccount(r.Context(), householdID, "", enc, google.CalendarReadonlyScope); err != nil {
		log.Printf("google callback: save: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	writeJSON(w, http.StatusOK, map[string]string{"status": "connected"})
}

// handleGoogleStatus reports whether this household has connected Google Calendar.
// Auth-required.
func (s *Server) handleGoogleStatus(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}
	connected, err := s.google.Accounts.HasAccount(r.Context(), principal.HouseholdID)
	if err != nil {
		log.Printf("google status: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	writeJSON(w, http.StatusOK, map[string]bool{"connected": connected})
}
```

---

### Task 3: Re-register Google routes

**Files:**
- Modify: `backend/internal/httpapi/auth_handlers.go`

- [ ] **Step 1: Replace the Google route block**

Find the existing block:
```go
			if s.googleEnabled() {
				r.Get("/google/connect", s.handleGoogleConnect)
				r.Get("/google/callback", s.handleGoogleCallback)
			}
```

Replace with:
```go
			if s.googleEnabled() {
				r.Get("/google/connect-url", s.handleGoogleConnectURL)
				r.Get("/google/status", s.handleGoogleStatus)
			}
```

Then, immediately after the closing `})` of `r.Group(func(r chi.Router) { ... })` (the auth-required group) and before the closing `})` of `r.Route("/v1", ...)`, add the callback route outside auth:

```go
		if s.googleEnabled() {
			r.Get("/google/callback", s.handleGoogleCallback)
		}
```

Note: `handleGoogleCallback` must be OUTSIDE the `r.Group(func(r chi.Router) { r.Use(s.requireAuth) ... })` block and INSIDE `r.Route("/v1", ...)`.

- [ ] **Step 2: Verify route structure is correct**

After editing, the `/v1` route block should look like:
```go
	r.Route("/v1", func(r chi.Router) {
		// Public endpoints (rate-limited)
		r.With(s.authRL.Middleware).Post("/households", ...)
		r.With(s.authRL.Middleware).Post("/auth/login", ...)
		r.With(s.authRL.Middleware).Post("/invites/accept", ...)

		// Auth-required group
		r.Group(func(r chi.Router) {
			r.Use(s.requireAuth)
			// ... all existing auth-required routes ...
			if s.googleEnabled() {
				r.Get("/google/connect-url", s.handleGoogleConnectURL)
				r.Get("/google/status", s.handleGoogleStatus)
			}
			// ... chalky, ocr ...
		})

		// Google callback is outside auth - browser redirect carries no Bearer token
		if s.googleEnabled() {
			r.Get("/google/callback", s.handleGoogleCallback)
		}
	})
```

---

### Task 4: Wave 1 static verification

- [ ] **Step 1: Verify backend compiles (no Docker needed)**

```powershell
docker run --rm -v "${PWD}/backend":/src -w /src golang:1.23-alpine `
  sh -c "go vet ./... && go build ./..."
```

If Docker not available, use static grep check:
- `google_handlers.go` must not reference `handleGoogleConnect` (old name)
- `auth_handlers.go` must contain `"/google/callback"` OUTSIDE the `r.Group` block
- `store.go` must contain `HasAccount`

```powershell
Select-String -Path "backend/internal/httpapi/google_handlers.go" -Pattern "handleGoogleConnect[^U]"
Select-String -Path "backend/internal/google/store.go" -Pattern "HasAccount"
```

Expected: first returns 0 matches, second returns 1 match.

---

## Wave 2: Android - Google status + CalendarScreen wiring + OCR error

### Task 5: Google DTOs + ChalkboardApi endpoints

**Files:**
- Create: `android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/GoogleDtos.kt`
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/ChalkboardApi.kt`

- [ ] **Step 1: Create GoogleDtos.kt**

```kotlin
package org.greensidegaming.chalkboard.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GoogleStatusResponse(
    @SerialName("connected") val connected: Boolean,
)

@Serializable
data class GoogleConnectUrlResponse(
    @SerialName("url") val url: String,
)
```

- [ ] **Step 2: Add endpoints to ChalkboardApi.kt**

Add after `logout()`:
```kotlin
    @GET("v1/google/status")
    suspend fun googleStatus(): Response<GoogleStatusResponse>

    @GET("v1/google/connect-url")
    suspend fun googleConnectUrl(): Response<GoogleConnectUrlResponse>
```

---

### Task 6: CalendarViewModel - fetch status + expose connect URL event

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarViewModel.kt`

- [ ] **Step 1: Add googleConnected to CalendarUiState**

Replace:
```kotlin
data class CalendarUiState(
    val events: List<CalendarEvent> = emptyList(),
)
```
with:
```kotlin
data class CalendarUiState(
    val events: List<CalendarEvent> = emptyList(),
    val googleConnected: Boolean? = null,
)
```

`null` = status not yet fetched. `true`/`false` = connected/not connected.

- [ ] **Step 2: Add api dependency to CalendarViewModel**

Add `private val api: ChalkboardApi` constructor parameter:
```kotlin
class CalendarViewModel(
    private val syncRepository: SyncRepository,
    private val api: ChalkboardApi,
) : ViewModel() {
```

- [ ] **Step 3: Add imports needed**

Add near top of imports:
```kotlin
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
```

- [ ] **Step 4: Switch uiState to MutableStateFlow and fetch status on init**

Replace the `uiState` StateFlow derivation and add `init` block. The current `uiState` is derived from `syncRepository.calendarEvents`; keep that but merge googleConnected separately.

Add a private backing MutableStateFlow for googleConnected:
```kotlin
    private val _googleConnected = MutableStateFlow<Boolean?>(null)
```

Change `uiState` to combine googleConnected:
```kotlin
    val uiState: StateFlow<CalendarUiState> = combine(
        syncRepository.calendarEvents,
        _googleConnected,
    ) { events, connected ->
        CalendarUiState(events = events, googleConnected = connected)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState(),
    )
```

Add import for combine:
```kotlin
import kotlinx.coroutines.flow.combine
```

Add init block after the uiState declaration:
```kotlin
    init {
        viewModelScope.launch {
            try {
                val resp = api.googleStatus()
                if (resp.isSuccessful) {
                    _googleConnected.value = resp.body()?.connected
                }
            } catch (_: Exception) {
                // status is optional; failure leaves indicator as null (hide it)
            }
        }
    }
```

- [ ] **Step 5: Add getConnectUrl function**

```kotlin
    fun getConnectUrl(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val resp = api.googleConnectUrl()
                onResult(if (resp.isSuccessful) resp.body()?.url else null)
            } catch (_: Exception) {
                onResult(null)
            }
        }
    }
```

- [ ] **Step 6: Update Factory to pass api**

In the `Factory` `initializer` block, change:
```kotlin
CalendarViewModel(syncRepository = app.syncRepository)
```
to:
```kotlin
CalendarViewModel(syncRepository = app.syncRepository, api = app.api)
```

---

### Task 7: CalendarScreen - live indicator + browser intent

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarScreen.kt`

- [ ] **Step 1: Add imports**

Add after existing imports:
```kotlin
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
```

- [ ] **Step 2: Pass viewModel into GoogleSyncRow**

Find the call site of `GoogleSyncRow()` in the main composable and update it to pass the viewModel:
```kotlin
GoogleSyncRow(viewModel = viewModel)
```

- [ ] **Step 3: Rewrite GoogleSyncRow**

Replace the entire `GoogleSyncRow` composable:
```kotlin
@Composable
private fun GoogleSyncRow(viewModel: CalendarViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val connected = state.googleConnected

    val indicatorColor = when (connected) {
        true -> ChalkSuccess
        false -> ChalkBorder
        null -> ChalkBorder
    }
    val statusText = when (connected) {
        true -> "Connected"
        false -> "Not connected"
        null -> "Checking..."
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ChalkBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = MinTapTarget)
                .clickable(enabled = connected != true) {
                    viewModel.getConnectUrl { url ->
                        if (url != null) {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            )
                        }
                    }
                }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(indicatorColor),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Connect Google Calendar",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = ChalkInk,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkPurpleText,
                )
            }
            if (connected != true) {
                Text(text = ">", color = ChalkPurple, fontSize = 18.sp)
            }
        }
    }
}
```

Note: `connected != true` disables the click and hides the chevron when already connected.

---

### Task 8: InboxViewModel OCR error distinction

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxViewModel.kt`

- [ ] **Step 1: Add scanError state**

Add after `_scanning`:
```kotlin
    private val _scanError = MutableStateFlow(false)
    val scanError: StateFlow<Boolean> = _scanError.asStateFlow()
```

- [ ] **Step 2: Update scanReceipt to set error on null return**

`scanReceipt` in SyncRepository returns `emptyList()` both on network failure and on "nothing
found". We need to distinguish them. Change `SyncRepository.scanReceipt` to return `null` on
network failure and `emptyList()` on success-but-nothing-found.

In `SyncRepository.kt`, change:
```kotlin
    suspend fun scanReceipt(imageBytes: ByteArray, mediaType: String): List<OcrLineItem> {
        val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
        val resp = api.scanReceipt(OcrRequest(imageBase64 = b64, mediaType = mediaType))
        val body = resp.body()
        if (!resp.isSuccessful || body == null) return emptyList()
        return body.items.map { it.toDomain() }
    }
```
to:
```kotlin
    suspend fun scanReceipt(imageBytes: ByteArray, mediaType: String): List<OcrLineItem>? {
        return try {
            val b64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val resp = api.scanReceipt(OcrRequest(imageBase64 = b64, mediaType = mediaType))
            val body = resp.body()
            if (!resp.isSuccessful || body == null) null
            else body.items.map { it.toDomain() }
        } catch (e: Exception) {
            null
        }
    }
```

Return type changes from `List<OcrLineItem>` to `List<OcrLineItem>?`. `null` = network/server
failure. `emptyList()` = server responded but found nothing.

- [ ] **Step 3: Update InboxViewModel.scanReceipt to handle null**

Replace the try block in `InboxViewModel.scanReceipt`:
```kotlin
        viewModelScope.launch {
            _scanning.value = true
            _scanError.value = false
            try {
                val result = syncRepository.scanReceipt(imageBytes, mediaType)
                if (result == null) {
                    _scanError.value = true
                } else {
                    _scanDraft.value = result
                }
            } finally {
                _scanning.value = false
            }
        }
```

- [ ] **Step 4: Add clearScanError**

After `clearScanDraft()`:
```kotlin
    fun clearScanError() {
        _scanError.value = false
    }
```

---

### Task 9: InboxScreen - show scan network error

**Files:**
- Modify: `android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxScreen.kt`

- [ ] **Step 1: Collect scanError in InboxScreen**

In the top-level `InboxScreen` composable, add after the existing state collection:
```kotlin
    val scanError by viewModel.scanError.collectAsState()
```

- [ ] **Step 2: Show error banner when scanError is true**

Find where `scanning` is displayed or where the camera/scan trigger lives. Add an auto-dismiss
error banner below the scan action area (before the tab content):

```kotlin
    if (scanError) {
        LaunchedEffect(Unit) {
            delay(3000)
            viewModel.clearScanError()
        }
        Text(
            text = "Could not reach server. Try again.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
```

Add needed imports if missing:
```kotlin
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
```

---

### Task 10: Wave 2 build verification + commit

- [ ] **Step 1: Compile**

```
./gradlew :app:compileDebugKotlin
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 2: Full test suite**

```
./gradlew :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: Commit backend changes**

```
git add backend/internal/google/store.go
git add backend/internal/httpapi/google_handlers.go
git add backend/internal/httpapi/auth_handlers.go
git commit -m "fix(backend): Plan 34 - Google OAuth callback bug + status + connect-url endpoints"
```

- [ ] **Step 4: Commit Android changes**

```
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/GoogleDtos.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/remote/ChalkboardApi.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarViewModel.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/ui/calendar/CalendarScreen.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxViewModel.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/ui/inbox/InboxScreen.kt
git add android/app/src/main/java/org/greensidegaming/chalkboard/data/sync/SyncRepository.kt
git commit -m "feat(android): Plan 34 - Google Calendar status indicator + OCR error state"
```

---

## Self-review

**Spec coverage:**
- Backend OAuth callback bug: Task 2 (remove auth requirement, use state param)
- `GET /v1/google/connect-url`: Task 2 (`handleGoogleConnectURL`)
- `GET /v1/google/status`: Task 2 (`handleGoogleStatus`)
- Route re-registration: Task 3
- `google.Store.HasAccount`: Task 1
- Android DTOs: Task 5
- CalendarViewModel status fetch + getConnectUrl: Task 6
- CalendarScreen live indicator + browser intent: Task 7
- OCR network failure vs empty result: Tasks 8-9

**Placeholder scan:** None.

**Type consistency:**
- `scanReceipt` return type changes to `List<OcrLineItem>?` in SyncRepository; InboxViewModel
  handles `null` explicitly. No other callers of `scanReceipt` in production code.
- `CalendarUiState.googleConnected: Boolean?` consumed in `GoogleSyncRow` via `when` - all three
  cases (null/true/false) handled.
- `GoogleStatusResponse.connected` field matches backend JSON key `"connected"`.
- `GoogleConnectUrlResponse.url` matches backend JSON key `"url"`.

## Deferred to Plan 35

- Deep link / intent filter for `chalkboard://google/connected`: requires AndroidManifest changes
  and a `handleGoogleCallback` redirect to that scheme instead of JSON. After Plan 35, the user
  returns to the app automatically and the status indicator refreshes.
- CalendarViewModel `refreshStatus()` call on resume (needs `Lifecycle.Event.ON_RESUME` observer).
