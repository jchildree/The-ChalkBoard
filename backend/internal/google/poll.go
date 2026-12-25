package google

import (
	"context"
	"log"
	"time"
	_ "time/tzdata"

	"golang.org/x/oauth2"
	"google.golang.org/api/calendar/v3"
	"google.golang.org/api/option"

	"github.com/chalkboard/api/internal/syncengine"
)

// pollWindow is how far ahead events are pulled from Google on each tick.
const pollWindow = 30 * 24 * time.Hour

// Poller pulls Google Calendar events into calendar_events as source='google'.
//
// Ponytail scope: one fixed-interval worker, full-window pull each tick, no
// webhooks and no incremental syncTokens. Upgrade path: persist Google's
// nextSyncToken per account and pass it as SyncToken for incremental deltas, or
// register a push channel (calendar.Events.Watch) to replace polling entirely.
type Poller struct {
	accounts *Store
	sync     *syncengine.Store
	oauth    *oauth2.Config
	key      []byte
	interval time.Duration
}

func NewPoller(accounts *Store, sync *syncengine.Store, oauth *oauth2.Config, key []byte, interval time.Duration) *Poller {
	return &Poller{accounts: accounts, sync: sync, oauth: oauth, key: key, interval: interval}
}

func (p *Poller) Run(ctx context.Context) {
	ticker := time.NewTicker(p.interval)
	defer ticker.Stop()

	p.tick(ctx)
	for {
		select {
		case <-ctx.Done():
			return
		case <-ticker.C:
			p.tick(ctx)
		}
	}
}

func (p *Poller) tick(ctx context.Context) {
	accounts, err := p.accounts.ListAccounts(ctx)
	if err != nil {
		log.Printf("google poll: list accounts: %v", err)
		return
	}

	now := time.Now().UnixMilli()
	for _, a := range accounts {
		if now-a.LastPolledAt < p.interval.Milliseconds() {
			continue
		}
		claimed, err := p.accounts.MarkPolled(ctx, a.ID, a.LastPolledAt, now)
		if err != nil {
			log.Printf("google poll: mark %s: %v", a.ID, err)
			continue
		}
		if !claimed {
			continue
		}
		if err := p.pollAccount(ctx, a, now); err != nil {
			log.Printf("google poll: account %s: %v", a.ID, err)
		}
	}
}

func (p *Poller) pollAccount(ctx context.Context, a Account, now int64) error {
	refresh, err := DecryptToken(p.key, a.EncryptedRefreshToken)
	if err != nil {
		return err
	}

	src := p.oauth.TokenSource(ctx, &oauth2.Token{RefreshToken: refresh})
	svc, err := calendar.NewService(ctx, option.WithTokenSource(src))
	if err != nil {
		return err
	}

	timeMin := time.Now().Format(time.RFC3339)
	timeMax := time.Now().Add(pollWindow).Format(time.RFC3339)

	events := []syncengine.GoogleEvent{}
	pageToken := ""
	for {
		call := svc.Events.List("primary").
			SingleEvents(true).
			OrderBy("startTime").
			TimeMin(timeMin).
			TimeMax(timeMax).
			ShowDeleted(false)
		if pageToken != "" {
			call = call.PageToken(pageToken)
		}
		resp, err := call.Context(ctx).Do()
		if err != nil {
			return err
		}
		for _, item := range resp.Items {
			events = append(events, mapEvent(item, calendarZone(resp.TimeZone)))
		}
		if resp.NextPageToken == "" {
			break
		}
		pageToken = resp.NextPageToken
	}

	return p.sync.UpsertGoogleEvents(ctx, a.HouseholdID, now, events)
}

// calendarZone is the zone all-day dates are read in; UTC if Google sends none.
func calendarZone(name string) *time.Location {
	loc, err := time.LoadLocation(name)
	if err != nil {
		log.Printf("google poll: time zone %q: %v", name, err)
		return time.UTC
	}
	return loc
}

func mapEvent(item *calendar.Event, loc *time.Location) syncengine.GoogleEvent {
	return syncengine.GoogleEvent{
		ExternalID: item.Id,
		Title:      item.Summary,
		StartsAt:   parseGoogleTime(item.Start, loc),
		EndsAt:     parseGoogleTime(item.End, loc),
	}
}

// parseGoogleTime returns epoch millis. Timed events carry DateTime (RFC3339);
// all-day events carry Date (YYYY-MM-DD) instead, meaning midnight in loc.
func parseGoogleTime(dt *calendar.EventDateTime, loc *time.Location) int64 {
	if dt == nil {
		return 0
	}
	if dt.DateTime != "" {
		if t, err := time.Parse(time.RFC3339, dt.DateTime); err == nil {
			return t.UnixMilli()
		}
	}
	if dt.Date != "" {
		if t, err := time.ParseInLocation("2006-01-02", dt.Date, loc); err == nil {
			return t.UnixMilli()
		}
	}
	return 0
}
