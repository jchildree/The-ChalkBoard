package httpapi

import (
	"log"
	"net/http"
	"strings"

	"github.com/chalkboard/api/internal/shoplist"
	"github.com/chalkboard/api/internal/shopping"
)

type shopListSyncRequest struct {
	Since     int64           `json:"since"`
	Mutations []shoplist.Item `json:"mutations"`
}

type shopListSyncResponse struct {
	Cursor int64           `json:"cursor"`
	Items  []shoplist.Item `json:"items"`
}

// fillBlankAisles sorts items added without an aisle, so nothing is left unsorted.
// An aisle the user picked is never overwritten.
func (s *Server) fillBlankAisles(r *http.Request, householdID string, muts []shoplist.Item) error {
	var conf map[string]string
	for i := range muts {
		if muts[i].Deleted || strings.TrimSpace(muts[i].Aisle) != "" {
			continue
		}
		if conf == nil {
			text, err := s.shopping.GetAisleConf(r.Context(), householdID)
			if err != nil {
				return err
			}
			conf = shopping.ParseAisleConf(text)
		}
		muts[i].Aisle = shopping.CategoryFor(muts[i].Name, conf)
	}
	return nil
}

func (s *Server) handleShopListSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req shopListSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}
	for _, m := range req.Mutations {
		if m.ID == "" || (!m.Deleted && m.Name == "") {
			writeJSON(w, http.StatusBadRequest, map[string]string{"error": "item needs id and name"})
			return
		}
	}

	if err := s.fillBlankAisles(r, principal.HouseholdID, req.Mutations); err != nil {
		log.Printf("shopping-list aisles: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	res, err := s.shopList.Sync(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("shopping-list sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := shopListSyncResponse{Cursor: res.Cursor, Items: res.Items}
	if resp.Items == nil {
		resp.Items = []shoplist.Item{}
	}
	writeJSON(w, http.StatusOK, resp)
}
