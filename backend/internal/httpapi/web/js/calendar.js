import { h } from '../dom.js';
import { sync, nowMs, uuid } from '../sync.js';

const fmtDay = (ms) => new Date(ms).toLocaleDateString([], { weekday: 'long', month: 'short', day: 'numeric' });
const fmtTime = (ms) => new Date(ms).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
// <input type="datetime-local"> value from epoch ms, in local time.
const toInput = (ms) => { const d = new Date(ms - new Date(ms).getTimezoneOffset() * 60000); return d.toISOString().slice(0, 16); };

// A new event carries every field with the same fresh per-field timestamp (field-level last-write-wins).
function newEvent(title, startsAt, endsAt) {
  const ts = nowMs();
  return {
    id: uuid(), source: 'native', external_id: '',
    title, title_ts: ts, starts_at: startsAt, starts_at_ts: ts, ends_at: endsAt, ends_at_ts: ts,
    priority: 0, priority_ts: ts, kind: 'normal', kind_ts: ts,
    is_appointment: false, is_appointment_ts: ts, provider: '', provider_ts: ts, driver: '', driver_ts: ts,
    prep_notes: '', prep_notes_ts: ts, document_ids: '[]', document_ids_ts: ts,
    auto_shifted: false, auto_shifted_ts: ts, deleted: false, deleted_ts: ts, row_version: 0,
  };
}
const newTask = (name) => {
  const ts = nowMs();
  return { id: uuid(), name, note: '', tag: 'TODAY', done: false, created_at: ts, updated_ts: ts, deleted: false, row_version: 0 };
};

export async function render(el) {
  let events = await sync('/calendar/sync', 'events');
  let tasks = await sync('/tasks/sync', 'tasks');
  const body = h('div');
  el.append(h('h1', null, 'Calendar'), body);

  const push = async (path, key, muts) => {
    try {
      const rows = await sync(path, key, muts);
      if (key === 'events') events = rows; else tasks = rows;
    } catch (e) {
      showErr(e.message);
    }
    draw();
  };
  const err = h('div', { class: 'err', role: 'alert' });
  const showErr = (m) => { err.textContent = m; };

  const eventForm = h('form', {
    onsubmit(e) {
      e.preventDefault();
      const f = e.target;
      const s = new Date(f.start.value).getTime();
      const en = f.end.value ? new Date(f.end.value).getTime() : s + 3600000;
      if (!f.title.value.trim() || isNaN(s) || en <= s) return showErr('Enter a title and a start before the end.');
      showErr('');
      push('/calendar/sync', 'events', [newEvent(f.title.value.trim(), s, en)]);
      f.reset();
    },
  },
    h('label', { for: 'ev-title' }, 'New event'), h('input', { id: 'ev-title', name: 'title', placeholder: 'Title', required: true }),
    h('label', { for: 'ev-start' }, 'Starts'), h('input', { id: 'ev-start', name: 'start', type: 'datetime-local', required: true, value: toInput(nowMs()) }),
    h('label', { for: 'ev-end' }, 'Ends (optional)'), h('input', { id: 'ev-end', name: 'end', type: 'datetime-local' }),
    h('button', { type: 'submit' }, 'Add event'));

  const taskForm = h('form', {
    onsubmit(e) {
      e.preventDefault();
      const v = e.target.name.value.trim();
      if (!v) return;
      push('/tasks/sync', 'tasks', [newTask(v)]);
      e.target.reset();
    },
  }, h('label', { for: 'task-name' }, 'New task'), h('input', { id: 'task-name', name: 'name', placeholder: 'What needs doing?', required: true }),
    h('button', { type: 'submit' }, 'Add task'));

  function draw() {
    const upcoming = events.filter((e) => !e.deleted && e.ends_at > nowMs() - 86400000).sort((a, b) => a.starts_at - b.starts_at);
    let lastDay = '';
    const evNodes = upcoming.map((e) => {
      const day = fmtDay(e.starts_at);
      const head = day !== lastDay ? h('h2', null, day) : null;
      lastDay = day;
      const mine = e.source === 'native'; // Google/device events are read-only
      return [head, h('div', { class: 'card row' },
        h('span', null, e.title, h('div', { class: 'muted' }, fmtTime(e.starts_at) + (mine ? '' : ' (synced)'))),
        mine ? h('button', { class: 'link', onclick() { const ts = nowMs(); push('/calendar/sync', 'events', [{ ...e, deleted: true, deleted_ts: ts }]); } }, 'Delete') : null)];
    });

    // Chores (days > 0) are Android-only for now; show ordinary tasks.
    const mineTasks = tasks.filter((t) => !t.deleted && !(t.days > 0)).sort((a, b) => a.done - b.done || b.created_at - a.created_at);
    const taskNodes = mineTasks.map((t) => h('div', { class: 'card row' },
      h('label', null, h('input', { type: 'checkbox', checked: t.done, onchange() { push('/tasks/sync', 'tasks', [{ ...t, done: !t.done, updated_ts: nowMs() }]); } }), ' ', t.name),
      h('button', { class: 'link', onclick() { push('/tasks/sync', 'tasks', [{ ...t, deleted: true, updated_ts: nowMs() }]); } }, 'Delete')));

    body.replaceChildren(err, eventForm, ...evNodes.flat(), h('h2', null, 'Tasks'), taskForm, ...(taskNodes.length ? taskNodes : [h('p', { class: 'muted' }, 'No tasks yet.')]));
  }
  draw();
}
