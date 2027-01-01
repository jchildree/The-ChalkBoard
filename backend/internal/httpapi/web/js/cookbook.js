import { h } from '../dom.js';
import { sync, nowMs, uuid, localDate, qtyText, addToShoppingList, hashParam } from '../sync.js';
import { api } from '../api.js';
import { load as loadMeal, addDish } from './mealmode.js';

const lines = (s) => (s || '').split('\n').map((x) => x.trim()).filter(Boolean);

export async function render(el) {
  const recipes = (await sync('/recipes/sync', 'recipes')).filter((r) => !r.deleted);
  await loadFavorites();
  const id = hashParam('id');
  const r = id && recipes.find((x) => x.id === id);
  if (r && hashParam('cook') && stepsFor(r, 1).length) return cook(el, r, Number(hashParam('s')) || 0);
  if (r) return detail(el, r);
  list(el, recipes);
}

// Mirrors the Android renderStep: join step parts, scaling ingredient amounts.
const SPACES = /\s+/g;
function renderStep(parts, f) {
  return parts.map((x) => {
    if (x.kind === 'ingredient') {
      const amt = x.quantity > 0 && (x.unit || x.quantity !== 1);
      return amt ? [qtyText(x.quantity * f, x.unit), x.text].filter(Boolean).join(' ') : x.text;
    }
    if (x.kind === 'timer') return x.quantity > 0 ? qtyText(x.quantity, x.unit) : x.text;
    return x.text;
  }).join('').replace(SPACES, ' ').trim();
}

export function stepsFor(r, f) {
  const p = r.parsed;
  if (p && p.step_parts && p.step_parts.length) return p.step_parts.map((x) => renderStep(x, f)).filter(Boolean);
  return lines(r.steps);
}

// This person's hearts by recipe id. null when they could not be loaded: then no hearts show.
let favorites = null;
export const isFavorite = (id) => !!(favorites && favorites.get(id)?.favorite);
const sendFavorites = async (rows) => new Map((await api('/household/favorites/sync', { method: 'POST', body: { favorites: rows } }))
  .favorites.map((f) => [f.recipe_id, f]));

export async function loadFavorites() {
  try { favorites = await sendFavorites([]); } catch { favorites = null; }
}

function heart(id, msg, after) {
  if (!favorites) return null;
  const b = h('button', { type: 'button', class: 'heart' });
  const paint = () => {
    const on = isFavorite(id);
    b.textContent = on ? '\u2665' : '\u2661';
    b.setAttribute('aria-pressed', String(on));
    b.setAttribute('aria-label', on ? 'Remove from favorites' : 'Add to favorites');
  };
  b.addEventListener('click', async () => {
    const before = favorites.get(id);
    const row = { recipe_id: id, favorite: !before?.favorite, updated_ts: Math.max(nowMs(), (before?.updated_ts || 0) + 1) };
    favorites.set(id, row);
    b.disabled = true; msg.textContent = ''; paint();
    try { favorites = await sendFavorites([row]); } catch (x) {
      if (before) favorites.set(id, before); else favorites.delete(id);
      msg.textContent = x.message;
    }
    b.disabled = false; paint();
    if (after) after();
  });
  paint();
  return b;
}

// Where the list was left, so coming back from a recipe lands on the same spot.
let lastQuery = '', lastCategory = '', lastY = 0, favoritesOnly = false;

export function ingredientLines(r, factor) {
  const p = r.parsed;
  return p && p.ingredients.length
    ? p.ingredients.map((i) => ({ name: i.name, quantity: qtyText(i.quantity * factor, i.unit) }))
    : lines(r.ingredients).map((t) => ({ name: t, quantity: '' }));
}

