package httpapi

import (
	"io"
	"log"
	"net/http"
	"regexp"
	"time"

	"github.com/go-chi/chi/v5"
)

const maxDocumentFileBytes = 10 << 20 // 10 MiB

var uuidPattern = regexp.MustCompile(`^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$`)

// fileRequest checks the caller and file id, and allows a slow connection more
// time than the server-wide write timeout.
func fileRequest(w http.ResponseWriter, r *http.Request) (householdID, id string, ok bool) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return "", "", false
	}
	id = chi.URLParam(r, "id")
	if !uuidPattern.MatchString(id) {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "invalid file id"})
		return "", "", false
	}
	// Not supported by test recorders; the default timeout then applies.
	_ = http.NewResponseController(w).SetWriteDeadline(time.Now().Add(2 * time.Minute))
	return principal.HouseholdID, id, true
}

func (s *Server) handleDocumentFileUpload(w http.ResponseWriter, r *http.Request) {
	householdID, id, ok := fileRequest(w, r)
	if !ok {
		return
	}
	data, err := io.ReadAll(http.MaxBytesReader(w, r.Body, maxDocumentFileBytes))
	if err != nil {
		writeJSON(w, http.StatusRequestEntityTooLarge, map[string]string{"error": "file too large"})
		return
	}
	if err := s.documents.SaveFile(r.Context(), householdID, id, data); err != nil {
		log.Printf("document file upload: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	w.WriteHeader(http.StatusNoContent)
}

func (s *Server) handleDocumentFileDownload(w http.ResponseWriter, r *http.Request) {
	householdID, id, ok := fileRequest(w, r)
	if !ok {
		return
	}
	data, found, err := s.documents.LoadFile(r.Context(), householdID, id)
	if err != nil {
		log.Printf("document file download: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}
	if !found {
		writeJSON(w, http.StatusNotFound, map[string]string{"error": "not found"})
		return
	}
	// Served as opaque bytes: the client takes the type from the document row.
	w.Header().Set("Content-Type", "application/octet-stream")
	w.Header().Set("X-Content-Type-Options", "nosniff")
	_, _ = w.Write(data)
}
