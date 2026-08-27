package httpapi

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/recipes"
	"github.com/chalkboard/api/internal/shopping"
)

func postShoppingAggregate(t *testing.T, h http.Handler, token string, req shoppingAggregateRequest) shopping.Result {
	t.Helper()
	var buf bytes.Buffer
	if err := json.NewEncoder(&buf).Encode(req); err != nil {
		t.Fatalf("encode: %v", err)
	}
	httpReq := httptest.NewRequest(http.MethodPost, "/v1/shopping/aggregate", &buf)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)
	if rec.Code != http.StatusOK {
		t.Fatalf("aggregate status = %d, want 200; body=%s", rec.Code, rec.Body.String())
	}
	var resp shopping.Result
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode aggregate: %v; body=%s", err, rec.Body.String())
	}
	return resp
}

func aislesRoundtrip(t *testing.T, h http.Handler, token, method, body string) string {
	t.Helper()
	var rdr *bytes.Buffer
	if body == "" {
		rdr = &bytes.Buffer{}
	} else {
		rdr = bytes.NewBufferString(body)
	}
	httpReq := httptest.NewRequest(method, "/v1/shopping/aisles", rdr)
	httpReq.Header.Set("Content-Type", "application/json")
	httpReq.Header.Set("Authorization", "Bearer "+token)
	rec := httptest.NewRecorder()
	h.ServeHTTP(rec, httpReq)
	if rec.Code != http.StatusOK {
		t.Fatalf("%s aisles status = %d, want 200; body=%s", method, rec.Code, rec.Body.String())
	}
	var resp aislesResponse
	if err := json.Unmarshal(rec.Body.Bytes(), &resp); err != nil {
		t.Fatalf("decode aisles: %v; body=%s", err, rec.Body.String())
	}
	return resp.Conf
}

func TestIntegrationShoppingAggregate(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Shopping House")

	id1 := newUUID(t)
	id2 := newUUID(t)
	postRecipesSync(t, h, token, recipesSyncRequest{
		Since: 0,
		Mutations: []recipes.Recipe{
			{ID: id1, Title: "A", CookSource: "@flour{100%g}\n@salt{}", UpdatedTs: 100},
			{ID: id2, Title: "B", CookSource: "@flour{50%g}\n@onion{2}", UpdatedTs: 100},
		},
	})

	res := postShoppingAggregate(t, h, token, shoppingAggregateRequest{
		RecipeIDs: []string{id1, id2},
		Scale:     2,
	})

	var flour shopping.LineItem
	found := false
	for _, a := range res.Aisles {
		for _, it := range a.Items {
			if it.Name == "flour" && it.Unit == "g" {
				flour = it
				found = true
			}
		}
	}
	if !found {
		t.Fatalf("flour not found in aisles: %+v", res)
	}
	if flour.Quantity != 300 {
		t.Fatalf("flour = %v, want (100+50)*2 = 300", flour.Quantity)
	}

	onionInProduce := false
	for _, a := range res.Aisles {
		if a.Name == "Produce" {
			for _, it := range a.Items {
				if it.Name == "onion" {
					onionInProduce = true
				}
			}
		}
	}
	if !onionInProduce {
		t.Fatalf("onion should be grouped under Produce: %+v", res.Aisles)
	}
}

func TestIntegrationShoppingAislesRoundtrip(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Aisle House")

	got := aislesRoundtrip(t, h, token, http.MethodGet, "")
	if got != shopping.DefaultAisleConf {
		t.Fatalf("initial GET should return DefaultAisleConf, got %q", got)
	}

	custom := "[Snacks]\nchips\n"
	aislesRoundtrip(t, h, token, http.MethodPut, `{"conf":"[Snacks]\nchips\n"}`)

	after := aislesRoundtrip(t, h, token, http.MethodGet, "")
	if after != custom {
		t.Fatalf("GET after PUT = %q, want %q", after, custom)
	}
}