function list(el, recipes) {
  const out = h('div');
  const msg = h('div', { class: 'err', role: 'alert' });
  const select = h('select', { id: 'cat', onchange: (e) => { lastCategory = e.target.value; draw(lastQuery); } },
    h('option', { value: '' }, 'Any'),
    [...new Set(recipes.map((r) => r.cuisine).filter(Boolean))].sort().map((c) => h('option', { value: c }, c)));
  const draw = (q) => {
    lastQuery = q;
    const n = q.trim().toLowerCase();
    const m = recipes.filter((r) => [r.title, ...ingredientLines(r, 1).map((i) => i.name)].some((t) => t.toLowerCase().includes(n))
      && (!lastCategory || r.cuisine === lastCategory) && (!favoritesOnly || isFavorite(r.id)))
      .sort((a, b) => a.title.localeCompare(b.title));
    const empty = !recipes.length ? 'No recipes yet. Add some in the Android app.'
      : favoritesOnly && !q ? 'No favorites yet. Tap the heart on a recipe.' : 'No matches.';
    out.replaceChildren(...(m.length ? m.map((r) => h('div', { class: 'card row' },
      h('a', { class: 'row grow', href: '#/cookbook?id=' + encodeURIComponent(r.id), onclick() { lastY = window.scrollY; } },
        h('span', null, r.title), h('span', { class: 'muted' }, r.minutes ? r.minutes + ' min' : '')),
      heart(r.id, msg, () => { if (favoritesOnly) draw(lastQuery); }))) : [h('p', { class: 'muted' }, empty)]));
  };
  el.append(h('div', { class: 'row' }, h('h1', null, 'Cookbook'), h('span', null, h('a', { class: 'btn', href: '#/import' }, 'Import'), ' ', h('a', { class: 'btn', href: '#/mealplan' }, 'Meal plan'))),
    favorites ? h('button', {
      type: 'button', class: 'toggle', 'aria-pressed': String(favoritesOnly),
      onclick(e) { favoritesOnly = !favoritesOnly; e.currentTarget.setAttribute('aria-pressed', String(favoritesOnly)); draw(lastQuery); },
    }, 'Favorites') : null,
    ' ', h('a', { class: 'btn', href: '#/mealmode' }, loadMeal().dishes.length ? 'Back to cooking' : 'Meal Mode'),
    msg, h('label', { for: 'q' }, 'Search'), h('input', { id: 'q', type: 'search', value: lastQuery, oninput: (e) => draw(e.target.value) }),
    h('label', { for: 'cat' }, 'Category'), select, out);
  select.value = lastCategory;
  draw(lastQuery);
  window.scrollTo(0, lastY);
}

