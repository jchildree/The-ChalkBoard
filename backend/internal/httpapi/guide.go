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

const guideHead = `<!doctype html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>The Chalkboard - User Guide</title>
<style>
body{font:16px/1.55 system-ui,sans-serif;max-width:46rem;margin:0 auto;padding:1rem;color:#2a2238}
table{border-collapse:collapse;display:block;overflow-x:auto}
th,td{border:1px solid #d9cfe8;padding:.35rem .6rem;text-align:left}
blockquote{margin-left:0;padding-left:1rem;border-left:4px solid #b79adf;color:#5b4f73}
code{background:#f3eefa;padding:0 .25rem;border-radius:4px}
</style></head>
<body>
`

// renderGuide is built once at startup; the markdown is embedded, so it cannot fail at request time.
var renderedGuide = func() []byte {
	var buf bytes.Buffer
	buf.WriteString(guideHead)
	md := goldmark.New(goldmark.WithExtensions(extension.Table))
	if err := md.Convert(guideMarkdown, &buf); err != nil {
		panic(err)
	}
	buf.WriteString("</body>\n</html>\n")
	return buf.Bytes()
}()

func (s *Server) handleGuidePage(w http.ResponseWriter, _ *http.Request) {
	w.Header().Set("Content-Type", "text/html; charset=utf-8")
	w.Header().Set("Cache-Control", "public, max-age=300")
	_, _ = w.Write(renderedGuide)
}
