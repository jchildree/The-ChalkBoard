package prefs

import (
	"context"

	"github.com/jackc/pgx/v5"

	"github.com/chalkboard/api/internal/db"
)

type Favorite struct {
	RecipeID  string `json:"recipe_id"`
	Favorite  bool   `json:"favorite"`
	UpdatedTs int64  `json:"updated_ts"`
}

const upsertFavorite = `
INSERT INTO recipe_favorites (household_id, user_id, recipe_id, favorite, updated_ts)
VALUES ($1, $2, $3, $4, $5)
ON CONFLICT (user_id, recipe_id) DO UPDATE SET
    favorite = EXCLUDED.favorite,
    updated_ts = EXCLUDED.updated_ts
WHERE recipe_favorites.updated_ts < EXCLUDED.updated_ts`

const selectFavorites = `
SELECT recipe_id, favorite, updated_ts FROM recipe_favorites WHERE user_id = $1 ORDER BY recipe_id`

// SyncFavorites applies the newer of each incoming heart and returns all of the user's.
func (s *Store) SyncFavorites(ctx context.Context, householdID, userID string, incoming []Favorite) ([]Favorite, error) {
	all := []Favorite{}
	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		for _, f := range incoming {
			if _, err := tx.Exec(ctx, upsertFavorite, householdID, userID, f.RecipeID, f.Favorite, f.UpdatedTs); err != nil {
				return err
			}
		}
		rows, err := tx.Query(ctx, selectFavorites, userID)
		if err != nil {
			return err
		}
		defer rows.Close()
		for rows.Next() {
			var f Favorite
			if err := rows.Scan(&f.RecipeID, &f.Favorite, &f.UpdatedTs); err != nil {
				return err
			}
			all = append(all, f)
		}
		return rows.Err()
	})
	return all, err
}
