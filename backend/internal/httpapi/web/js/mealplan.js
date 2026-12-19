import { h } from '../dom.js';
import { api } from '../api.js';
import { sync, nowMs, uuid, localDate, qtyText, addToShoppingList, hashParam } from '../sync.js';

const MEALS = ['breakfast', 'lunch', 'dinner'];
const addDays = (iso, n) => { const d = new Date(iso + 'T12:00:00'); d.setDate(d.getDate() + n); return localDate(d); };
const monday = (iso) => { const d = new Date(iso + 'T12:00:00'); return addDays(iso, -((d.getDay() + 6) % 7)); };
const dayLabel = (iso) => new Date(iso + 'T12:00:00').toLocaleDateString([], { weekday: 'long', month: 'short', day: 'numeric' });

export async function render(el) {
  const start = monday(hashParam('w') || localDate());
  const end = addDays(start, 6);
  const recipes = (await sync('/recipes/sync', 'recipes')).filter((r) => !r.deleted).sort((a, b) => a.title.localeCompare(b.title));
  const byId = new Map(recipes.map((r) => [r.id, r]));
  let entries = (await api('/meal-plan/sync')).entries;
  const msg = h('div', { class: 'err', role: 'alert' });
  const body = h('div');

  const push = async (muts) => {
    msg.textContent = '';
    try { entries = (await api('/meal-plan/sync', { method: 'POST', body: { since: 0, mutations: muts } })).entries; }
    catch (e) { msg.textContent = e.message; }
    draw();
  };
  const name = (e) => (e.recipeId.startsWith('custom:') ? e.recipeId.slice(7) : (byId.get(e.recipeId) || {}).title || 'A saved recipe');

  function addForm(day) {
    const meal = h('select', { 'aria-label': 'Meal' }, MEALS.map((m) => h('option', { value: m, selected: m === 'dinner' }, m)));
    const pick = h('select', { 'aria-label': 'Recipe' }, h('option', { value: '' }, 'Pick a recipe...'), recipes.map((r) => h('option', { value: r.id }, r.title)));
    const custom = h('input', { placeholder: 'or type a meal (takeout, leftovers)', 'aria-label': 'Custom meal' });
    return h('form', {
      onsubmit(ev) {
        ev.preventDefault();
        const recipeId = pick.value || (custom.value.trim() ? 'custom:' + custom.value.trim() : '');
        if (!recipeId) return;
        const r = byId.get(recipeId);
        push([{ id: uuid(), recipeId, plannedDate: day, mealType: meal.value, servings: (r && r.parsed && r.parsed.servings) || 4, updatedTs: nowMs(), deleted: false, rowVersion: 0 }]);
      },
    }, meal, pick, custom, h('button', { type: 'submit' }, 'Add'));
  }

  async function weekToShopping(btn) {
    btn.disabled = true; msg.textContent = '';
    try {
      const res = await api('/meal-plan/shopping-list', { method: 'POST', body: { startDate: start, endDate: end } });
      const all = [...(res.aisles || []).flatMap((a) => a.items), ...(res.ungrouped || [])];
      if (!all.length) { btn.textContent = 'Nothing to buy'; return; }
      await addToShoppingList(all.map((i) => ({ name: i.name, quantity: qtyText(i.quantity, i.unit) })));
      btn.textContent = 'Added ' + all.length + ' items';
    } catch (e) { msg.textContent = e.message; btn.disabled = false; }
  }

  function draw() {
    const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
    body.replaceChildren(msg, ...days.map((day) => {
      const rows = entries.filter((e) => !e.deleted && e.plannedDate === day)
        .sort((a, b) => MEALS.indexOf(a.mealType) - MEALS.indexOf(b.mealType));
      return h('div', { class: 'card' }, h('strong', null, dayLabel(day)),
        rows.map((e) => h('div', { class: 'row' },
          h('span', null, h('span', { class: 'muted' }, e.mealType + ': '), e.recipeId.startsWith('custom:') ? name(e) : h('a', { href: '#/cookbook?id=' + encodeURIComponent(e.recipeId) }, name(e))),
          h('button', { class: 'link', onclick() { push([{ ...e, deleted: true, updatedTs: nowMs() }]); } }, 'Remove'))),
        h('details', null, h('summary', null, 'Add a meal'), addForm(day)));
    }));
  }

  const shop = h('button', { type: 'button', onclick: (e) => weekToShopping(e.target) }, 'Add this week to shopping list');
  el.append(
    h('p', null, h('a', { href: '#/cookbook' }, '< Cookbook')),
    h('h1', null, 'Meal plan'),
    h('div', { class: 'row' },
      h('a', { class: 'btn', href: '#/mealplan?w=' + addDays(start, -7) }, '< Prev'),
      h('span', { class: 'muted' }, dayLabel(start) + ' - ' + dayLabel(end)),
      h('a', { class: 'btn', href: '#/mealplan?w=' + addDays(start, 7) }, 'Next >')),
    body, shop);
  draw();
}
