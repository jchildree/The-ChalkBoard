import { h } from '../dom.js';
import { api } from '../api.js';
import { nowMs, uuid, hashParam } from '../sync.js';

const money = (c) => '$' + (c / 100).toFixed(2);
// Projects sync uses its own envelope: {since, projects, steps, supplies}.
const load = (m = {}) => api('/projects/sync', { method: 'POST', body: { since: 0, projects: [], steps: [], supplies: [], ...m } });

export async function render(el) {
  const data = await load();
  const id = hashParam('id');
  const p = id && data.projects.find((x) => x.id === id && !x.deleted);
  if (p) return detail(el, p, data);
  list(el, data);
}

function list(el, data) {
  const msg = h('div', { class: 'err', role: 'alert' });
  const name = h('input', { id: 'pr-name', maxlength: '80' });
  const kind = h('select', { id: 'pr-kind' }, ['project', 'vacation'].map((k) => h('option', { value: k }, k)));
  const live = data.projects.filter((p) => !p.deleted);
  el.append(h('div', null, h('h1', null, 'Projects'),
    live.length ? live.map((p) => h('a', { class: 'card row', href: '#/projects?id=' + encodeURIComponent(p.id) },
      h('span', null, p.name), h('span', { class: 'muted' }, p.status))) : h('p', { class: 'muted' }, 'No projects yet.'),
    h('h2', null, 'New project'),
    h('form', { async onsubmit(e) {
      e.preventDefault();
      if (!name.value.trim()) return;
      try {
        await load({ projects: [{ id: uuid(), name: name.value.trim(), budget_spent_cents: 0, budget_total_cents: 0, kind: kind.value,
          start_date: null, end_date: null, status: 'active', updated_ts: nowMs(), deleted: false, row_version: 0 }] });
        location.reload();
      } catch (x) { msg.textContent = x.message; }
    } }, h('label', { for: 'pr-name' }, 'Name'), name, h('label', { for: 'pr-kind' }, 'Kind'), kind, h('button', null, 'Add project')),
    msg));
}

function detail(el, p, data) {
  const msg = h('div', { class: 'err', role: 'alert' });
  const out = h('div');
  let steps = data.steps.filter((s) => s.project_id === p.id && !s.deleted).sort((a, b) => a.order_idx - b.order_idx);
  const supplies = data.supplies.filter((s) => s.project_id === p.id && !s.deleted);
  const step = h('input', { id: 'st-name', maxlength: '120' });
  const save = async (mut) => {
    msg.textContent = '';
    try { steps = (await load({ steps: [mut] })).steps.filter((s) => s.project_id === p.id && !s.deleted).sort((a, b) => a.order_idx - b.order_idx); draw(); }
    catch (x) { msg.textContent = x.message; }
  };
  const draw = () => out.replaceChildren(...(steps.length ? steps.map((s) => h('div', { class: 'card row' },
    h('label', null, h('input', { type: 'checkbox', checked: s.done, onchange: (e) => save({ ...s, done: e.target.checked, updated_ts: nowMs() }) }), s.name),
    h('button', { type: 'button', 'aria-label': 'Remove ' + s.name, onclick: () => save({ ...s, deleted: true, updated_ts: nowMs() }) }, 'Remove')))
    : [h('p', { class: 'muted' }, 'No steps yet.')]));
  el.append(h('div', null, h('p', null, h('a', { href: '#/projects' }, '< All projects')), h('h1', null, p.name),
    p.budget_total_cents ? h('p', { class: 'muted' }, money(p.budget_spent_cents) + ' of ' + money(p.budget_total_cents)) : null,
    h('h2', null, 'Steps'), out,
    h('form', { onsubmit(e) {
      e.preventDefault();
      if (!step.value.trim()) return;
      save({ id: uuid(), project_id: p.id, name: step.value.trim(), note: '', done: false, order_idx: steps.length, updated_ts: nowMs(), deleted: false, row_version: 0 });
      step.value = '';
    } }, h('label', { for: 'st-name' }, 'Add a step'), step, h('button', null, 'Add')),
    supplies.length ? [h('h2', null, 'Supplies'), supplies.map((s) => h('div', { class: 'card' }, s.quantity + ' x ' + s.name))] : null,
    msg));
  draw();
}
