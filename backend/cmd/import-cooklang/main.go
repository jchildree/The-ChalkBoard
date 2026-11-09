// Command import-cooklang turns a checkout of github.com/nicholaswilde/recipes
// (Apache-2.0) into a SQL migration of library recipes. It dedupes against the
// recipes the app already ships and against itself, links each recipe to the
// image the website uses, and keeps two starter recipes per category visible
// to every household (the rest are browse-only library rows).
//
//	import-cooklang -cook <repo>/cook -images <names.txt> -seeds <recipes_seed.json> \
//	    -known "Greek salad|Spaghetti carbonara" -out db/migrations/0028_library_recipes.sql
package main

import (
	"crypto/sha1"
	"encoding/hex"
	"encoding/json"
	"flag"
	"fmt"
	"io/fs"
	"log"
	"net/url"
	"os"
	"path/filepath"
	"regexp"
	"sort"
	"strconv"
	"strings"

	"github.com/chalkboard/api/internal/recipes"
)

const imageBase = "https://nicholaswilde.io/recipes/assets/images/"

type entry struct {
	title, category, cook, image string
	minutes, ingredients         int
	starter                      bool
}

var nonSlug = regexp.MustCompile(`\s+`)

func slug(title string) string {
	return nonSlug.ReplaceAllString(strings.ToLower(strings.TrimSpace(title)), "-")
}

// imageIndex maps slug -> file name for every website image.
func imageIndex(path string) map[string]string {
	raw, err := os.ReadFile(path)
	if err != nil {
		log.Fatal(err)
	}
	idx := map[string]string{}
	for _, line := range strings.Split(string(raw), "\n") {
		name := filepath.Base(strings.TrimSpace(line))
		ext := filepath.Ext(name)
		if name == "" || ext == "" {
			continue
		}
		key := strings.TrimSuffix(name, ext)
		// prefer webp, the format the site serves smallest
		if old, ok := idx[key]; !ok || (ext == ".webp" && !strings.HasSuffix(old, ".webp")) {
			idx[key] = name
		}
	}
	return idx
}

var minutesRe = regexp.MustCompile(`(?i)(\d+(?:\.\d+)?)\s*(hour|hr|h|minute|min|m)`)

func parseMinutes(s string) int {
	total := 0.0
	for _, m := range minutesRe.FindAllStringSubmatch(s, -1) {
		n, _ := strconv.ParseFloat(m[1], 64)
		if strings.HasPrefix(strings.ToLower(m[2]), "h") {
			n *= 60
		}
		total += n
	}
	return int(total)
}

func pretty(dir string) string {
	words := strings.Split(strings.ReplaceAll(dir, "-and-", " & "), "-")
	for i, w := range words {
		if len(w) > 0 && w != "&" {
			words[i] = strings.ToUpper(w[:1]) + w[1:]
		}
	}
	return strings.Join(words, " ")
}

