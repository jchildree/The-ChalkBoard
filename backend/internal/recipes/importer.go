package recipes

import (
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"regexp"
	"strings"
	"syscall"
	"time"
)

// ImportedRecipe is the result of a URL import before it is persisted.
type ImportedRecipe struct {
	CookSource  string   `json:"cookSource"`
	Title       string   `json:"title"`
	Ingredients []string `json:"ingredients"`
	Steps       []string `json:"steps,omitempty"`
	Description string   `json:"description,omitempty"`
	Minutes     int      `json:"minutes,omitempty"`
	Cuisine     string   `json:"cuisine,omitempty"`
	ImageURL    string   `json:"imageUrl,omitempty"`
}

// ChalkyClient is the subset of chalky.Client used by the importer.
type ChalkyClient interface {
	Prompt(ctx context.Context, prompt string) (string, error)
}

// ErrNoStructuredData means the page had no recipe data and no AI fallback ran.
var ErrNoStructuredData = errors.New("no structured recipe data found")

// The URL comes from the user, so the server must not reach its own network
// with it. Control runs on the resolved address, redirects included.
var importHTTPClient = &http.Client{
	Timeout: 10 * time.Second,
	Transport: &http.Transport{
		DialContext: (&net.Dialer{Timeout: 5 * time.Second, Control: publicOnly}).DialContext,
	},
}

func publicOnly(_, address string, _ syscall.RawConn) error {
	host, _, err := net.SplitHostPort(address)
	if err != nil {
		return err
	}
	ip := net.ParseIP(host)
	if ip == nil || !ip.IsGlobalUnicast() || ip.IsPrivate() {
		return fmt.Errorf("address %s is not public", host)
	}
	return nil
}

// ImportFromURL fetches a recipe URL and converts it to Cooklang.
// Tries JSON-LD first, then heuristic HTML, then Claude fallback.
func ImportFromURL(ctx context.Context, rawURL string, claudeClient ChalkyClient) (*ImportedRecipe, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, rawURL, nil)
	if err != nil {
		return nil, fmt.Errorf("build request: %w", err)
	}
	req.Header.Set("User-Agent", "ChalkBoard/1.0 recipe-import")

	resp, err := importHTTPClient.Do(req)
	if err != nil {
		return nil, fmt.Errorf("fetch url: %w", err)
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("the site answered %d", resp.StatusCode)
	}

	body, err := io.ReadAll(io.LimitReader(resp.Body, 2<<20))
	if err != nil {
		return nil, fmt.Errorf("read body: %w", err)
	}
	html := string(body)

	if r := ExtractJSONLD(html); r != nil {
		return r, nil
	}

	if r := extractHeuristic(html); r != nil {
		return r, nil
	}

	if claudeClient == nil {
		return nil, ErrNoStructuredData
	}

	prompt := buildImportPrompt(rawURL, html)
	cookSrc, err := claudeClient.Prompt(ctx, prompt)
	if err != nil {
		return nil, fmt.Errorf("claude fallback: %w", err)
	}
	cookSrc = strings.TrimSpace(cookSrc)

	r := &ImportedRecipe{CookSource: cookSrc}
	attachParsedIngredients(r)
	return r, nil
}

// attachParsedIngredients populates ImportedRecipe.Ingredients from its
// CookSource so callers have ingredient names without re-parsing.
func attachParsedIngredients(r *ImportedRecipe) {
	if r.CookSource == "" {
		return
	}
	parsed, err := Parse(r.CookSource)
	if err != nil || len(parsed.Ingredients) == 0 {
		return
	}
	names := make([]string, len(parsed.Ingredients))
	for i, ing := range parsed.Ingredients {
		names[i] = ing.Name
	}
	r.Ingredients = names
}

var (
	h1Re          = regexp.MustCompile(`(?i)<h1[^>]*>([\s\S]*?)</h1>`)
	tagStripRe    = regexp.MustCompile(`<[^>]+>`)
	ingredientRe  = regexp.MustCompile(`(?i)class="[^"]*ingredient[^"]*"`)
	instructionRe = regexp.MustCompile(`(?i)class="[^"]*(?:instruction|step)[^"]*"`)
	liTagRe       = regexp.MustCompile(`(?i)<li[^>]*>([\s\S]*?)</li>`)
	pTagRe        = regexp.MustCompile(`(?i)<p[^>]*>([\s\S]*?)</p>`)
	divTagRe      = regexp.MustCompile(`(?i)<div[^>]*>([\s\S]*?)</div>`)
)

func stripTags(s string) string {
	return strings.TrimSpace(tagStripRe.ReplaceAllString(s, ""))
}

func extractHeuristic(html string) *ImportedRecipe {
	title := ""
	if m := h1Re.FindStringSubmatch(html); m != nil {
		title = stripTags(m[1])
	}
	if title == "" {
		return nil
	}

	var ingredients []string
	var steps []string

	// Walk all tags with class containing "ingredient" or "instruction".
	for _, blockMatch := range liTagRe.FindAllStringSubmatch(html, -1) {
		outer := blockMatch[0]
		text := stripTags(blockMatch[1])
		if text == "" {
			continue
		}
		if ingredientRe.MatchString(outer) {
			ingredients = append(ingredients, text)
		} else if instructionRe.MatchString(outer) {
			steps = append(steps, text)
		}
	}

	// Fall back to <p> and <div> when <li> yielded nothing.
	if len(ingredients) == 0 {
		for _, m := range append(pTagRe.FindAllStringSubmatch(html, -1), divTagRe.FindAllStringSubmatch(html, -1)...) {
			outer := m[0]
			text := stripTags(m[1])
			if text == "" {
				continue
			}
			if ingredientRe.MatchString(outer) {
				ingredients = append(ingredients, text)
			} else if instructionRe.MatchString(outer) {
				steps = append(steps, text)
			}
		}
	}

	if len(ingredients) == 0 && len(steps) == 0 {
		return nil
	}

	cookSrc := buildCookSource("", ingredients, steps)
	return &ImportedRecipe{
		CookSource:  cookSrc,
		Title:       title,
		Ingredients: ingredients,
		Steps:       steps,
	}
}

func buildImportPrompt(url, html string) string {
	const maxHTML = 8000
	excerpt := html
	if len(excerpt) > maxHTML {
		excerpt = excerpt[:maxHTML]
	}
	return "Convert the following recipe web page into Cooklang format. " +
		"Output only the Cooklang source, no explanation.\n\n" +
		"URL: " + url + "\n\n" +
		"HTML (truncated):\n" + excerpt
}
