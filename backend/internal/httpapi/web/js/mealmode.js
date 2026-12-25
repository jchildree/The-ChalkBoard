import { h } from '../dom.js';
import { api } from '../api.js';
import { sync, localDate } from '../sync.js';
import { stepsFor, ingredientLines, loadFavorites, isFavorite, keepAwake } from './cookbook.js';
import { stepSeconds, stepLengths, totalMinutes, waitSeconds, nextDish, remaining, isDone } from './mealrules.js';

// The meal being cooked, kept on this phone. api.js removes it at logout.
const KEY = 'chalkboard.meal';
export function load() {
  try { return JSON.parse(localStorage.getItem(KEY)) || { dishes: [], timers: {} }; } catch { return { dishes: [], timers: {} }; }
}
const save = (m) => localStorage.setItem(KEY, JSON.stringify(m));

export function addDish(id, servings = 0) {
  const m = load();
  if (!m.dishes.some((d) => d.id === id)) { m.dishes.push({ id, step: 0, servings }); save(m); }
}
function removeDish(m, id) {
  m.dishes = m.dishes.filter((d) => d.id !== id);
  Object.keys(m.timers).filter((k) => k.startsWith(id + '/')).forEach((k) => delete m.timers[k]);
}

const left = (t) => Math.max(0, Math.ceil((t.end - Date.now()) / 1000));
const clock = (s) => Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');

function build(saved, recipe, timers) {
  const base = recipe.parsed?.servings || 0;
  const factor = base && saved.servings ? saved.servings / base : 1;
  const steps = stepsFor(recipe, factor);
  const parts = recipe.parsed?.step_parts?.length === steps.length ? recipe.parsed.step_parts : [];
  const timed = steps.map((t, i) => stepSeconds(t, parts[i]));
  const step = Math.min(saved.step, steps.length);
  const here = Object.entries(timers).filter(([k]) => k.startsWith(saved.id + '/' + step + '/')).map(([, t]) => left(t));
  const running = here.filter((s) => s > 0);
  return {
    id: saved.id, recipe, factor, steps, timed, step,
    lengths: stepLengths(timed, totalMinutes(recipe, timed)),
    running: running.length ? Math.max(...running) : null,
    ringing: here.includes(0),
  };
}

// A short beep. Only works after a tap has unlocked audio, which starting a timer does.
let audio = null;
function beep() {
  if (!audio) return;
  const osc = audio.createOscillator();
  osc.frequency.value = 880;
  osc.connect(audio.destination);
  osc.start();
  osc.stop(audio.currentTime + 0.3);
}

