// Run with: node internal/httpapi/testdata/mealrules_test.mjs
// Same cases as android/.../MealModeTest.kt, so both clients keep the same timing rules.
import assert from 'node:assert/strict';
import { stepLengths, waitSeconds, nextDish, stepSeconds, totalMinutes } from '../web/js/mealrules.js';

const dish = (id, lengths, extra = {}) => ({ id, lengths, step: 0, running: null, ringing: false, ...extra });

assert.deepEqual(stepLengths([null, 1200, null], 30), [300, 1200, 300]);
assert.deepEqual(stepLengths([null, 1200], 10), [120, 1200]);
assert.deepEqual(stepLengths([null, null], 0), [300, 300]);

const pair = [dish('salad', [600]), dish('roast', [2100])];
assert.equal(nextDish(pair), 'roast');
assert.equal(waitSeconds(pair[0], pair), 1500);

assert.equal(nextDish([dish('roast', [2100], { running: 2000 }), dish('salad', [600])]), 'salad');
assert.equal(nextDish([dish('salad', [600]), dish('roast', [2100], { ringing: true })]), 'roast');
assert.equal(nextDish([dish('a', [900], { running: 500 }), dish('b', [900], { running: 100 })]), 'b');
assert.equal(nextDish([dish('a', [60], { step: 1 })]), null);

assert.equal(stepSeconds('Bake 20-22 minutes.'), 1200);
assert.equal(stepSeconds('Simmer 1 hour, then rest 10 mins.'), 4200);
assert.equal(stepSeconds('Chop the onion.'), null);
assert.equal(stepSeconds('Cook on high for 6 hours or low for 10 hours.'), 21600);
assert.equal(stepSeconds('Wait.', [{ kind: 'timer', quantity: 90, unit: 'seconds' }]), 90);
assert.equal(totalMinutes({ minutes: 0 }, [90, null]), 2);
assert.equal(totalMinutes({ minutes: 25 }, [90]), 25);
console.log('mealrules: all cases pass');
