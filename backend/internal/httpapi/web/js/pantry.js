import { h } from '../dom.js';
import { sync, nowMs, uuid } from '../sync.js';

// Pantry: what the household has on hand. Whole-row writes, online only.
export async function render(el) {
  const msg = h('div', { class: 'err', role: 'alert' });
  const out = h('div');
  const name = h('input', { id: 'p-name', maxlength: '80' });
  const cat = h('input', { id: 'p-cat', maxlength: '40' });
  let items = [];

  const draw = () => {
    const live = items.filter((i) => !i.deleted);
    const groups = {};
    for (const i of live) (groups[i.category || 'Uncategorized'] ||= []).push(i);
    const names = Object.keys(groups).sort((a, b) => a.localeCompare(b));
    out.replaceChildren(...(names.length ? names.map((g) => h('div', null, h('h2', null, g),
      groups[g].sort((a, b) => a.name.localeCompare(b.name)).map(row))) : [h('p', { class: 'muted' }, 'Pantry is empty.')]));
  };
  const save = async (muts) => {
    msg.textContent = '';
    try { items = await sync('/pantry/sync', 'items', muts); draw(); } catch (e) { msg.textContent = e.message; }
  };
  const put = (i, patch) => ({ ...i, ...patch, updated_ts: nowMs() });
  const row = (i) => h('div', { class: 'card row' }, h('span', null, i.name),
    h('span', null,
      h('button', { type: 'button', 'aria-label': 'Less ' + i.name, onclick: () => save([put(i, i.quantity > 1 ? { quantity: i.quantity - 1 } : { deleted: true })]) }, '-'),
      ' ' + i.quantity + ' ',
      h('button', { type: 'button', 'aria-label': 'More ' + i.name, onclick: () => save([put(i, { quantity: i.quantity + 1 })]) }, '+'),
      ' ', h('button', { type: 'button', 'aria-label': 'Remove ' + i.name, onclick: () => save([put(i, { deleted: true })]) }, 'Remove')));

  el.append(h('div', null, h('h1', null, 'Pantry'),
    h('form', { onsubmit(e) {
      e.preventDefault();
      const n = name.value.trim();
      if (!n) return;
      save([{ id: uuid(), name: n, category: cat.value.trim(), quantity: 1, updated_ts: nowMs(), deleted: false, row_version: 0 }]);
      name.value = '';
    } }, h('label', { for: 'p-name' }, 'Item'), name, h('label', { for: 'p-cat' }, 'Category (optional)'), cat, h('button', null, 'Add')),
    msg, out));
  await save([]);
}
