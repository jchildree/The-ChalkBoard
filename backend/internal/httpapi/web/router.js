import { session } from './api.js';

// Each area is one module that exports render(container). Wave 2 plans
// replace the stub files; this table does not change.
export const routes = {
  '/home': './js/home.js',
  '/calendar': './js/calendar.js',
  '/cookbook': './js/cookbook.js',
  '/mealplan': './js/mealplan.js',
  '/mealmode': './js/mealmode.js',
  '/shopping': './js/shopping.js',
  '/lists': './js/lists.js',
  '/requests': './js/requests.js',
  '/family': './js/family.js',
  '/pantry': './js/pantry.js',
  '/projects': './js/projects.js',
  '/import': './js/import.js',
};
const PUBLIC = ['/login', '/signup', '/join'];

export function currentPath() {
  return (location.hash.slice(1).split('?')[0]) || '/home';
}

export async function resolve(path) {
  const authed = !!session.get();
  if (!authed && !PUBLIC.includes(path)) return { redirect: '#/login' };
  if (authed && PUBLIC.includes(path)) return { redirect: '#/home' };
  if (PUBLIC.includes(path)) return { auth: path };
  if (routes[path]) return { module: routes[path] };
  return { redirect: '#/home' };
}
