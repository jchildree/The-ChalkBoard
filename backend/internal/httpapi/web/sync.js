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
