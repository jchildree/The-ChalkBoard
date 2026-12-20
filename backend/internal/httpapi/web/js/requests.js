import { h } from '../dom.js';
import { api } from '../api.js';
import { sync, nowMs, uuid, addToShoppingList } from '../sync.js';

// Family requests: anyone adds one, an adult approves (goes on the shopping list) or declines.
export async function render(el) {
  const me = await api('/me');
  const adult = me.role !== 'kid';
  const msg = h('div', { class: 'err', role: 'alert' });
  const out = h('div');
  const text = h('input', { id: 'req-text', maxlength: '200' });
  const by = h('input', { id: 'req-by', value: me.display_name || '' });

  const draw = async (muts = []) => {
    msg.textContent = '';
    try {
      const all = (await sync('/requests/sync', 'requests', muts)).filter((r) => !r.deleted);
      all.sort((a, b) => (a.status === 'pending') === (b.status === 'pending') ? b.updated_ts - a.updated_ts : a.status === 'pending' ? -1 : 1);
      out.replaceChildren(...(all.length ? all.map(card) : [h('p', { class: 'muted' }, 'No requests yet.')]));
    } catch (e) { msg.textContent = e.message; }
  };
  const decide = async (r, status) => {
    try {
      if (status === 'approved') await addToShoppingList([{ name: r.text }]);
      await draw([{ ...r, status, updated_ts: nowMs() }]);
    } catch (e) { msg.textContent = e.message; }
  };
  const card = (r) => h('div', { class: 'card' },
    h('div', { class: 'row' }, h('strong', null, r.text), h('span', { class: 'muted' }, r.status)),
    h('div', { class: 'muted' }, 'from ' + (r.requested_by || 'someone')),
    adult && r.status === 'pending'
      ? h('div', { class: 'row' },
        h('button', { type: 'button', onclick: () => decide(r, 'declined') }, 'Decline'),
        h('button', { type: 'button', onclick: () => decide(r, 'approved') }, 'Approve and add to shopping list'))
      : null);

  el.append(h('div', null, h('h1', null, 'Requests'),
    h('form', {
      onsubmit(e) {
        e.preventDefault();
        const t = text.value.trim();
        if (!t) return;
        const row = { id: uuid(), text: t, requested_by: by.value.trim(), status: 'pending', updated_ts: nowMs(), deleted: false, row_version: 0 };
        text.value = '';
        draw([row]);
      },
    }, h('label', { for: 'req-text' }, 'What do you need?'), text,
    h('label', { for: 'req-by' }, 'From'), by, h('button', null, 'Send request')),
    msg, out));
  await draw();
}
