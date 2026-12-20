import { h } from '../dom.js';
import { api } from '../api.js';

const link = (code) => location.origin + '/invite?code=' + code;

// Members for adults; invites and role changes for admins.
export async function render(el) {
  const me = await api('/me');
  const admin = me.role === 'admin';
  const msg = h('div', { class: 'err', role: 'alert' });
  const body = h('div');
  const run = async (fn) => {
    msg.textContent = '';
    try { await fn(); await draw(); } catch (e) { msg.textContent = e.message; }
  };

  const member = (m) => h('div', { class: 'card' },
    h('div', { class: 'row' }, h('strong', null, m.display_name || m.login_name), h('span', { class: 'muted' }, m.role)),
    admin && m.id !== me.user_id ? h('div', { class: 'row' },
      h('select', { 'aria-label': 'Role for ' + m.display_name, onchange: (e) => run(() => api('/household/members/' + m.id, { method: 'PATCH', body: { role: e.target.value } })) },
        ['admin', 'adult', 'kid'].map((r) => h('option', { value: r, selected: r === m.role }, r))),
      removeBtn(m)) : null);

  // Two taps instead of a confirm() dialog.
  const removeBtn = (m) => {
    const b = h('button', { type: 'button', onclick() {
      if (b.textContent === 'Remove') { b.textContent = 'Really remove?'; return; }
      run(() => api('/household/members/' + m.id, { method: 'DELETE' }));
    } }, 'Remove');
    return b;
  };

  const invite = (i) => h('div', { class: 'card' },
    h('div', { class: 'row' }, h('strong', null, i.code), h('span', { class: 'muted' }, i.role)),
    h('div', { class: 'muted' }, link(i.code)),
    h('button', { type: 'button', onclick: () => run(() => api('/invites/' + i.id, { method: 'DELETE' })) }, 'Revoke'));

  async function draw() {
    const { members } = await api('/household/members');
    const parts = [h('h2', null, 'Members'), members.map(member)];
    if (admin) {
      const { invites } = await api('/invites');
      const role = h('select', { id: 'inv-role' }, ['adult', 'kid'].map((r) => h('option', { value: r }, r)));
      parts.push(h('h2', null, 'Invite someone'),
        h('label', { for: 'inv-role' }, 'Role'), role,
        h('button', { type: 'button', onclick: () => run(() => api('/invites', { method: 'POST', body: { role: role.value } })) }, 'Create invite'),
        invites.length ? invites.map(invite) : h('p', { class: 'muted' }, 'No open invites.'));
    }
    body.replaceChildren(...parts.flat(Infinity));
  }

  el.append(h('div', null, h('h1', null, 'Family'),
    h('p', null, ['Requests', 'Pantry', 'Projects'].map((t) => h('a', { class: 'btn', href: '#/' + t.toLowerCase() }, t))), msg, body));
  await draw();
}
