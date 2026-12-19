import { h } from './dom.js';
import { api, session } from './api.js';
import { currentPath, resolve } from './router.js';
import { renderAuth } from './auth.js';

const root = document.getElementById('app');
const TABS = [['/home', 'Home'], ['/calendar', 'Calendar'], ['/cookbook', 'Cookbook'], ['/shopping', 'Shopping'], ['/lists', 'Lists']];

async function logout() {
  try { await api('/auth/logout', { method: 'POST' }); } catch { /* token may already be gone */ }
  session.clear();
  location.hash = '#/login';
}

async function show() {
  const path = currentPath();
  const r = await resolve(path);
  if (r.redirect) { location.hash = r.redirect; return; }
  if (r.auth) { root.replaceChildren(); const main = h('div'); root.append(main); renderAuth(r.auth, main); return; }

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
