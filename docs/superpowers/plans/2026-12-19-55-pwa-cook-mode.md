# Plan 55: PWA cook mode

**Status:** built, untested on iPhone
**Depends on:** Plans 50-53 deployed
**Owns:** backend/internal/httpapi/web/js/cookbook.js, style.css

## Scope

Start cooking from a recipe: one step at a time with Back/Next, ingredient list, scaled amounts (step_parts, same rules as Android renderStep), screen wake lock. Not in v1: step timers (a web page cannot alert in the background on iOS).

## Done when

A recipe can be cooked step by step on an iPhone with the screen staying on.
