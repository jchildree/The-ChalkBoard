import { h } from './dom.js';
import { api, session } from './api.js';
import { currentPath, resolve } from './router.js';
import { renderAuth } from './auth.js';

const root = document.getElementById('app');
const ADULT_TABS = [['/home', 'Home'], ['/calendar', 'Calendar'], ['/cookbook', 'Cookbook'], ['/shopping', 'Shopping'], ['/family', 'Family']];
// Kids only get what the server allows them (calendar and tasks); the rest is adult-only.
const KID_TABS = [...ADULT_TABS.slice(0, 2), ['/requests', 'Requests']];
let role = null;

async function logout() {
  try { await api('/auth/logout', { method: 'POST' }); } catch { /* token may already be gone */ }
  session.clear();
  role = null;
  location.hash = '#/login';
}

async function show() {
  const path = currentPath();
  const r = await resolve(path);
  if (r.redirect) { location.hash = r.redirect; return; }
  if (r.auth) { role = null; root.replaceChildren(); const main = h('div'); root.append(main); renderAuth(r.auth, main); return; }

  if (!role) {
    try { role = (await api('/me')).role; } catch { return; } // a 401 already redirected to login
  }
  const TABS = role === 'kid' ? KID_TABS : ADULT_TABS;
  // /mealplan, /lists and (for adults) /requests are not tabs: reached from Cookbook, Shopping alias, Family.
  if (role === 'kid' && !KID_TABS.some(([p]) => p === path)) { location.hash = '#/home'; return; }

  const main = h('main', null, 'Loading...');
  const tabs = h('nav', { class: 'tabs' },
    TABS.map(([p, label]) => h('a', { href: '#' + p, class: p === path ? 'on' : '' }, label)));
  const out = h('button', { class: 'link', onclick: logout }, 'Log out');
  root.replaceChildren(h('div', { class: 'row card' }, h('strong', null, 'The Chalkboard'), out), main, tabs);
  try {
    const mod = await import(r.module);
    main.replaceChildren();
    await mod.render(main);
  } catch (e) {
    main.replaceChildren(h('p', { class: 'err' }, e.message));
  }
}

window.addEventListener('hashchange', show);
if ('serviceWorker' in navigator) navigator.serviceWorker.register('sw.js').catch(() => {});
show();
