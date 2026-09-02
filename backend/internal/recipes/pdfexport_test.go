package recipes

import (
	"bytes"
	"context"
	"testing"
)

func TestExportPDF_StartsWithPDFHeader(t *testing.T) {
	pdf, err := exportPDFFromRecipes([]Recipe{
		{
			ID:         "r1",
			Title:      "Spaghetti",
			Minutes:    25,
			CookSource: "@pasta{200%g}\n\nBoil the pasta.\nDrain and serve.",
		},
		{
			ID:          "r2",
			Title:       "Tacos",
			Minutes:     35,
			Ingredients: "chicken\ntortillas",
			Steps:       "Roast chicken.\nWarm tortillas.",
		},
	})
	if err != nil {
		t.Fatalf("exportPDFFromRecipes: %v", err)
	}
	if len(pdf) == 0 {
		t.Fatal("expected non-empty PDF bytes")
	}
	if !bytes.HasPrefix(pdf, []byte("%PDF-")) {
		prefix := pdf
		if len(prefix) > 20 {
			prefix = prefix[:20]
		}
		t.Fatalf("PDF does not start with %%PDF- header; got %q", prefix)
	}
}

func TestExportPDF_EmptyRecipeList(t *testing.T) {
	pdf, err := exportPDFFromRecipes(nil)
	if err != nil {
		t.Fatalf("exportPDFFromRecipes empty: %v", err)
	}
	if !bytes.HasPrefix(pdf, []byte("%PDF-")) {
		t.Fatal("empty-recipe PDF does not start with %PDF-")
	}
}

func TestExportPDF_NilStore(t *testing.T) {
	defer func() {
		if r := recover(); r != nil {
			t.Fatalf("ExportPDF panicked with nil store: %v", r)
		}
	}()
	_, err := ExportPDF(context.Background(), "hh-1", nil)
	if err == nil {
		t.Fatal("expected error for nil store, got nil")
	}
}

func exportPDFFromRecipes(list []Recipe) ([]byte, error) {
	p := newPDFBuilder()
	p.addCoverPage("My Cookbook")
	for _, rc := range list {
		parsed, _ := Parse(rc.CookSource)
		p.addRecipePage(rc, parsed)
	}
	return p.build(), nil
}
