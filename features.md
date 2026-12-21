# The Kampus Kapsule: Observed Features (KampusKapsule-)

Based on screenshots of the reference app. Personal details are excluded.
Rules marked "to verify" must be checked against your college's official criteria.

## 1. Navigation
- Bottom bar: Dashboard, Attendance, More, Planner, Marks

## 2. Dashboard
- Profile header with rank badge ("Regent")
- Header actions: QR/scan icon, settings
- Profile menu: Reminders, Switch account, Logout
- Events carousel with "View all" and an "add your events" prompt
- Overview card: overall attendance ring (%), count of tracked subjects, link to full attendance
- "Today's classes" card (empty state: "No classes scheduled")
- Standings: overall attendance % and total marks (e.g., 354.67 / 450.00)
- Alerts section: e.g., "20 holidays this month" with a "Plan holiday" action
- "Semester Wrap" entry point

## 3. Attendance
- Header status message based on threshold (e.g., "Every subject is at 75% or above")
- Minimum attendance setting: 75%
- Per-subject card:
  - Subject name, subject code, credits
  - Present (P), Absent (A), Total (T) counts
  - Attendance percentage
  - Progress bar with a marker at the minimum threshold
  - Margin value (see Attendance Logic below)
- Sorted list of subjects

### Attendance Logic (to verify)
- Attendance % = P / T x 100
- Margin (if currently at or above minimum M):
  - Classes you can still miss = floor((P - M x T) / M)
  - Check: after missing x classes, P / (T + x) must stay >= M
- If below minimum:
  - Classes needed in a row = ceil((M x T - P) / (1 - M))
  - Check: after attending y more classes, (P + y) / (T + y) must ch M
- Margin of 0 shown in amber; negative shown as "classes needed"

## 4. Marks
- Header summary: overall published marks % and SGPA estimate
- Performance badge per subject (gem icons by tier)
- "Targets" view entry point
- Trend chart entry point
- Per-subject card:
  - Subject name, code, type (Theory / Practical / Theory and Practical)
  - Total score / maximum (e.g., 30 / 50, 86.17 / 100)
  - Components: CA-1, CA-2, CA-3, each with score, maximum, progress bar
  - Expand arrow
- Count of published results

### Marks Logic (to verify)
- Subject total = sum of component scores, shown against subject maximum
- Overall marks % = sum of scores / sum of maximums across published subjects
- SGPA estimate depends on credits and grade points: needs the grading table

## 5. Planner
- Day-by-day list of upcoming dates
- Each day shows class type (e.g., "Regular Classes") and tags ("Today", "Holiday")
- Per-day status control ("DO" with state)
- Holiday names on their dates (e.g., "Christmas - Holiday")
- Long-press a day to add a test entry ("cycle test")

## 6. More Menu
- Events
- Mess
- Clubs
- CGPA
- Notes
- Exam Time Table
- Attendance & Marks Updates
- Faculty Finder
- Kampus Blend
- Rides

## 7. Theming and Gamification (design, not core logic)
- Fantasy/RPG theme with character avatars and narrative lines
- Gem and badge icons tied to performance tiers
- Animated backgrounds and themed icons (shield, castle, scroll)

---

## Build Priorities
1. Attendance model and Margin logic (pure functions, unit-tested)
2. Marks model (components, totals, percentages)
3. Dashboard summary cards
4. Planner with holidays and test entries
5. More menu screens (stubs first)
6. Gamification and theming last

## Data Model (starting point)
- Subject(id, code, name, credits, type)
- AttendanceRecord(subjectId, date, status)  // present / absent
- Holiday(date, name)
- Component(subjectId, name, score, maximum)  // CA-1, CA-2, CA-3
- Event(id, title, date, type)
- Settings(minAttendance)
