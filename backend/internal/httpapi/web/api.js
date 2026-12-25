// Fetch wrapper. Auth is one opaque bearer token (no refresh endpoint): a 401
// means the session is gone, so clear it and go to login.
const KEY = 'chalkboard.session';

export const session = {
  get() { try { return JSON.parse(localStorage.getItem(KEY)); } catch { return null; } },
  set(s) { localStorage.setItem(KEY, JSON.stringify(s)); },
  // The meal being cooked belongs to whoever is signing out.
  clear() { localStorage.removeItem(KEY); localStorage.removeItem('chalkboard.meal'); },
};

export async function api(path, { method = 'GET', body } = {}) {
  const headers = {};
  const s = session.get();
  if (s) headers.Authorization = 'Bearer ' + s.token;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  let res;
  try {
    res = await fetch('/v1' + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new Error('No connection. Check your internet and try again.');
  }
  if (res.status === 401 && s) {
    session.clear();
    location.hash = '#/login';
  }
  if (res.status === 204) return null;
  let data = null;
  try { data = await res.json(); } catch { /* empty or non-JSON body */ }
  if (!res.ok) throw new Error((data && data.error) || 'Something went wrong (' + res.status + ').');
  return data;
}
