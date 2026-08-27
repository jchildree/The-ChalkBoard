package recipes

import (
	"bytes"
	"context"
	"fmt"
	"strings"
)

// ExportPDF generates a PDF containing all non-deleted household recipes.
// The output is a valid PDF 1.4 byte stream ready to write to an HTTP response.
func ExportPDF(ctx context.Context, householdID string, store *Store) ([]byte, error) {
	if store == nil {
		return nil, fmt.Errorf("store is nil")
	}
	list, err := store.ListHousehold(ctx, householdID)
	if err != nil {
		return nil, err
	}

	p := newPDFBuilder()
	p.addCoverPage("My Cookbook")
	for _, rc := range list {
		parsed, _ := Parse(rc.CookSource)
		p.addRecipePage(rc, parsed)
	}
	return p.build(), nil
}

type pdfBuilder struct {
	pages []pdfPage
}

type pdfPage struct {
	lines []string // each entry is one rendered line of text
}

func newPDFBuilder() *pdfBuilder {
	return &pdfBuilder{}
}

func (p *pdfBuilder) addCoverPage(title string) {
	pg := pdfPage{}
	pg.lines = append(pg.lines, "~title:"+title)
	pg.lines = append(pg.lines, "~body:A collection of your household recipes.")
	p.pages = append(p.pages, pg)
}

func (p *pdfBuilder) addRecipePage(rc Recipe, parsed ParsedRecipe) {
	pg := pdfPage{}
	pg.lines = append(pg.lines, "~title:"+rc.Title)

	if parsed.Servings > 0 {
		pg.lines = append(pg.lines, fmt.Sprintf("~section:Servings: %d", parsed.Servings))
	}
	if rc.Minutes > 0 {
		pg.lines = append(pg.lines, fmt.Sprintf("~section:Time: %d min", rc.Minutes))
	}

	if len(parsed.Ingredients) > 0 {
		pg.lines = append(pg.lines, "~section:Ingredients")
		for _, ing := range parsed.Ingredients {
			label := ing.Name
			if ing.Quantity > 0 {
				qty := formatQtyFloat(ing.Quantity)
				if ing.Unit != "" {
					label = qty + " " + ing.Unit + " " + ing.Name
				} else {
					label = qty + " " + ing.Name
				}
			}
			pg.lines = append(pg.lines, "~bullet:"+label)
		}
	} else if rc.Ingredients != "" {
		pg.lines = append(pg.lines, "~section:Ingredients")
		for _, line := range strings.Split(rc.Ingredients, "\n") {
			line = strings.TrimSpace(line)
			if line != "" {
				pg.lines = append(pg.lines, "~bullet:"+line)
			}
		}
	}

	if len(parsed.Steps) > 0 {
		pg.lines = append(pg.lines, "~section:Steps")
		for i, step := range parsed.Steps {
			pg.lines = append(pg.lines, fmt.Sprintf("~step:%d. %s", i+1, step))
		}
	} else if rc.Steps != "" {
		pg.lines = append(pg.lines, "~section:Steps")
		i := 1
		for _, line := range strings.Split(rc.Steps, "\n") {
			line = strings.TrimSpace(line)
			if line != "" {
				pg.lines = append(pg.lines, fmt.Sprintf("~step:%d. %s", i, line))
				i++
			}
		}
	}

	p.pages = append(p.pages, pg)
}

func formatQtyFloat(v float64) string {
	if v == float64(int64(v)) {
		return fmt.Sprintf("%d", int64(v))
	}
	return fmt.Sprintf("%.2g", v)
}

