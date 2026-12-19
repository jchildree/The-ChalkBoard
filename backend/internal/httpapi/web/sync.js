import { api } from './api.js';

// All data routes are batch "sync" endpoints. This app is online-only, so each
// call sends its mutations and asks for everything (since=0); the response is
// the full current set including soft-deleted rows, which callers filter.
// Whole-row last-write-wins: a mutation must carry the full row and a fresh
// timestamp in milliseconds.
export const nowMs = () => Date.now();
export const uuid = () => crypto.randomUUID();

export async function sync(path, listKey, mutations = []) {
  const res = await api(path, { method: 'POST', body: { since: 0, mutations } });
  return res[listKey] || [];
}

// "YYYY-MM-DD" in local time (meal plans and Home compare plain local dates).
export function localDate(d = new Date()) {
  const p = (n) => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate());
}

// "1.5 cup" / "2" / "" from a parsed quantity and unit.
export function qtyText(q, unit) {
  const n = q ? String(Math.round(q * 100) / 100) : '';
  return [n, unit].filter(Boolean).join(' ');
}

// Appends lines ({name, quantity}) to the shared shopping list.
export function addToShoppingList(lines) {
  const ts = nowMs();
  return sync('/shopping/list/sync', 'items', lines.map((l) => ({
    id: uuid(), name: l.name, quantity: l.quantity || '', aisle: '', checked: false, updatedTs: ts, deleted: false, rowVersion: 0,
  })));
}

// Query part of the hash route, e.g. "#/cookbook?id=abc" -> "abc" for get('id').
export const hashParam = (k) => new URLSearchParams(location.hash.split('?')[1] || '').get(k);
