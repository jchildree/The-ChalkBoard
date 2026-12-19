import { h } from '../dom.js';
import { sync, nowMs, uuid, localDate, qtyText, addToShoppingList, hashParam } from '../sync.js';
import { api } from '../api.js';

const lines = (s) => (s || '').split('\n').map((x) => x.trim()).filter(Boolean);

export async function render(el) {
  const recipes = (await sync('/recipes/sync', 'recipes')).filter((r) => !r.deleted);
  const id = hashParam('id');
  const r = id && recipes.find((x) => x.id === id);
  if (r) return detail(el, r);
  list(el, recipes);
}

function list(el, recipes) {
  const out = h('div');
  const draw = (q) => {
    const m = recipes.filter((r) => r.title.toLowerCase().includes(q.toLowerCase()))
      .sort((a, b) => a.title.localeCompare(b.title));
    out.replaceChildren(...(m.length ? m.map((r) => h('a', { class: 'card row', href: '#/cookbook?id=' + encodeURIComponent(r.id) },
      h('span', null, r.title), h('span', { class: 'muted' }, r.minutes ? r.minutes + ' min' : ''))) : [h('p', { class: 'muted' }, recipes.length ? 'No matches.' : 'No recipes yet. Add some in the Android app.')]));
  };
  el.append(h('div', { class: 'row' }, h('h1', null, 'Cookbook'), h('a', { class: 'btn', href: '#/mealplan' }, 'Meal plan')),
    h('label', { for: 'q' }, 'Search'), h('input', { id: 'q', type: 'search', oninput: (e) => draw(e.target.value) }), out);
  draw('');
}

function detail(el, r) {
  const p = r.parsed; // present for Cooklang recipes; plain ones are just text lines
  const base = (p && p.servings) || 0;
  let servings = base || 4;
  const msg = h('div', { class: 'err', role: 'alert' });
  const ing = h('div');
  const scale = () => (base ? servings / base : 1);
  const ingLines = () => (p && p.ingredients.length
    ? p.ingredients.map((i) => ({ name: i.name, quantity: qtyText(i.quantity * scale(), i.unit) }))
    : lines(r.ingredients).map((t) => ({ name: t, quantity: '' })));
  const draw = () => ing.replaceChildren(...ingLines().map((i) => h('div', null, i.quantity ? i.quantity + ' ' : '', i.name)));

  const sv = h('strong', null, String(servings));
  const steps = p && p.steps.length ? p.steps : lines(r.steps);
  const date = h('input', { id: 'plan-date', type: 'date', value: localDate() });
  const meal = h('select', { id: 'plan-meal' }, ['dinner', 'lunch', 'breakfast'].map((m) => h('option', { value: m }, m)));

  el.append(h('div', null,
    h('p', null, h('a', { href: '#/cookbook' }, '< All recipes')),
    h('h1', null, r.title),
    r.minutes ? h('p', { class: 'muted' }, r.minutes + ' minutes') : null,
    r.description ? h('p', null, r.description) : null,
    base ? h('div', { class: 'row card' }, h('span', null, 'Servings'),
      h('span', null,
        h('button', { type: 'button', 'aria-label': 'Fewer servings', onclick() { if (servings > 1) { servings--; sv.textContent = servings; draw(); } } }, '-'),
        ' ', sv, ' ',
        h('button', { type: 'button', 'aria-label': 'More servings', onclick() { servings++; sv.textContent = servings; draw(); } }, '+'))) : null,
    h('h2', null, 'Ingredients'), ing,
    h('button', {
      type: 'button',
      async onclick(e) {
        e.target.disabled = true; msg.textContent = '';
        try { await addToShoppingList(ingLines()); msg.textContent = ''; e.target.textContent = 'Added to shopping list'; }
        catch (x) { msg.textContent = x.message; e.target.disabled = false; }
      },
    }, 'Add to shopping list'),
    h('h2', null, 'Steps'), h('ol', null, steps.map((s) => h('li', null, s))),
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
}