export async function render(el) {
  const [all] = await Promise.all([sync('/recipes/sync', 'recipes'), loadFavorites()]);
  const recipes = new Map(all.filter((r) => !r.deleted).map((r) => [r.id, r]));
  let focus = null, picking = !load().dishes.length, favoritesOnly = false, note = '', rang = '';
  const got = new Set();
  let showFood = false;
  const view = h('div');
  el.append(view);

  const button = (label, onclick, cls) => h('button', { type: 'button', class: cls, onclick }, label);
  const act = (fn) => () => { const m = load(); fn(m); save(m); draw(); };
  const move = (d, step) => act((m) => {
    // Only silence an alarm that has gone off; a pot still cooking keeps its timer.
    Object.entries(m.timers).filter(([k, t]) => k.startsWith(d.id + '/' + d.step + '/') && !left(t)).forEach(([k]) => delete m.timers[k]);
    const saved = m.dishes.find((x) => x.id === d.id);
    if (saved) saved.step = Math.max(0, step);
    if (focus === d.id) focus = null;
  });

  function startTimer(d, seconds) {
    if (!audio) {
      try { audio = new (window.AudioContext || window.webkitAudioContext)(); } catch { /* no sound; the screen still shows it */ }
      note = 'Keep this screen open to hear timers. For a locked phone, also set the iPhone timer.';
    }
    focus = null;
    act((m) => { m.timers[d.id + '/' + d.step + '/0'] = { end: Date.now() + seconds * 1000, label: d.recipe.title }; })();
  }

  function picker() {
    const chosen = new Set(load().dishes.map((d) => d.id));
    const list = [...recipes.values()].filter((r) => !favoritesOnly || isFavorite(r.id)).sort((a, b) => a.title.localeCompare(b.title));
    return h('div', { class: 'card' },
      h('div', { class: 'row' }, h('strong', null, 'Add dishes'), button('Done', () => { picking = false; draw(); })),
      h('p', null,
        button("Today's plan", async () => {
          try {
            const res = await api('/meal-plan/sync');
            const planned = res.entries.filter((e) => !e.deleted && e.plannedDate === localDate() && e.mealType === 'dinner' && recipes.has(e.recipeId));
            planned.forEach((e) => addDish(e.recipeId, e.servings));
            note = planned.length ? '' : 'No recipe is planned for tonight.';
          } catch (x) { note = x.message; }
          draw();
        }, 'toggle'), ' ',
        h('button', { type: 'button', class: 'toggle', 'aria-pressed': String(favoritesOnly), onclick() { favoritesOnly = !favoritesOnly; draw(); } }, 'Favorites')),
      list.map((r) => h('label', null, h('input', {
        type: 'checkbox', checked: chosen.has(r.id),
        onchange(e) { act((m) => { if (e.target.checked) m.dishes.push({ id: r.id, step: 0, servings: 0 }); else removeDish(m, r.id); })(); },
      }), r.title)));
  }

  function draw() {
    const m = load();
    const dishes = m.dishes.filter((d) => recipes.has(d.id)).map((d) => build(d, recipes.get(d.id), m.timers));
    const ringing = dishes.find((d) => d.ringing);
    const coach = ringing || dishes.find((d) => d.id === focus && !isDone(d)) || dishes.find((d) => d.id === nextDish(dishes));
    rang = dishes.filter((d) => d.ringing).map((d) => d.id).join();
    const y = window.scrollY;
    const wait = (d) => Math.floor(waitSeconds(d, dishes) / 60);

    const chips = Object.entries(m.timers).map(([key, t]) => {
      const id = key.split('/')[0];
      const b = button('', () => {
        if (left(t)) { focus = id; draw(); } else act((x) => { delete x.timers[key]; })();
      }, left(t) ? 'toggle' : '');
      b.dataset.end = t.end;
      b.dataset.label = t.label;
      return b;
    });

    const coachCard = () => {
      const timer = m.timers[coach.id + '/' + coach.step + '/0'];
      const seconds = coach.timed[coach.step];
      const countdown = timer ? button('', act((x) => { delete x.timers[coach.id + '/' + coach.step + '/0']; }), 'toggle') : null;
      if (countdown) { countdown.dataset.end = timer.end; countdown.dataset.label = 'Cancel'; }
      return h('div', { class: 'card coach' },
        h('h2', null, coach.recipe.title),
        h('div', { class: 'muted' }, isDone(coach) ? 'All steps done'
          : 'Step ' + (coach.step + 1) + ' of ' + coach.steps.length + (wait(coach) ? ' - can wait ' + wait(coach) + ' min' : '')),
        isDone(coach) ? null : h('p', { class: 'cook-step' }, coach.steps[coach.step]),
        countdown || (!isDone(coach) && seconds ? button('Start ' + clock(seconds), () => startTimer(coach, seconds), 'toggle') : null),
        h('div', { class: 'row cook-nav' },
          h('button', { type: 'button', disabled: coach.step === 0, onclick: move(coach, coach.step - 1) }, 'Back'),
          isDone(coach) ? null : button('Done, next', move(coach, coach.step + 1))));
    };

    const others = dishes.filter((d) => d !== coach && !isDone(d));
    view.replaceChildren(h('div', null,
      h('p', null, h('a', { href: '#/cookbook' }, '< Cookbook')),
      h('h1', null, 'Meal Mode'),
      h('p', null,
        button('Add dish', () => { picking = !picking; draw(); }, 'toggle'), ' ',
        dishes.length ? button('Ingredients', () => { showFood = !showFood; draw(); }, 'toggle') : null, ' ',
        dishes.length ? button('End meal', () => {
          if (!confirm('End this meal? Your place in each recipe is cleared and its timers stop.')) return;
          localStorage.removeItem(KEY);
          location.hash = '#/cookbook';
        }, 'toggle') : null),
      note ? h('p', { class: 'err', role: 'alert' }, note) : null,
      picking ? picker() : null,
      showFood ? h('div', { class: 'card' }, dishes.map((d) => h('div', null, h('strong', null, d.recipe.title),
        ingredientLines(d.recipe, d.factor).map((i, n) => {
          const key = d.id + '/' + n;
          return h('label', null, h('input', { type: 'checkbox', checked: got.has(key), onchange(e) { if (e.target.checked) got.add(key); else got.delete(key); } }),
            [i.quantity, i.name].filter(Boolean).join(' '));
        })))) : null,
      dishes.length ? h('p', { class: 'muted' }, 'All ready in about ' + Math.ceil(Math.max(...dishes.map(remaining)) / 60) + ' min')
        : h('p', { class: 'muted' }, 'Add the dishes you are cooking.'),
      chips.length ? h('div', { class: 'chips' }, chips) : null,
      coach ? coachCard() : dishes.length ? h('div', { class: 'card' }, h('h2', null, 'Dinner is ready.')) : null,
      others.length ? h('h2', null, 'Meanwhile') : null,
      others.map((d) => h('button', { type: 'button', class: 'card meanwhile', onclick() { focus = d.id; draw(); } },
        h('strong', null, d.recipe.title),
        h('div', { class: 'muted' }, d.running != null ? 'Timer running' : wait(d) ? 'Can wait ' + wait(d) + ' min' : 'Ready for you'),
        h('div', null, d.steps[d.step]))),
      dishes.length ? h('h2', null, 'Steps by recipe') : null,
      h('div', { class: 'meal-lists' }, dishes.map((d) => h('div', { class: 'card' },
        h('div', { class: 'row' }, h('strong', null, d.recipe.title), button('Remove', act((x) => removeDish(x, d.id)), 'link')),
        h('div', { class: 'muted' }, d.step + ' of ' + d.steps.length + ' done'),
        d.steps.map((t, i) => h('label', { class: i < d.step ? 'did' : i === d.step ? 'now' : '' },
          h('input', { type: 'checkbox', checked: i < d.step, onchange(e) { move(d, e.target.checked ? i + 1 : i)(); } }), t)))))));
    tick();
    window.scrollTo(0, y);
  }

  // Only the countdowns change between taps; a whole redraw waits for an alarm to go off.
  function tick() {
    view.querySelectorAll('[data-end]').forEach((b) => {
      const s = left({ end: Number(b.dataset.end) });
      b.textContent = s ? b.dataset.label + ' ' + clock(s) : b.dataset.label === 'Cancel' ? 'Stop alarm' : b.dataset.label + ': DONE - stop';
    });
  }
  const timer = setInterval(() => {
    const m = load();
    const now = [...new Set(Object.entries(m.timers).filter(([, t]) => !left(t)).map(([k]) => k.split('/')[0]))];
    if (now.some((id) => !rang.split(',').includes(id))) draw(); else tick();
    if (now.length) beep();
  }, 1000);
  window.addEventListener('hashchange', () => clearInterval(timer), { once: true });

  draw();
  keepAwake();
}
