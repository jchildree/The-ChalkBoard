package pricing

import (
	"context"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Observation struct {
	Item       string `json:"item"`
	Store      string `json:"store"`
	PriceCents int64  `json:"price_cents"`
	ObservedTs int64  `json:"observed_ts"`
}

type Typical struct {
	Item       string `json:"item"`
	Store      string `json:"store"`
	PriceCents int64  `json:"price_cents"`
}

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

const insertObservation = `
INSERT INTO price_history (id, household_id, item, store, price_cents, observed_ts)
VALUES (gen_random_uuid(), $1, $2, $3, $4, $5)`

// typicalQuery picks, per item, the store with the most observations (ties
// broken by the cheaper average) and reports that average price.
const typicalQuery = `
SELECT DISTINCT ON (item) item, store, round(avg(price_cents))::bigint
FROM price_history
WHERE item <> ''
GROUP BY item, store
ORDER BY item, count(*) DESC, avg(price_cents) ASC`

func (s *Store) Record(ctx context.Context, householdID string, obs []Observation) error {
	if len(obs) == 0 {
		return nil
	}
	return db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, o := range obs {
			if o.Item == "" {
				continue
			}
			if _, err := tx.Exec(ctx, insertObservation, householdID, o.Item, o.Store, o.PriceCents, o.ObservedTs); err != nil {
				return err
			}
		}
		return nil
	})
}

func (s *Store) Typical(ctx context.Context, householdID string) ([]Typical, error) {
	var out []Typical
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		rows, err := tx.Query(ctx, typicalQuery)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var t Typical
			if err := rows.Scan(&t.Item, &t.Store, &t.PriceCents); err != nil {
				return err
			}
			out = append(out, t)
		}
		return rows.Err()
	})
	if err != nil {
		return nil, err
	}
	return out, nil
}
