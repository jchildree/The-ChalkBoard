package mail

import (
	"strings"
	"testing"
)

func TestMessageCannotGainHeadersFromUserText(t *testing.T) {
	got := string(message("a@x.test", "b@x.test", "c@x.test\r\nBcc: d@x.test", "hi\nBcc: e@x.test", "line1\nline2"))
	head, body, _ := strings.Cut(got, "\r\n\r\n")
	if strings.Contains(head, "\r\nBcc:") {
		t.Fatalf("injected header: %q", head)
	}
	if body != "line1\r\nline2" {
		t.Fatalf("body = %q", body)
	}
}
