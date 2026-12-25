---
id: spiffe://chalkboard/all-day-off-by-one/subject/case
asserted: "All-day events (holidays) display one day early west of UTC"
source: user
method: reproduced
confidence: verified
verify: "TZ=America/Chicago node -e 'console.log(new Date(\"2026-12-25T00:00:00Z\").getDate())' prints 24"
---
# Case: All-day events show a day early
Status: Closed 2026-12-24, fixed in PR #134. Seen 2026-12-24: today shows Christmas.

[[Suspect - Device calendar all-day stored as UTC midnight]]
[[Suspect - Google poll all-day stored as UTC midnight]]
