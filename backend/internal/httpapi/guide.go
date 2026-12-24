package httpapi

import (
	"bytes"
	_ "embed"
	"net/http"

	"github.com/yuin/goldmark"
	"github.com/yuin/goldmark/extension"
)

// The guide is the same text people read in the app: Settings opens /guide.
//
//go:embed guide/USER_GUIDE.md
var guideMarkdown []byte

const guideTitle = "The Chalkboard - User Guide"

// renderedGuide is built once at startup; the markdown is embedded, so it cannot fail at request time.
var renderedGuide = func() []byte {
	// The shell prints the title, so drop the markdown's own first heading.
	_, text, _ := bytes.Cut(guideMarkdown, []byte("\n"))
	var buf bytes.Buffer
	md := goldmark.New(goldmark.WithExtensions(extension.Table))
	if err := md.Convert(text, &buf); err != nil {
		panic(err)
	}
	return renderPage("page", guideTitle, buf.String())
}()

func (s *Server) handleGuidePage(w http.ResponseWriter, _ *http.Request) {
	writeShell(w, http.StatusOK, "public, max-age=300", renderedGuide)
}
