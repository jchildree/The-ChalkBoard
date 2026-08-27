package httpapi

import (
	"encoding/base64"
	"log"
	"net/http"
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
	if _, ok := PrincipalFrom(r.Context()); !ok {
		writeJSON(w, http.StatusUnauthorized, map[string]string{"error": "unauthorized"})
		return
	}

	var req ocrRequest
	if !decodeJSON(w, r, &req) {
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
