---
id: spiffe://chalkboard/all-day-off-by-one/hypothesis/device-import
asserted: "DeviceCalendarImporter keeps the UTC-midnight BEGIN of all-day instances; UI reads it in local time"
source: code:android/app/src/main/java/org/greensidegaming/chalkboard/data/calendar/DeviceCalendarImporter.kt:56
method: inferred
confidence: corroborated
verify: "unit test: all-day deviceEvent for 2026-12-25 lands on Dec 25 in America/Chicago"
---
Verdict: Confirmed (code plus date-math repro). Not yet proven this is the source of the user's event; likely, since the Google poll reads only the primary calendar.

[[Case - All-day events show a day early]]