func main() {
	cookDir := flag.String("cook", "", "path to the repo's cook directory")
	imagesFile := flag.String("images", "", "file listing website image names, one per line")
	seedsFile := flag.String("seeds", "", "recipes_seed.json shipped in the app")
	known := flag.String("known", "", "pipe-separated titles already seeded elsewhere")
	out := flag.String("out", "", "SQL file to write")
	report := flag.String("report", "", "optional JSON file: seed title -> image url")
	flag.Parse()

	images := imageIndex(*imagesFile)

	// Titles the app already has, as dedup targets.
	var existing []recipes.Recipe
	addKnown := func(title, cook string) {
		existing = append(existing, recipes.Recipe{ID: "seed:" + title, Title: title, CookSource: cook})
	}
	for _, t := range strings.Split(*known, "|") {
		if t != "" {
			addKnown(t, "")
		}
	}
	var seeds []struct {
		Title       string   `json:"title"`
		Ingredients []string `json:"ingredients"`
		CookSource  string   `json:"cookSource"`
	}
	if *seedsFile != "" {
		raw, err := os.ReadFile(*seedsFile)
		if err != nil {
			log.Fatal(err)
		}
		if err := json.Unmarshal(raw, &seeds); err != nil {
			log.Fatal(err)
		}
		for _, s := range seeds {
			cook := s.CookSource
			if cook == "" {
				cook = recipes.SynthesizeCookSource(strings.Join(s.Ingredients, "\n"), "")
			}
			addKnown(s.Title, cook)
		}
	}
	nExisting := len(existing)

	var all []entry
	skippedDup := 0
	seedImages := map[string]string{}
	err := filepath.WalkDir(*cookDir, func(p string, d fs.DirEntry, err error) error {
		if err != nil || d.IsDir() || filepath.Ext(p) != ".cook" {
			return err
		}
		rel, _ := filepath.Rel(*cookDir, p)
		parts := strings.Split(filepath.ToSlash(rel), "/")
		cat := parts[0]
		if cat == "ingredients" || cat == "config" || len(parts) < 2 {
			return nil // components and config, not meals
		}
		raw, err := os.ReadFile(p)
		if err != nil {
			return err
		}
		title := strings.TrimSuffix(filepath.Base(p), ".cook")
		src := strings.ReplaceAll(string(raw), "\r\n", "\n")
		parsed, _ := recipes.Parse(src)
		names := make([]string, len(parsed.Ingredients))
		for i, ing := range parsed.Ingredients {
			names[i] = ing.Name
		}
		img := ""
		if f, ok := images[slug(title)]; ok {
			img = imageBase + url.PathEscape(f)
		}
		if dup, ok := recipes.FindStrictDuplicate(title, names, existing); ok {
			skippedDup++
			if img != "" {
				if strings.HasPrefix(dup.ID, "seed:") { // an app seed, not an earlier import
					seedImages[dup.Title] = img
				}
			}
			return nil
		}
		existing = append(existing, recipes.Recipe{ID: title, Title: title, CookSource: src})
		all = append(all, entry{
			title: title, category: cat, cook: src, image: img,
			minutes:     parseMinutes(parsed.Metadata["total time"]),
			ingredients: len(parsed.Ingredients),
		})
		return nil
	})
	if err != nil {
		log.Fatal(err)
	}
	_ = nExisting

	// Starters: two per category, with a photo and a short ingredient list,
	// picked by a stable hash so reruns choose the same ones.
	byCat := map[string][]int{}
	for i, e := range all {
		if e.image != "" && e.ingredients >= 4 && e.ingredients <= 12 {
			byCat[e.category] = append(byCat[e.category], i)
		}
	}
	h := func(s string) string { x := sha1.Sum([]byte(s)); return hex.EncodeToString(x[:]) }
	cats := make([]string, 0, len(byCat))
	for c := range byCat {
		cats = append(cats, c)
	}
	sort.Strings(cats)
	starters := 0
	for _, c := range cats {
		idx := byCat[c]
		sort.Slice(idx, func(a, b int) bool { return h(all[idx[a]].title) < h(all[idx[b]].title) })
		for _, i := range idx[:min(2, len(idx))] {
			all[i].starter = true
			starters++
		}
	}

	var sb strings.Builder
	sb.WriteString("-- Generated by cmd/import-cooklang from github.com/nicholaswilde/recipes\n")
	sb.WriteString("-- (Apache-2.0, https://nicholaswilde.io/recipes/). Do not edit by hand.\n")
	sb.WriteString("-- Duplicates of existing recipes were dropped; images are the site's own.\n\n")
	sb.WriteString("INSERT INTO recipes (id, household_id, title, description, minutes, cuisine, protein, ingredients, allergens, steps, cook_source, is_community, is_library, deleted, row_version, updated_ts, image_url)\nVALUES\n")
	for i, e := range all {
		if strings.Contains(e.cook, "$cook$") {
			log.Fatalf("unsafe quoting in %s", e.title)
		}
		sep := ","
		if i == len(all)-1 {
			sep = ""
		}
		fmt.Fprintf(&sb, "(md5('library:' || %s)::uuid, NULL, %s, '', %d, %s, '', '', '', '', $cook$%s$cook$, true, %t, false, nextval('recipe_row_version_seq'), 0, %s)%s\n",
			q(e.title), q(e.title), e.minutes, q(pretty(e.category)), e.cook, !e.starter, q(e.image), sep)
	}
	sb.WriteString("ON CONFLICT (id) DO NOTHING;\n")
	if err := os.WriteFile(*out, []byte(sb.String()), 0o644); err != nil {
		log.Fatal(err)
	}
	if *report != "" {
		b, _ := json.MarshalIndent(seedImages, "", "  ")
		if err := os.WriteFile(*report, b, 0o644); err != nil {
			log.Fatal(err)
		}
	}
	withImg := 0
	for _, e := range all {
		if e.image != "" {
			withImg++
		}
	}
	fmt.Printf("imported %d (starters %d, with image %d), dropped %d duplicates, %d app seeds got images\n",
		len(all), starters, withImg, skippedDup, len(seedImages))
}

func q(s string) string { return "'" + strings.ReplaceAll(s, "'", "''") + "'" }
