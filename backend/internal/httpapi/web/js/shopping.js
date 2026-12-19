import { h } from '../dom.js';
import { sync, nowMs, uuid } from '../sync.js';

const PATH = '/shopping/list/sync';

export async function render(el) {
  let items = await sync(PATH, 'items');
  const err = h('div', { class: 'err', role: 'alert' });
  const body = h('div');

  const push = async (muts) => {
    err.textContent = '';
    try { items = await sync(PATH, 'items', muts); } catch (e) { err.textContent = e.message; }
    draw();
  };
  // Whole-row last-write-wins: send the full row with a fresh updatedTs.
  const edit = (it, patch) => ({ ...it, ...patch, updatedTs: nowMs() });

  const form = h('form', {
    onsubmit(e) {
      e.preventDefault();
      const f = e.target;
      const name = f.name.value.trim();
      if (!name) return;
      push([{ id: uuid(), name, quantity: f.quantity.value.trim(), aisle: '', checked: false, updatedTs: nowMs(), deleted: false, rowVersion: 0 }]);
      f.reset();
      f.name.focus();
    },
  },
    h('label', { for: 'item-name' }, 'Add an item'),
    h('input', { id: 'item-name', name: 'name', placeholder: 'Milk', required: true, autocomplete: 'off' }),
    h('label', { for: 'item-qty' }, 'Quantity (optional)'),
    h('input', { id: 'item-qty', name: 'quantity', placeholder: '2 gallons', autocomplete: 'off' }),
    h('button', { type: 'submit' }, 'Add'));

  function draw() {
    const live = items.filter((i) => !i.deleted);
    const groups = new Map();
    for (const it of live) {
      const k = it.aisle || 'Other';
      if (!groups.has(k)) groups.set(k, []);
      groups.get(k).push(it);
    }
    const nodes = [...groups.entries()].sort(([a], [b]) => (a === 'Other') - (b === 'Other') || a.localeCompare(b)).map(([aisle, list]) => [
      groups.size > 1 ? h('h2', null, aisle) : null,
      list.sort((a, b) => a.checked - b.checked || a.name.localeCompare(b.name)).map((it) => h('div', { class: 'card row' },
        h('label', null,
          h('input', { type: 'checkbox', checked: it.checked, onchange() { push([edit(it, { checked: !it.checked })]); } }),
          ' ', it.checked ? h('s', null, it.name) : it.name,
          it.quantity ? h('span', { class: 'muted' }, ' - ' + it.quantity) : null),
        h('button', { class: 'link', onclick() { push([edit(it, { deleted: true })]); } }, 'Remove'))),
    ]);
    const done = live.filter((i) => i.checked);
    body.replaceChildren(err, form, ...nodes.flat(2),
      live.length ? null : h('p', { class: 'muted' }, 'Nothing on the list.'),
      done.length ? h('button', { class: 'link', onclick() { push(done.map((i) => edit(i, { deleted: true }))); } }, 'Clear ' + done.length + ' checked') : null);
  }
  el.append(h('h1', null, 'Shopping list'), body);
  draw();
}
