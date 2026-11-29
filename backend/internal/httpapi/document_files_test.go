package httpapi

import (
	"bytes"
	"net/http"
	"net/http/httptest"
	"testing"

	"github.com/chalkboard/api/internal/documents"
)

func TestIntegrationDocumentFilesAreHouseholdScoped(t *testing.T) {
	h := integrationServer(t)
	owner := signupToken(t, h, "File House")
	other := signupToken(t, h, "Other House")
	id := newUUID(t)

	do := func(method, token string, body []byte) *httptest.ResponseRecorder {
		req := httptest.NewRequest(method, "/v1/documents/files/"+id, bytes.NewReader(body))
		req.Header.Set("Authorization", "Bearer "+token)
		rec := httptest.NewRecorder()
		h.ServeHTTP(rec, req)
		return rec
	}

	if rec := do(http.MethodPut, owner, []byte("warranty")); rec.Code != http.StatusNoContent {
		t.Fatalf("upload status = %d; body=%s", rec.Code, rec.Body.String())
	}
	if rec := do(http.MethodGet, owner, nil); rec.Code != http.StatusOK || rec.Body.String() != "warranty" {
		t.Fatalf("download = %d %q", rec.Code, rec.Body.String())
	}
	if rec := do(http.MethodGet, other, nil); rec.Code != http.StatusNotFound {
		t.Fatalf("other household status = %d, want 404", rec.Code)
	}
	if rec := do(http.MethodPut, owner, make([]byte, maxDocumentFileBytes+1)); rec.Code != http.StatusRequestEntityTooLarge {
		t.Fatalf("oversize status = %d, want 413", rec.Code)
	}
}

func TestIntegrationDocumentsSyncKeepsFieldsOmittedByOldClients(t *testing.T) {
	h := integrationServer(t)
	token := signupToken(t, h, "Old Client House")
	id := newUUID(t)
	text, files := "Dishwasher warranty", `[{"id":"x"}]`

	doc := documents.Document{ID: id, Kind: "document", Status: "draft", Title: "Warranty", UpdatedTs: 100, Description: &text, Files: &files}
	postDocumentsSync(t, h, token, documentsSyncRequest{Mutations: []documents.Document{doc}})

	doc.UpdatedTs, doc.Description, doc.Files = 200, nil, nil
	resp := postDocumentsSync(t, h, token, documentsSyncRequest{Mutations: []documents.Document{doc}})
	got, ok := findDocument(resp.Documents, id)
	if !ok || got.Description == nil || *got.Description != text || got.Files == nil || *got.Files != files {
		t.Fatalf("description/files lost: %+v", got)
	}
}
