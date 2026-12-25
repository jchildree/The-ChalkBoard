import { h } from '../dom.js';
import { api } from '../api.js';
import { sync, localDate } from '../sync.js';
import { load as loadMeal } from './mealmode.js';

const dayBounds = () => {
  const s = new Date(); s.setHours(0, 0, 0, 0);
  return [s.getTime(), s.getTime() + 86400000];
};
const time = (ms) => new Date(ms).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });

export async function render(el) {
  const [me, events, tasks] = await Promise.all([
    api('/me'),
    sync('/calendar/sync', 'events'),
    sync('/tasks/sync', 'tasks'),
  ]);
  const [from, to] = dayBounds();
  const todays = events
    .filter((e) => !e.deleted && e.starts_at < to && e.ends_at > from)
    .sort((a, b) => a.starts_at - b.starts_at);
  const open = tasks.filter((t) => !t.deleted && !t.done && !(t.days > 0));

  el.append(h('h1', null, 'Hi ' + (me.display_name || 'there')));
  if (me.role !== 'kid' && loadMeal().dishes.length) el.append(h('p', null, h('a', { class: 'btn', href: '#/mealmode' }, 'Back to cooking')));

  // Adults: nudge when family requests are waiting.
  if (me.role !== 'kid') {
    const pending = (await sync('/requests/sync', 'requests').catch(() => [])).filter((r) => !r.deleted && r.status === 'pending').length;
    if (pending) el.append(h('p', null, h('a', { class: 'btn', href: '#/requests' }, pending + ' request' + (pending > 1 ? 's' : '') + ' waiting')));
  }

  const tonight = h('div', { class: 'card' }, h('strong', null, 'Tonight'), h('div', { class: 'muted' }, 'Loading...'));
  el.append(tonight);
  if (me.role === 'kid') tonight.remove();
  else dinner(tonight);

  el.append(h('div', null, h('h2', null, 'Today'),
    todays.length
      ? todays.map((e) => h('div', { class: 'card row' }, h('span', null, e.title), h('span', { class: 'muted' }, time(e.starts_at))))
      : h('p', { class: 'muted' }, 'Nothing on the calendar.')));

  el.append(h('div', null, h('h2', null, 'To do'),
    open.length
      ? open.slice(0, 5).map((t) => h('div', { class: 'card' }, t.name))
      : h('p', { class: 'muted' }, 'All caught up.'),
    h('p', null, h('a', { class: 'btn', href: '#/calendar' }, 'Open calendar'))));
}

// Tonight's dinner: today's "dinner" meal-plan entry. recipeId is a recipe id or "custom:<name>".
async function dinner(card) {
  const note = (t) => card.lastChild.replaceWith(h('div', { class: 'muted' }, t));
  try {
    const res = await api('/meal-plan/sync');
    const today = localDate();
    const e = res.entries.find((x) => !x.deleted && x.plannedDate === today && x.mealType === 'dinner');
    if (!e) return note('Nothing planned.');
    if (e.recipeId.startsWith('custom:')) return note(e.recipeId.slice(7));
    const rs = await sync('/recipes/sync', 'recipes');
    const r = rs.find((x) => x.id === e.recipeId && !x.deleted);
    card.lastChild.replaceWith(h('div', null, r ? r.title : 'A saved recipe'));
  } catch {
    note('Not available.');
  }
}
