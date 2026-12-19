import { h } from './dom.js';
import { api, session } from './api.js';

function form(title, fields, submitLabel, submit, footer) {
  const err = h('div', { class: 'err', role: 'alert' });
  const inputs = {};
  const rows = fields.map(([name, label, type, extra]) => {
    inputs[name] = h('input', { id: 'f-' + name, name, type: type || 'text', required: true, ...(extra || {}) });
    return [h('label', { for: 'f-' + name }, label), inputs[name]];
  });
  const btn = h('button', { type: 'submit' }, submitLabel);
  const f = h('form', {
    async onsubmit(e) {
      e.preventDefault();
      err.textContent = '';
      btn.disabled = true;
      const vals = Object.fromEntries(Object.entries(inputs).map(([k, el]) => [k, el.value.trim()]));
      vals.password = inputs.password.value; // never trim passwords
      try {
        const s = await submit(vals);
        session.set(s);
        location.hash = '#/home';
      } catch (ex) {
        err.textContent = ex.message;
        btn.disabled = false;
      }
    },
  }, rows, err, btn);
  return h('main', null, h('h1', null, title), f, h('p', null, footer));
}

const go = (hash, text) => h('button', { type: 'button', class: 'link', onclick: () => { location.hash = hash; } }, text);
const asSession = (r) => ({ token: r.token, userId: r.user_id, householdId: r.household_id });
const post = (path, body) => api(path, { method: 'POST', body }).then(asSession);

export function renderAuth(path, el) {
  const pw = (autocomplete) => ({ autocomplete });
  if (path === '/signup') {
    el.replaceChildren(form('Create your family',
      [['household_name', 'Household name'], ['display_name', 'Your name'],
       ['email', 'Email', 'email', { autocomplete: 'email' }],
       ['password', 'Password (8+ characters)', 'password', { ...pw('new-password'), minlength: 8 }]],
      'Create account', (v) => post('/households', v),
      [go('#/login', 'Back to log in')]));
  } else if (path === '/join') {
    const code = new URLSearchParams(location.hash.split('?')[1] || '').get('code') || '';
    const f = form('Join your family',
      [['code', 'Invite code'], ['display_name', 'Your name'],
       ['email', 'Email or username', 'text', { autocomplete: 'username' }],
       ['password', 'Password (8+ characters)', 'password', { ...pw('new-password'), minlength: 8 }]],
      'Join household', (v) => post('/invites/accept', v),
      [go('#/login', 'Back to log in')]);
    f.querySelector('#f-code').value = code;
    el.replaceChildren(f);
  } else {
    el.replaceChildren(form('Welcome back',
      [['email', 'Email or username', 'text', { autocomplete: 'username' }],
       ['password', 'Password', 'password', pw('current-password')]],
      'Log in', (v) => post('/auth/login', v),
      [go('#/signup', 'Create an account'), ' | ', go('#/join', 'Have an invite? Enter code')]));
  }
}
