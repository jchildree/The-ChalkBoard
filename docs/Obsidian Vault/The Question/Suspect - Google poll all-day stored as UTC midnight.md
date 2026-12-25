---
id: spiffe://chalkboard/all-day-off-by-one/hypothesis/google-poll
asserted: "parseGoogleTime parses all-day Date as UTC midnight, ignoring the calendar time zone"
source: code:backend/internal/google/poll.go:141
method: inferred
confidence: corroborated
verify: "go test ./internal/google with an all-day event and a calendar zone west of UTC"
---
Verdict: Confirmed for all-day events in the primary Google calendar (poll_test.go:42 asserts the UTC behavior).

[[Case - All-day events show a day early]]
