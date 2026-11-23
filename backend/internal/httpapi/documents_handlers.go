package httpapi

import (
	"log"
	"net/http"

	"github.com/chalkboard/api/internal/documents"
)

type documentsSyncRequest struct {
	Since     int64                `json:"since"`
	Mutations []documents.Document `json:"mutations"`
}

type documentsSyncResponse struct {
	Cursor    int64                `json:"cursor"`
	Documents []documents.Document `json:"documents"`
}

func (s *Server) handleDocumentsSync(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req documentsSyncRequest
	if !decodeJSON(w, r, &req) {
		return
	}
	if len(req.Mutations) > maxMutations {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "too many mutations"})
		return
	}

	res, err := s.documents.SyncDocuments(r.Context(), principal.HouseholdID, req.Since, req.Mutations)
	if err != nil {
		log.Printf("documents sync: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	resp := documentsSyncResponse{Cursor: res.Cursor, Documents: res.Documents}
	if resp.Documents == nil {
		resp.Documents = []documents.Document{}
	}
	writeJSON(w, http.StatusOK, resp)
}