function detail(el, r) {
  const p = r.parsed; // present for Cooklang recipes; plain ones are just text lines
  const base = (p && p.servings) || 0;
  let servings = base || 4;
  const msg = h('div', { class: 'err', role: 'alert' });
  const ing = h('div');
  const scale = () => (base ? servings / base : 1);
  const ingLines = () => ingredientLines(r, scale());
  const draw = () => ing.replaceChildren(...ingLines().map((i) => h('div', null, i.quantity ? i.quantity + ' ' : '', i.name)));

  const sv = h('strong', null, String(servings));
  const stepList = h('ol');
  const drawSteps = () => stepList.replaceChildren(...stepsFor(r, scale()).map((t) => h('li', null, t)));
  const date = h('input', { id: 'plan-date', type: 'date', value: localDate() });
  const meal = h('select', { id: 'plan-meal' }, ['dinner', 'lunch', 'breakfast'].map((m) => h('option', { value: m }, m)));

  el.append(h('div', null,
    h('p', null, h('a', { href: '#/cookbook' }, '< All recipes')),
    h('div', { class: 'row' }, h('h1', null, r.title), heart(r.id, msg)),
    r.minutes ? h('p', { class: 'muted' }, r.minutes + ' minutes') : null,
    r.description ? h('p', null, r.description) : null,
    base ? h('div', { class: 'row card' }, h('span', null, 'Servings'),
      h('span', null,
        h('button', { type: 'button', 'aria-label': 'Fewer servings', onclick() { if (servings > 1) { servings--; sv.textContent = servings; draw(); drawSteps(); } } }, '-'),
        ' ', sv, ' ',
        h('button', { type: 'button', 'aria-label': 'More servings', onclick() { servings++; sv.textContent = servings; draw(); drawSteps(); } }, '+'))) : null,
    h('h2', null, 'Ingredients'), ing,
    h('button', {
      type: 'button',
      async onclick(e) {
        e.target.disabled = true; msg.textContent = '';
        try { await addToShoppingList(ingLines()); msg.textContent = ''; e.target.textContent = 'Added to shopping list'; }
        catch (x) { msg.textContent = x.message; e.target.disabled = false; }
      },
    }, 'Add to shopping list'),
    h('h2', null, 'Steps'),
    stepsFor(r, 1).length
      ? h('a', { class: 'btn', href: '#/cookbook?id=' + encodeURIComponent(r.id) + '&cook=1&s=' + servings,
        onclick(e) { e.currentTarget.href = '#/cookbook?id=' + encodeURIComponent(r.id) + '&cook=1&s=' + servings; } }, 'Start cooking')
      : h('p', { class: 'muted' }, 'No steps yet.'),
    ' ', h('button', { type: 'button', class: 'toggle', onclick() { addDish(r.id, base ? servings : 0); location.hash = '#/mealmode'; } }, 'Cook this too'),
    stepList,
    h('h2', null, 'Plan this'),
    h('label', { for: 'plan-date' }, 'Day'), date, h('label', { for: 'plan-meal' }, 'Meal'), meal,
    h('button', {
      type: 'button',
      async onclick(e) {
        if (!date.value) return;
        e.target.disabled = true; msg.textContent = '';
        try {
          await api('/meal-plan/sync', { method: 'POST', body: { since: 0, mutations: [
            { id: uuid(), recipeId: r.id, plannedDate: date.value, mealType: meal.value, servings, updatedTs: nowMs(), deleted: false, rowVersion: 0 }] } });
          location.hash = '#/mealplan';
        } catch (x) { msg.textContent = x.message; e.target.disabled = false; }
      },
    }, 'Add to meal plan'),
    msg));
  draw();
  drawSteps();
}

// Full-screen step-by-step view. Servings arrive in the hash (s=); 0 means as written.
function cook(el, r, servings) {
  const p = r.parsed;
  const base = (p && p.servings) || 0;
  const f = base && servings ? servings / base : 1;
  const steps = stepsFor(r, f);
  const ings = p && p.ingredients.length
    ? p.ingredients.map((i) => [qtyText(i.quantity * f, i.unit), i.name].filter(Boolean).join(' '))
    : lines(r.ingredients);
  let i = 0;
  const count = h('p', { class: 'muted', 'aria-live': 'polite' });
  const text = h('p', { class: 'cook-step' });
  const prev = h('button', { type: 'button', onclick() { i--; draw(); } }, 'Back');
  const next = h('button', { type: 'button', onclick() { if (i === steps.length - 1) location.hash = '#/cookbook?id=' + encodeURIComponent(r.id); else { i++; draw(); } } }, 'Next');
  const draw = () => {
    count.textContent = 'Step ' + (i + 1) + ' of ' + steps.length;
    text.textContent = steps[i];
    prev.disabled = i === 0;
    next.textContent = i === steps.length - 1 ? 'Done' : 'Next';
  };
  el.append(h('div', null,
    h('p', null, h('a', { href: '#/cookbook?id=' + encodeURIComponent(r.id) }, '< Exit cooking')),
    h('h1', null, r.title), count, text,
    h('div', { class: 'row cook-nav' }, prev, next),
    h('details', null, h('summary', null, 'Ingredients'), h('ul', null, ings.map((t) => h('li', null, t))))));
  draw();
  keepAwake();
}

// Keep the screen on while cooking (Safari 16.4+); released when the user leaves the screen.
export async function keepAwake() {
  if (!('wakeLock' in navigator)) return;
  let lock = null;
  const get = async () => { try { lock = await navigator.wakeLock.request('screen'); } catch (e) { /* denied: fine */ } };
  const again = () => { if (document.visibilityState === 'visible') get(); };
  const stop = () => { document.removeEventListener('visibilitychange', again); if (lock) lock.release(); };
  document.addEventListener('visibilitychange', again);
  window.addEventListener('hashchange', stop, { once: true });
  await get();
}
