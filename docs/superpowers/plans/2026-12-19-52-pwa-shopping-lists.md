# Plan 52: PWA Shopping and Lists

**Status:** not-started
**Depends on:** Plan 50 committed
**Owns:** `web/js/shopping.js`, `web/js/lists.js`

## Goal

The shared shopping list and general lists: view, add, check off, remove.

## Steps

1. **Read first:** the shopping aggregate and lists handlers, the Android DTOs, and the sync/merge policy so web edits do not clobber Android edits (last-write-wins fields and tombstones). Write down exact field names and routes before coding.
2. Overwrite the stub module(s) you own with `render(container)` implementations.
   Do not edit `router.js` or any other shared file.
3. Online only: every action calls the API; failures show a clear message and
   a retry. No local cache, no queue.
4. Respect roles: kids see only what the Android kid UI shows; hide, and rely
   on the server to enforce.
5. No inline script or style (CSP). Reuse `api.js` and `style.css`; add
   area styles to a section at the end of `style.css` only if unavoidable.
6. Tests: Go tests for any new or changed handler; a manual checklist in this
   file for the screens, run on a real iPhone in Plan 54.

## Done when

Items added on the web appear on Android and vice versa; checking off on one is seen on the other.
