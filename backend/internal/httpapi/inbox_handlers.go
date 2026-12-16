package httpapi

import (
	"encoding/base64"
	"errors"
	"log"
	"net/http"
	"strconv"

	"github.com/chalkboard/api/internal/inbox"
)

type ocrRequest struct {
	ImageBase64 string `json:"image_base64"`
	MediaType   string `json:"media_type"`
}

type ocrLineItem struct {
	Name       string `json:"name"`
	Quantity   int    `json:"quantity"`
	Unit       string `json:"unit"`
	PriceCents int    `json:"price_cents"`
}

type ocrResponse struct {
	Items []ocrLineItem `json:"items"`
}

func (s *Server) handleInboxOCR(w http.ResponseWriter, r *http.Request) {
	principal, ok := PrincipalFrom(r.Context())
	if !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req ocrRequest
	// Room for the largest image plus the JSON around it.
	if !decodeJSONUpTo(w, r, &req, maxBase64Size+1024) {
		return
	}
	if req.ImageBase64 == "" {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "image_base64 is required"})
		return
	}
	if len(req.ImageBase64) > maxBase64Size {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "image too large"})
		return
	}
	mediaType := req.MediaType
	if mediaType == "" {
		mediaType = "image/jpeg"
	}

	image, err := base64.StdEncoding.DecodeString(req.ImageBase64)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]string{"error": "image_base64 is not valid base64"})
		return
	}

	if s.ocrQuota != nil {
		if err := s.ocrQuota.Take(r.Context(), principal.HouseholdID); err != nil {
			var qe *inbox.QuotaError
			if errors.As(err, &qe) {
				w.Header().Set("Retry-After", strconv.Itoa(int(qe.RetryAfter.Seconds())))
				writeJSON(w, http.StatusTooManyRequests, map[string]string{"error": qe.Error(), "scope": qe.Scope})
				return
			}
			log.Printf("inbox ocr quota: %v", err)
			writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
			return
		}
	}

	items, err := s.ocr.Extract(r.Context(), mediaType, image)
	if err != nil {
		log.Printf("inbox ocr: %v", err)
		writeJSON(w, http.StatusInternalServerError, map[string]string{"error": "internal error"})
		return
	}

	out := make([]ocrLineItem, len(items))
	for i, it := range items {
		out[i] = ocrLineItem(it)
	}
	writeJSON(w, http.StatusOK, ocrResponse{Items: out})
}
