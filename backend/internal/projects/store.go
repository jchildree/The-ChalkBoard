package projects

import (
	"context"
	"errors"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"

	"github.com/chalkboard/api/internal/db"
)

type Store struct {
	pool *pgxpool.Pool
}

func NewStore(pool *pgxpool.Pool) *Store {
	return &Store{pool: pool}
}

// Project, ProjectStep, and ProjectSupplyItem are the wire and storage shapes of
// the projects aggregate. RowVersion is server-assigned (clients send 0);
// UpdatedTs is the client wall-clock stamp that drives whole-row last-write-wins.
type Project struct {
	ID               string  `json:"id"`
	Name             string  `json:"name"`
	BudgetSpentCents int     `json:"budget_spent_cents"`
	BudgetTotalCents int     `json:"budget_total_cents"`
	Kind             string  `json:"kind"`
	StartDate        *string `json:"start_date"`
	EndDate          *string `json:"end_date"`
	Status           string  `json:"status"`
	UpdatedTs        int64   `json:"updated_ts"`
	Deleted          bool    `json:"deleted"`
	RowVersion       int64   `json:"row_version"`
}

type ProjectStep struct {
	ID         string `json:"id"`
	ProjectID  string `json:"project_id"`
	Name       string `json:"name"`
	Note       string `json:"note"`
	Done       bool   `json:"done"`
	OrderIdx   int    `json:"order_idx"`
	UpdatedTs  int64  `json:"updated_ts"`
	Deleted    bool   `json:"deleted"`
	RowVersion int64  `json:"row_version"`
}

type ProjectSupplyItem struct {
	ID            string  `json:"id"`
	ProjectID     string  `json:"project_id"`
	Name          string  `json:"name"`
	Quantity      int     `json:"quantity"`
	GroceryItemID *string `json:"grocery_item_id"`
	PriceCents    *int    `json:"price_cents"`
	UpdatedTs     int64   `json:"updated_ts"`
	Deleted       bool    `json:"deleted"`
	RowVersion    int64   `json:"row_version"`
}

const projectCols = `id, name, budget_spent_cents, budget_total_cents, kind, start_date, end_date, status, updated_ts, deleted, row_version`

const selectProjectForUpdate = `
SELECT ` + projectCols + `
FROM projects WHERE id = $1 FOR UPDATE`

const upsertProject = `
INSERT INTO projects (id, household_id, name, budget_spent_cents, budget_total_cents, kind, start_date, end_date, status, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, nextval('project_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    name = EXCLUDED.name,
    budget_spent_cents = EXCLUDED.budget_spent_cents,
    budget_total_cents = EXCLUDED.budget_total_cents,
    kind = EXCLUDED.kind,
    start_date = EXCLUDED.start_date,
    end_date = EXCLUDED.end_date,
    status = EXCLUDED.status,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectProjectsSinceSQL = `
SELECT ` + projectCols + `
FROM projects WHERE row_version > $1 ORDER BY row_version`

const stepCols = `id, project_id, name, note, done, order_idx, updated_ts, deleted, row_version`

const selectStepForUpdate = `
SELECT ` + stepCols + `
FROM project_steps WHERE id = $1 FOR UPDATE`

const upsertStep = `
INSERT INTO project_steps (id, household_id, project_id, name, note, done, order_idx, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, nextval('project_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    project_id = EXCLUDED.project_id,
    name = EXCLUDED.name,
    note = EXCLUDED.note,
    done = EXCLUDED.done,
    order_idx = EXCLUDED.order_idx,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectStepsSinceSQL = `
SELECT ` + stepCols + `
FROM project_steps WHERE row_version > $1 ORDER BY row_version`

const supplyCols = `id, project_id, name, quantity, grocery_item_id, price_cents, updated_ts, deleted, row_version`

const selectSupplyForUpdate = `
SELECT ` + supplyCols + `
FROM project_supply_items WHERE id = $1 FOR UPDATE`

const upsertSupply = `
INSERT INTO project_supply_items (id, household_id, project_id, name, quantity, grocery_item_id, price_cents, updated_ts, deleted, row_version)
VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, nextval('project_row_version_seq'))
ON CONFLICT (id) DO UPDATE SET
    project_id = EXCLUDED.project_id,
    name = EXCLUDED.name,
    quantity = EXCLUDED.quantity,
    grocery_item_id = EXCLUDED.grocery_item_id,
    price_cents = EXCLUDED.price_cents,
    updated_ts = EXCLUDED.updated_ts,
    deleted = EXCLUDED.deleted,
    row_version = EXCLUDED.row_version`

const selectSuppliesSinceSQL = `
SELECT ` + supplyCols + `
FROM project_supply_items WHERE row_version > $1 ORDER BY row_version`

// ProjectSyncResult carries every row of the projects aggregate returned by one
// sync round-trip. Cursor is the single max row_version across all three tables
// (or since if nothing changed), tracking the shared project_row_version_seq.
type ProjectSyncResult struct {
	Cursor   int64
	Projects []Project
	Steps    []ProjectStep
	Supplies []ProjectSupplyItem
}

// SyncProjects applies mutations to all three aggregate tables under the caller's
// household in ONE tx (whole-row LWW: an incoming row wins only when its
// updated_ts is strictly newer than the locked stored row's; new rows always
// apply), then returns every row of all three with row_version > since. Cursor is
// the max row_version across the three, or since if nothing changed so an
// idempotent replay leaves the cursor unmoved.
func (s *Store) SyncProjects(ctx context.Context, householdID string, since int64, projects []Project, steps []ProjectStep, supplies []ProjectSupplyItem) (ProjectSyncResult, error) {
	res := ProjectSyncResult{Cursor: since}

	err := db.WithHousehold(ctx, s.pool, householdID, func(tx pgx.Tx) error {
		if err := applyProjectMutations(ctx, tx, householdID, projects); err != nil {
			return err
		}
		if err := applyStepMutations(ctx, tx, householdID, steps); err != nil {
			return err
		}
		if err := applySupplyMutations(ctx, tx, householdID, supplies); err != nil {
			return err
		}

		outProjects, maxP, err := selectProjectsSince(ctx, tx, since)
		if err != nil {
			return err
		}
		outSteps, maxS, err := selectStepsSince(ctx, tx, since)
		if err != nil {
			return err
		}
		outSupplies, maxU, err := selectSuppliesSince(ctx, tx, since)
		if err != nil {
			return err
		}

		res.Projects = outProjects
		res.Steps = outSteps
		res.Supplies = outSupplies
		for _, v := range []int64{maxP, maxS, maxU} {
			if v > res.Cursor {
				res.Cursor = v
			}
		}
		return nil
	})
	if err != nil {
		return ProjectSyncResult{Cursor: since}, err
	}

	return res, nil
}

func applyProjectMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []Project) error {
	for _, m := range muts {
		stored, found, err := lockProject(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		status := m.Status
		if status == "" {
			status = "active"
		}
		if _, err := tx.Exec(ctx, upsertProject,
			m.ID, householdID, m.Name, m.BudgetSpentCents, m.BudgetTotalCents,
			m.Kind, m.StartDate, m.EndDate, status, m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func applyStepMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []ProjectStep) error {
	for _, m := range muts {
		stored, found, err := lockStep(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertStep,
			m.ID, householdID, m.ProjectID, m.Name, m.Note, m.Done, m.OrderIdx,
			m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func applySupplyMutations(ctx context.Context, tx pgx.Tx, householdID string, muts []ProjectSupplyItem) error {
	for _, m := range muts {
		stored, found, err := lockSupply(ctx, tx, m.ID)
		if err != nil {
			return err
		}
		if found && m.UpdatedTs <= stored.UpdatedTs {
			continue
		}
		if _, err := tx.Exec(ctx, upsertSupply,
			m.ID, householdID, m.ProjectID, m.Name, m.Quantity, m.GroceryItemID, m.PriceCents,
			m.UpdatedTs, m.Deleted,
		); err != nil {
			return err
		}
	}
	return nil
}

func lockProject(ctx context.Context, tx pgx.Tx, id string) (Project, bool, error) {
	p, err := scanProject(tx.QueryRow(ctx, selectProjectForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return Project{}, false, nil
	}
	if err != nil {
		return Project{}, false, err
	}
	return p, true, nil
}

func lockStep(ctx context.Context, tx pgx.Tx, id string) (ProjectStep, bool, error) {
	st, err := scanStep(tx.QueryRow(ctx, selectStepForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return ProjectStep{}, false, nil
	}
	if err != nil {
		return ProjectStep{}, false, err
	}
	return st, true, nil
}

func lockSupply(ctx context.Context, tx pgx.Tx, id string) (ProjectSupplyItem, bool, error) {
	su, err := scanSupply(tx.QueryRow(ctx, selectSupplyForUpdate, id))
	if errors.Is(err, pgx.ErrNoRows) {
		return ProjectSupplyItem{}, false, nil
	}
	if err != nil {
		return ProjectSupplyItem{}, false, err
	}
	return su, true, nil
}

func selectProjectsSince(ctx context.Context, tx pgx.Tx, since int64) ([]Project, int64, error) {
	rows, err := tx.Query(ctx, selectProjectsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []Project
	var maxVer int64
	for rows.Next() {
		p, err := scanProject(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, p)
		if p.RowVersion > maxVer {
			maxVer = p.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

func selectStepsSince(ctx context.Context, tx pgx.Tx, since int64) ([]ProjectStep, int64, error) {
	rows, err := tx.Query(ctx, selectStepsSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []ProjectStep
	var maxVer int64
	for rows.Next() {
		st, err := scanStep(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, st)
		if st.RowVersion > maxVer {
			maxVer = st.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

func selectSuppliesSince(ctx context.Context, tx pgx.Tx, since int64) ([]ProjectSupplyItem, int64, error) {
	rows, err := tx.Query(ctx, selectSuppliesSinceSQL, since)
	if err != nil {
		return nil, 0, err
	}
	defer rows.Close()

	var out []ProjectSupplyItem
	var maxVer int64
	for rows.Next() {
		su, err := scanSupply(rows)
		if err != nil {
			return nil, 0, err
		}
		out = append(out, su)
		if su.RowVersion > maxVer {
			maxVer = su.RowVersion
		}
	}
	return out, maxVer, rows.Err()
}

type scanner interface {
	Scan(dest ...any) error
}

func scanProject(row scanner) (Project, error) {
	var p Project
	err := row.Scan(
		&p.ID, &p.Name, &p.BudgetSpentCents, &p.BudgetTotalCents,
		&p.Kind, &p.StartDate, &p.EndDate, &p.Status,
		&p.UpdatedTs, &p.Deleted, &p.RowVersion,
	)
	return p, err
}

func scanStep(row scanner) (ProjectStep, error) {
	var st ProjectStep
	err := row.Scan(
		&st.ID, &st.ProjectID, &st.Name, &st.Note, &st.Done, &st.OrderIdx,
		&st.UpdatedTs, &st.Deleted, &st.RowVersion,
	)
	return st, err
}

func scanSupply(row scanner) (ProjectSupplyItem, error) {
	var su ProjectSupplyItem
	err := row.Scan(
		&su.ID, &su.ProjectID, &su.Name, &su.Quantity, &su.GroceryItemID, &su.PriceCents,
		&su.UpdatedTs, &su.Deleted, &su.RowVersion,
	)
	return su, err
}
