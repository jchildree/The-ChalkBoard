import { h } from '../dom.js';
import { api } from '../api.js';
import { sync, nowMs, uuid } from '../sync.js';

// Import a recipe from a web page address, preview it, then save it to the cookbook.
export function render(el) {
  const msg = h('div', { class: 'err', role: 'alert' });
  const out = h('div');
  const url = h('input', { id: 'imp-url', type: 'url', placeholder: 'https://' });
  const show = (res) => {
    const r = res.recipe;
    const dup = res.duplicates && res.duplicates.length;
    out.replaceChildren(h('h2', null, r.title),
      dup ? h('p', { class: 'muted' }, 'You may already have a similar recipe.') : null,
      h('h3', null, 'Ingredients'), h('ul', null, (r.ingredients || []).map((t) => h('li', null, t))),
      r.steps && r.steps.length ? [h('h3', null, 'Steps'), h('ol', null, r.steps.map((t) => h('li', null, t)))] : null,
      h('button', { type: 'button', async onclick(e) {
        e.target.disabled = true; msg.textContent = '';
        try {
          const id = uuid();
          await sync('/recipes/sync', 'recipes', [{
            id, title: r.title, description: r.description || '', minutes: r.minutes || 0, cuisine: r.cuisine || '', protein: '',
            ingredients: (r.ingredients || []).join('\n'), steps: (r.steps || []).join('\n'), allergens: '',
            cook_source: r.cookSource || '', image_url: r.imageUrl || '', updated_ts: nowMs(), deleted: false, row_version: 0,
          }]);
          location.hash = '#/cookbook?id=' + encodeURIComponent(id);
        } catch (x) { msg.textContent = x.message; e.target.disabled = false; }
      } }, 'Save to cookbook'));
  };
  el.append(h('div', null, h('p', null, h('a', { href: '#/cookbook' }, '< All recipes')), h('h1', null, 'Import a recipe'),
    h('form', { async onsubmit(e) {
      e.preventDefault();
      msg.textContent = ''; out.replaceChildren(h('p', { class: 'muted' }, 'Fetching...'));
      try { show(await api('/recipes/import', { method: 'POST', body: { url: url.value.trim() } })); }
      catch (x) { out.replaceChildren(); msg.textContent = x.message; }
    } }, h('label', { for: 'imp-url' }, 'Recipe web address'), url, h('button', null, 'Fetch recipe')),
    msg, out));
}
