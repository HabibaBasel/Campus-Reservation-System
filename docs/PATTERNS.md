# Pattern matrix

Code: `src/campus/patterns/<pattern>/`. Scenarios: `./scenarios.sh`.

| Pattern | Category | Design problem | Participating classes | Usage scenario | Benefit / trade-off |
|---|---|---|---|---|---|
| Singleton | Creational | One shared catalog and booking store for the whole server. | CampusDataStore | Every request sees the same bookings. | Global state makes isolated testing harder (scenarios use fresh seed data). |
| Factory Method | Creational | Each resource type starts with different policy, role access, training and check-in defaults. | ResourceFactory, RoomFactory, LabFactory, MeetingSpaceFactory, EquipmentFactory, Resource | Admin adds a Lab and it automatically needs safety review. | One creator class per type. |
| Composite | Structural | Campus > building > room hierarchy handled uniformly. | ResourceComponent, Group, Resource | Total capacity of a building or a single room use the same call. | Generic interface hides leaf-only fields. |
| Proxy | Structural | Role access, training, hours, advance-booking window and maintenance checks before booking. | BookingService, RealBookingService, EligibilityProxy | A student is refused the Seminar Hall, and Omar the lab, before anything is stored. | Extra indirection on every booking. |
| Strategy | Behavioral | Approval steps vary by resource and requester. | ApprovalStrategy, Immediate, AdminApproval, SafetyReview | Student lab request needs safety then admin; faculty only safety. | Clients must know which strategy a resource uses. |
| Observer | Behavioral | Waiting users must learn when a slot opens. | SlotRelease.Subject, Observer, WaitlistObserver, ActivityLogObserver | Cancelling a booking notifies the first eligible person on the waitlist, who then holds the slot for 15 minutes. | Notification order is implicit. |
| State | Behavioral | Allowed actions depend on the reservation lifecycle. | ReservationState, Pending, Confirmed, ChangePending, CheckedIn, Cancelled, Rejected, NoShow, Reservation | Cancelling a checked-in booking is refused; a time change on a confirmed booking moves it to ChangePending until an admin decides. | More classes than a status field. |
| Builder (bonus) | Creational | Booking requests have several parts and need validation. | BookingRequestBuilder, BookingRequest | Attendees above room capacity are rejected at build(). | Extra class for a small object. |
| Adapter (bonus) | Structural | Mock external calendar uses ICS text. | CalendarProvider, IcsVendorCalendar, IcsAdapter | Export reservations and import external events. | Only a minimal ICS subset is supported. |
| Facade (bonus) | Structural | Web layer needs one simple entry point. | CampusFacade | reserve() wires builder, proxy, booking and notifications. | Can grow into a large class. |
| Chain of Responsibility (bonus) | Behavioral | Multi-step approvals with different approvers. | ApprovalHandler, SafetyReviewHandler, AdminHandler | Safety officer approves step one, admin step two. | A request with no handler fails at runtime. |
| Template Method (bonus) | Behavioral | Reports share one skeleton. | ReportTemplate, UtilizationReport, CancellationReport | Utilization and cancellation reports differ only in row collection. | Inheritance couples reports to the template. |

## Diagrams

The class diagrams are in `docs/uml/` (PNG and SVG): `uml-00-complete`, `uml-01-domain-model`, and one per pattern from `uml-02-singleton` to `uml-13-template-method`.
