# Plan 51: PWA Home and Calendar/tasks

**Status:** built 2026-12-19 on feat/pwa-wave2; exercised in Chrome against a local stack (fresh DB); needs real-iPhone check (Plan 54). Tested: signup, Home, add/delete event, add/tick task, Home reflects both. Chores (days>0) are hidden; Google/device events are read-only.
**Depends on:** Plan 50 committed
**Owns:** `web/js/home.js`, `web/js/calendar.js`

## Goal

Today dashboard (tonight's dinner, reminders) and a calendar with events and tasks that can be added, edited, completed, and deleted.

## Steps

1. **Read first:** the calendar/task/event handlers and the Android DTOs, plus how Home gets tonight's dinner and reminders. Write down exact field names and routes before coding.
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

A phone user can see today, add an event and a task, tick a task done, and the same data shows on Android after its next sync.
