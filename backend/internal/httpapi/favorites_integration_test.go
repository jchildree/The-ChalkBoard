package httpapi

import (
	"encoding/json"
	"net/http"
	"testing"

	"github.com/chalkboard/api/internal/prefs"
)

func syncFavorites(t *testing.T, h http.Handler, token string, favs ...map[string]any) []prefs.Favorite {
	t.Helper()
	if favs == nil {
		favs = []map[string]any{}
	}
	code, _, raw := do(t, h, http.MethodPost, "/v1/household/favorites/sync", token, map[string]any{"favorites": favs})
	if code != http.StatusOK {
		t.Fatalf("favorites sync = %d; body=%s", code, raw)
	}
	var resp favoritesBody
	if err := json.Unmarshal([]byte(raw), &resp); err != nil {
		t.Fatalf("decode: %v; body=%s", err, raw)
	}
	return resp.Favorites
}

func fav(recipe string, on bool, ts int64) map[string]any {
	return map[string]any{"recipe_id": recipe, "favorite": on, "updated_ts": ts}
}

func TestIntegrationFavoritesNewestWins(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Favorite House")

	syncFavorites(t, h, token, fav("r1", true, 100))
	got := syncFavorites(t, h, token, fav("r1", false, 50))
	if len(got) != 1 || !got[0].Favorite {
		t.Fatalf("stale write won: %v", got)
	}
	got = syncFavorites(t, h, token, fav("r1", false, 200))
	if got[0].Favorite {
		t.Fatalf("newer write lost: %v", got)
	}
}

func TestIntegrationFavoritesArePerPerson(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Shared House")
	code, other := acceptInvite(t, h, admin, "adult", uniqueEmail("adult"))
	if code != http.StatusCreated {
		t.Fatalf("invite = %d", code)
	}
	stranger := signupToken(t, h, "Other House")

	syncFavorites(t, h, admin, fav("r1", true, 100))
	if got := syncFavorites(t, h, other); len(got) != 0 {
		t.Fatalf("another member saw them: %v", got)
	}
	if got := syncFavorites(t, h, stranger); len(got) != 0 {
		t.Fatalf("another household saw them: %v", got)
	}
}

func TestIntegrationFavoritesRefuseKids(t *testing.T) {
	h := integrationServer(t)
	admin := signupToken(t, h, "Kid House")
	code, kid := acceptInvite(t, h, admin, "kid", "kid"+uniqueEmail("")[1:6])
	if code != http.StatusCreated {
		t.Fatalf("invite = %d", code)
	}
	code, _, _ = do(t, h, http.MethodPost, "/v1/household/favorites/sync", kid, map[string]any{"favorites": []any{}})
	if code != http.StatusForbidden {
		t.Fatalf("kid = %d, want 403", code)
	}
}
