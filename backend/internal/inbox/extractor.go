package inbox

import (
	"context"
	"encoding/base64"
	"encoding/json"
	"errors"
	"strings"

	"github.com/anthropics/anthropic-sdk-go"
	"github.com/anthropics/anthropic-sdk-go/option"
)

// LineItem is one extracted receipt row. PriceCents is 0 when the receipt has no
// legible price for the row.
type LineItem struct {
	Name       string `json:"name"`
	Quantity   int    `json:"quantity"`
	Unit       string `json:"unit"`
	PriceCents int    `json:"price_cents"`
}

// Extractor turns a receipt image into structured line items.
type Extractor interface {
	Extract(ctx context.Context, mediaType string, image []byte) ([]LineItem, error)
}

type anthropicExtractor struct {
	api anthropic.Client
}

func NewExtractor(apiKey string) Extractor {
	return &anthropicExtractor{api: anthropic.NewClient(option.WithAPIKey(apiKey))}
}

const extractPrompt = "You extract grocery line items from a receipt or " +
	"document photo. Respond with ONLY a JSON object of the form " +
	`{"items":[{"name":string,"quantity":integer,"unit":string,"price_cents":integer}]}. ` +
	"Use quantity 1 and unit \"\" when not printed. price_cents is the per-row " +
	"price in cents, or 0 when unreadable. Do not wrap the JSON in prose or code fences."

func (e *anthropicExtractor) Extract(ctx context.Context, mediaType string, image []byte) ([]LineItem, error) {
	b64 := base64.StdEncoding.EncodeToString(image)

	resp, err := e.api.Messages.New(ctx, anthropic.MessageNewParams{
		Model:     anthropic.ModelClaudeOpus4_8,
		MaxTokens: 1024,
		System:    []anthropic.TextBlockParam{{Text: extractPrompt}},
		Messages: []anthropic.MessageParam{
			anthropic.NewUserMessage(
				anthropic.NewImageBlockBase64(mediaType, b64),
				anthropic.NewTextBlock("Extract the line items."),
			),
		},
	})
	if err != nil {
		return nil, err
	}

	var out strings.Builder
	for _, block := range resp.Content {
		if v, ok := block.AsAny().(anthropic.TextBlock); ok {
			out.WriteString(v.Text)
		}
	}
	return parseItems(out.String())
}

func parseItems(text string) ([]LineItem, error) {
	start := strings.IndexByte(text, '{')
	end := strings.LastIndexByte(text, '}')
	if start < 0 || end <= start {
		return nil, errors.New("no JSON object in model reply")
	}
	var wrapper struct {
		Items []LineItem `json:"items"`
	}
	if err := json.Unmarshal([]byte(text[start:end+1]), &wrapper); err != nil {
		return nil, err
	}
	return wrapper.Items, nil
}
