# Campus Facilities & Equipment Reservation System

Java back end (built-in JDK HTTP server) with a plain HTML/CSS/JS front end. Data is seeded in memory and resets on restart.

## Run

Windows: double-click `run.bat`. It compiles, starts the server and opens the browser. If the server is already running on port 8080 it only opens the site.
Linux/macOS: `./run.sh`

The site runs at http://localhost:8080. Requires JDK 17 or newer.

Accounts, password `1234`: sara (student), omar (student, no training), mona (TA), hassan (faculty), hany (staff, safety officer), admin.

Pattern scenarios in the terminal: double-click `scenarios.bat` on Windows, or `./scenarios.sh` on Linux/macOS.

## Structure

| Path | Content |
|---|---|
| `src/campus/patterns/<pattern>/` | one file per pattern |
| `src/campus/model`, `src/campus/data` | model classes and seed data |
| `src/campus/api` | HTTP server and JSON |
| `src/campus/demo/PatternScenarios.java` | runnable scenario for each pattern |
| `web/` | website |
| `docs/PATTERNS.md` | pattern matrix |
| `docs/uml/` | UML class diagrams |

## Patterns

Required: Singleton, Factory Method, Composite, Proxy, Strategy, Observer, State.
Bonus: Builder, Adapter, Facade, Chain of Responsibility, Template Method.

## Who can book what

| Resource | Roles |
|---|---|
| Study rooms | all |
| Laboratories | student, TA, faculty, admin (lab-safety training required) |
| Meeting rooms | TA, faculty, staff, admin (TA needs admin approval) |
| Seminar Hall | faculty, staff, admin |
| Projector, laptop cart | TA, faculty, staff, admin |
| 3D printer | all with 3d-printer training |

Maximum booking length, active reservations and advance booking days depend on the role.

## Rules worth knowing

- A person cannot hold two reservations that overlap in time, including when changing a booking or joining a waitlist.
- Changing the time of a confirmed booking creates a change request. The old time stays valid until an admin approves.
- Waitlists are first come, first served. When a slot reopens, the first eligible person is notified and holds the slot for 15 minutes. If the hold expires, they are removed and the next person is notified. Nobody else can book the slot during the hold.
- A confirmed booking that nobody checks in for becomes a no-show only when an admin presses Release no-shows. Manage bookings shows a notice when some are overdue.
- Adding maintenance over a time where someone is checked in is refused and nothing is saved. Other affected bookings are cancelled and their owners notified.
- Demo bookings are always placed inside operating hours, whatever time the server starts.
- Admins can rename a building (resources follow the new name), and edit any resource: capacity, hours, features, owner, required training, approval policy, check-in and no-show rules, calendar sync and who can book.

## Demo flow

1. Sara: Find a resource, search tomorrow, reserve a free room.
2. Omar: try the same slot, get the conflict, join the waitlist.
3. Admin: My reservations, show everyone, cancel Omar's "Project meeting". Sara is notified.
4. Sara's Chemistry Lab request: Hany approves the safety step, admin approves the last step.
5. Sara changes the time of a confirmed booking: it becomes a change request, the old time stays valid until the admin approves.
6. Admin: Manage bookings groups every booking by status, and the Attendance tab lists who checked in per place and date.
7. Admin: Release no-shows frees Omar's unattended booking.
8. Admin: Reports.
