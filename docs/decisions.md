# Design Decisions and Differences from the Deliverables

This file lists every decision that changes or adds to the contract in `docs/ARCHITECTURE.md`, and every place where the code differs from Deliverables 2 to 5. Use it as the source for the "Design changes" part of the final report.

## 1. Decisions taken during implementation

| ID | Decision | Why | Where it applies |
|---|---|---|---|
| D1 | A PENDING hearing can be rescheduled and stays PENDING until the judge approves it. Adjourning a PENDING hearing is still not allowed. | UC-06 ext 12a and UC-07 ext 7a say the judge can ask for a change and the clerk then updates the proposed date. The first contract had no way to do that. | `HearingStatusRules`, UC-06, UC-07, ARCHITECTURE.md sections 4 and 5 |
| D2 | A hearing outcome can be recorded by a JUDGE (own cases only) or a CLERK (any case). The case history records who did it (`performed_by`). | UC-09 says an authorized clerk may also record outcomes. The first contract allowed only the judge. | UC-09, ARCHITECTURE.md section 4 |
| D3 | One cause list per date. An unpublished list is regenerated in place (same list number, entries replaced). A published list returns 409 "already published". `V20__cause_list_unique_date.sql` adds a unique constraint on `cause_list.hearing_date`, and the service checks it too. | Generating twice for the same date would otherwise create two lists. | UC-08, `V20__cause_list_unique_date.sql`, ARCHITECTURE.md sections 3 to 5 |
| D4 | Propose, approve and reschedule a hearing on a DISPOSED or CLOSED case return 409. Recording an outcome for a hearing that was already SCHEDULED stays allowed. | A closed case should not get new hearings, but a hearing that is already scheduled must still be completable. | UC-06, UC-07, UC-09 |
| D5 | When the judge of a case is reassigned (UC-04, implemented by c2), PENDING and SCHEDULED hearings in the future and ADJOURNED hearings (no date) move to the new judge. If the new judge already has a hearing at one of those times, the whole reassignment fails with 409 and nothing changes. Past and COMPLETED hearings keep their old judge. | `hearing.judge_id` is copied from the current assignment and would otherwise become stale. | UC-04, UC-06, UC-07 (the double-booking check uses `hearing.judge_id`) |
| D6 | Validation errors return 422 everywhere (never 400). 409 is for business conflicts, 404 for missing records, 401 and 403 for access. | The first contract said "422/400". The backend already returns 422. | All endpoints, `docs/test-plan.md` |
| D7 | New read endpoints `GET /api/hearings?caseId=&status=&date=` and `GET /api/hearings/{id}` for CLERK (all cases) and JUDGE (own cases, through `CaseAccessService`). | UC-07 and UC-09 need to select an existing hearing, and a clerk must see PENDING hearings after a judge asks for a change. The first contract had no way to list hearings. | UC-06, UC-07, UC-09, ARCHITECTURE.md section 4 |
| D8 | Approving a PENDING hearing whose date and time has already passed returns 409 ("reschedule first"). Adjourning a SCHEDULED hearing on a DISPOSED or CLOSED case stays allowed. | Without the first rule a stale PENDING hearing could be approved into the past. The second keeps a way to cancel a date. | UC-06, UC-07 (assumptions, confirm during review) |
| D9 | Resolves OQ-5. `PATCH /api/users/{id}/role` never deletes the old profile row. The new role's profile row is created only if the user has never held that role, and then the request must carry its required fields (422 if missing, 409 if the number is already used). If the profile row already exists it is reused and no fields are needed. The change returns 409 if the admin changes their own role, the new role equals the current role, or the user is a judge with a current assignment, current counsel of a party, or a party in any case. A role change invalidates the user's existing token (JwtFilter compares the role). `PUT /api/users/{id}` never changes username or role; `PATCH .../deactivate` is idempotent and returns 409 for the admin's own account. | Deleting a profile would lose data (judge number, bar number) and break references if the person later returns to that role. The 409 cases would otherwise break case scoping (section 6) for cases the user is attached to. | UC-12, ARCHITECTURE.md section 4 row 12, `UserService` |

## 2. Differences between the documents and the implementation (for the report)

| # | Document | What it says | What we do | Action for the report |
|---|---|---|---|---|
| 1 | Deliverable 2 (proposal) | Java Swing/JavaFX desktop client, Oracle database, JDBC. | React web client, Spring Boot REST backend, H2 for development and PostgreSQL for production. | Explain that the web stack allows deployment. The layered design from Deliverable 5 (controller, service, repository, database) is unchanged. |
| 2 | Deliverable 3, UC-02 | The clerk enters the case number. | The server generates the case number (CASE-YYYY-NNNN) from a number sequence. | Fix the SRS wording. This also removes the duplicate-case-number problem (ext 9a) for normal use. |
| 3 | Deliverable 3, UC-06 | Main scenario repeats "System records the hearing as scheduled/pending approval" in steps 9, 10 and 12. | Proposing gives PENDING. The judge's approval gives SCHEDULED. | Fix the SRS wording to one step for each event. |
| 4 | Deliverable 3, UC-09 | An authorized clerk may also record outcomes. | Implemented as written (decision D2). | Update the use-case diagram if it is redrawn: the Clerk actor is now also linked to Record Hearing Outcome. |
| 5 | Deliverable 3, UC-06 and UC-07 | The judge can ask for a change and the clerk updates the date. | A PENDING hearing can be rescheduled (decision D1). | None, the behaviour now matches the use case. |
| 6 | Deliverable 4 (domain model) and Deliverable 5 (class diagram) | Domain model uses `Case`, `userId`, `passwordHash`. The design uses `CourtCase`, `UserAccount`, `displayName`. It also adds `JudgeAssignment`, `LegalRepresentation`, `CauseListEntry` and `HearingOutcome`. | The design class diagram is the source of truth (as stated in ARCHITECTURE.md). | Say that the design refines the domain model. |
| 7 | Deliverable 5 | A cause list has no uniqueness rule. | One cause list per date (decision D3). | Add the rule to the class diagram note for `CauseList`. |
| 8 | Deliverable 2 and Deliverable 3 | Team member names and registration numbers differ: the proposal lists both members as 25I-0898 and names the second member "Muhammad Fasih", while Deliverable 3 uses "Syed Muhammad Fasih (25I-0992)". | Not a code change. | Make the names and registration numbers consistent in the final report. |

## 3. Still open

| ID | Question | Current assumption |
|---|---|---|
| OQ-4 | Does an outcome of JUDGMENT_RESERVED or DISPOSED change the case status? | No. The status changes only through UC-05. |
