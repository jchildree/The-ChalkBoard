package chalky

import (
	"context"
	"strings"

	"github.com/anthropics/anthropic-sdk-go"
	"github.com/anthropics/anthropic-sdk-go/option"
)

// Message is one turn of the conversation. Role is "user" or "assistant".
type Message struct {
	Role string
	Text string
}

// Client wraps the Anthropic SDK with the Chalky household-assistant persona.
// Stateless: the caller sends the full history each turn, nothing is stored.
type Client struct {
	api anthropic.Client
}

func NewClient(apiKey string) *Client {
	return &Client{api: anthropic.NewClient(option.WithAPIKey(apiKey))}
}

const persona = "You are Chalky, a helpful family-household assistant inside " +
	"the Chalkboard app. You are warm, concise, and practical. Answer using the " +
	"household snapshot below. When the snapshot does not contain the answer, " +
	"say so plainly instead of guessing.\n\nHousehold snapshot:\n"

func (c *Client) Prompt(ctx context.Context, prompt string) (string, error) {
	return c.Reply(ctx, "", []Message{{Role: "user", Text: prompt}})
}

// Reply sends the household context and conversation history to Claude and
// returns the concatenated reply text.
func (c *Client) Reply(ctx context.Context, householdContext string, history []Message) (string, error) {
	system := persona + householdContext

	messages := make([]anthropic.MessageParam, 0, len(history))
	for _, m := range history {
		if m.Role == "assistant" {
			messages = append(messages, anthropic.NewAssistantMessage(anthropic.NewTextBlock(m.Text)))
			continue
		}
		messages = append(messages, anthropic.NewUserMessage(anthropic.NewTextBlock(m.Text)))
	}

	resp, err := c.api.Messages.New(ctx, anthropic.MessageNewParams{
		Model:     anthropic.ModelClaudeOpus4_8,
		MaxTokens: 1024,
		System:    []anthropic.TextBlockParam{{Text: system}},
		Thinking:  anthropic.ThinkingConfigParamUnion{OfAdaptive: &anthropic.ThinkingConfigAdaptiveParam{}},
		Messages:  messages,
	})
	if err != nil {
		return "", err
	}

	var out strings.Builder
	for _, block := range resp.Content {
		switch v := block.AsAny().(type) {
		case anthropic.TextBlock:
			out.WriteString(v.Text)
		}
	}
	return out.String(), nil
}
