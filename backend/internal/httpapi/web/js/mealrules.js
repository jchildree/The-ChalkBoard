// Meal Mode timing rules, matching android/.../data/cookbook/MealMode.kt. No DOM here.
const UNTIMED_FLOOR = 120;
const UNTIMED_DEFAULT = 300;
const unitSeconds = (u) => (/^h/i.test(u) ? 3600 : /^m/i.test(u) ? 60 : 1);
// The first number of a range such as "20-22 minutes" is the one kept.
const TIME = /(\d+)(?:\s*(?:-|to)\s*\d+)?\s*(hours?|hrs?|minutes?|mins?|seconds?|secs?)\b/gi;

// A step's timer total in seconds, or null when it has none.
export function stepSeconds(text, parts) {
  const timers = (parts || []).filter((p) => p.kind === 'timer' && p.quantity > 0);
  const times = timers.length
    ? timers.map((p) => p.quantity * unitSeconds(p.unit || 'm'))
    : [...text.matchAll(TIME)].map((m) => Number(m[1]) * unitSeconds(m[2]));
  // "High for 6 hours or low for 10" is a choice of settings, not two waits.
  const either = /\bhigh\b/i.test(text) && /\blow\b/i.test(text);
  const total = either && times.length ? Math.min(...times) : times.reduce((a, t) => a + t, 0);
  return total ? Math.round(total) : null;
}

export const totalMinutes = (recipe, timed) =>
  recipe.minutes > 0 ? recipe.minutes : Math.ceil(timed.reduce((a, t) => a + (t || 0), 0) / 60);

export function stepLengths(timed, minutes) {
  const untimed = timed.filter((t) => t == null).length;
  const spare = minutes * 60 - timed.reduce((a, t) => a + (t || 0), 0);
  const share = !untimed ? 0 : minutes <= 0 ? UNTIMED_DEFAULT : Math.max(UNTIMED_FLOOR, Math.floor(spare / untimed));
  return timed.map((t) => (t == null ? share : t));
}

// A dish is {id, lengths, step, running: seconds left or null, ringing}.
export const isDone = (d) => d.step >= d.lengths.length;
export const remaining = (d) =>
  (isDone(d) ? 0 : (d.running ?? d.lengths[d.step]) + d.lengths.slice(d.step + 1).reduce((a, b) => a + b, 0));
export const waitSeconds = (dish, all) => Math.max(0, ...all.map(remaining)) - remaining(dish);

export function nextDish(all) {
  const open = all.filter((d) => d.ringing || !isDone(d));
  const ringing = open.find((d) => d.ringing);
  if (ringing) return ringing.id;
  const idle = open.filter((d) => d.running == null);
  const best = idle.length
    ? idle.sort((a, b) => waitSeconds(a, all) - waitSeconds(b, all))[0]
    : open.sort((a, b) => a.running - b.running)[0];
  return best ? best.id : null;
}