func (p *pdfBuilder) build() []byte {
	const pageWidth = 595.28  // A4 points
	const pageHeight = 841.89 // A4 points
	const margin = 50.0
	const lineHeight = 16.0
	const titleSize = 24.0
	const sectionSize = 13.0
	const bodySize = 11.0

	type obj struct {
		id  int
		buf string
	}

	var objects []obj
	nextID := 1

	alloc := func(content string) int {
		id := nextID
		nextID++
		objects = append(objects, obj{id: id, buf: content})
		return id
	}

	fontID := alloc("<<\n/Type /Font\n/Subtype /Type1\n/BaseFont /Helvetica\n/Encoding /WinAnsiEncoding\n>>")
	fontBoldID := alloc("<<\n/Type /Font\n/Subtype /Type1\n/BaseFont /Helvetica-Bold\n/Encoding /WinAnsiEncoding\n>>")

	var pageIDs []int
	var contentIDs []int

	for _, pg := range p.pages {
		// build content stream
		var cs bytes.Buffer
		cs.WriteString("BT\n")
		y := pageHeight - margin

		for _, raw := range pg.lines {
			kind, text, _ := strings.Cut(raw, ":")
			switch kind {
			case "~title":
				cs.WriteString(fmt.Sprintf("/F2 %.2f Tf\n", titleSize))
				cs.WriteString(fmt.Sprintf("1 0 0 1 %.2f %.2f Tm\n", margin, y))
				cs.WriteString(fmt.Sprintf("(%s) Tj\n", pdfEscape(text)))
				y -= titleSize + 8
			case "~section":
				y -= 8
				cs.WriteString(fmt.Sprintf("/F2 %.2f Tf\n", sectionSize))
				cs.WriteString(fmt.Sprintf("1 0 0 1 %.2f %.2f Tm\n", margin, y))
				cs.WriteString(fmt.Sprintf("(%s) Tj\n", pdfEscape(text)))
				y -= lineHeight
			case "~bullet":
				cs.WriteString(fmt.Sprintf("/F1 %.2f Tf\n", bodySize))
				cs.WriteString(fmt.Sprintf("1 0 0 1 %.2f %.2f Tm\n", margin+12, y))
				cs.WriteString(fmt.Sprintf("(- %s) Tj\n", pdfEscape(text)))
				y -= lineHeight
			case "~step":
				cs.WriteString(fmt.Sprintf("/F1 %.2f Tf\n", bodySize))
				cs.WriteString(fmt.Sprintf("1 0 0 1 %.2f %.2f Tm\n", margin+12, y))
				cs.WriteString(fmt.Sprintf("(%s) Tj\n", pdfEscape(text)))
				y -= lineHeight
			case "~body":
				cs.WriteString(fmt.Sprintf("/F1 %.2f Tf\n", bodySize))
				cs.WriteString(fmt.Sprintf("1 0 0 1 %.2f %.2f Tm\n", margin, y))
				cs.WriteString(fmt.Sprintf("(%s) Tj\n", pdfEscape(text)))
				y -= lineHeight
			}
			if y < margin+20 {
				break
			}
		}
		cs.WriteString("ET\n")

		stream := cs.String()
		contentBody := fmt.Sprintf("<< /Length %d >>\nstream\n%send stream", len(stream), stream)
		cid := alloc(contentBody)
		contentIDs = append(contentIDs, cid)

		pageBody := fmt.Sprintf(
			"<<\n/Type /Page\n/Parent 2 0 R\n/MediaBox [0 0 %.2f %.2f]\n/Contents %d 0 R\n/Resources << /Font << /F1 %d 0 R /F2 %d 0 R >> >>\n>>",
			pageWidth, pageHeight, cid, fontID, fontBoldID,
		)
		pid := alloc(pageBody)
		pageIDs = append(pageIDs, pid)
	}

	var kidRefs []string
	for _, pid := range pageIDs {
		kidRefs = append(kidRefs, fmt.Sprintf("%d 0 R", pid))
	}
	kidsStr := "[" + strings.Join(kidRefs, " ") + "]"

	pagesBody := fmt.Sprintf("<<\n/Type /Pages\n/Kids %s\n/Count %d\n>>", kidsStr, len(pageIDs))
	pagesID := alloc(pagesBody)

	catalogBody := fmt.Sprintf("<<\n/Type /Catalog\n/Pages %d 0 R\n>>", pagesID)
	catalogID := alloc(catalogBody)

	for i := range objects {
		objects[i].buf = strings.ReplaceAll(objects[i].buf, "/Parent 2 0 R", fmt.Sprintf("/Parent %d 0 R", pagesID))
	}

	var out bytes.Buffer
	out.WriteString("%PDF-1.4\n")

	offsets := make(map[int]int)
	for _, o := range objects {
		offsets[o.id] = out.Len()
		fmt.Fprintf(&out, "%d 0 obj\n%s\nendobj\n", o.id, o.buf)
	}

	xrefOffset := out.Len()
	total := len(objects) + 1
	fmt.Fprintf(&out, "xref\n0 %d\n", total)
	fmt.Fprintf(&out, "0000000000 65535 f \n")
	for i := 1; i < total; i++ {
		fmt.Fprintf(&out, "%010d 00000 n \n", offsets[i])
	}

	fmt.Fprintf(&out, "trailer\n<<\n/Size %d\n/Root %d 0 R\n>>\n", total, catalogID)
	fmt.Fprintf(&out, "startxref\n%d\n%%%%EOF\n", xrefOffset)

	return out.Bytes()
}

func pdfEscape(s string) string {
	s = strings.ReplaceAll(s, "\\", "\\\\")
	s = strings.ReplaceAll(s, "(", "\\(")
	s = strings.ReplaceAll(s, ")", "\\)")
	// WinAnsiEncoding only covers 0x20-0x7e; higher bytes corrupt the stream.
	var b strings.Builder
	for i := 0; i < len(s); i++ {
		c := s[i]
		if c >= 0x20 && c <= 0x7e {
			b.WriteByte(c)
		} else {
			b.WriteByte('?')
		}
	}
	return b.String()
}
