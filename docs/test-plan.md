# e-Judiciary Test Plan

Derived from Deliverable 3 (main scenario and Extensions of UC-01 to UC-12), `docs/ARCHITECTURE.md` (API contract, business rules, access scoping) and the c3 rules classes (`CaseStatusRules`, `HearingStatusRules`, `SlotRules`).

## How to use this plan

- Run it in Wave 3. For each row fill **Result** with PASS, FAIL or BLOCKED, plus the date and tester initials, for example `PASS 2026-12-10 KZ`.
- **Type**: `UNIT` is a pure-Java rules test. `API` is a MockMvc or HTTP test against the backend. `UI` is a manual or browser test of the frontend. `DB` is a schema or migration check.
- **Steps** name the main-scenario step numbers (`Main 5-7`) or the extension code (`Ext 5a`) from Deliverable 3 where they apply.
- Role names are ADMIN, CLERK, JUDGE, LAWYER and LITIGANT. Unless stated, "401" means no or invalid token and "403" means the wrong role or a case outside the user's scope (contract sections 4 and 6).
- Validation failures are expected as `400` (see OQ-9). Rows marked BLOCKED depend on an open question at the end of this file.
- Rows marked *Assumption* are not fixed by the contract. Confirm them when the code is reviewed.

## UC-01 Authenticate User

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-01-01 | UC-01 | API | Main 1-9: POST /api/auth/login with valid username, password and matching role. Repeat for each role (ADMIN, CLERK, JUDGE, LAWYER, LITIGANT). | 200 with token, userId, displayName, role. Role equals the account role. | |
| TC-01-02 | UC-01 | API | Call GET /api/auth/me with the token from the login. | 200 with the current user and role. No password hash in the body. | |
| TC-01-03 | UC-01 | UI | Main 1-9: open the app, pick a role, enter credentials, submit. | Role-specific login fields are shown, then the dashboard for that role. Token is stored and used by later calls. | |
| TC-01-04 | UC-01 | API | Ext 6a: login with the username missing, then with the password missing, then with the role missing. | 400 with ApiError whose details name the missing field. No token issued. | |
| TC-01-05 | UC-01 | UI | Ext 6a: leave required fields empty and submit. | The form asks the user to complete the required fields. No request is sent or the 400 is shown clearly. | |
| TC-01-06 | UC-01 | API | Ext 8a: login with a valid username and a wrong password. | 401 with a generic message. No token. | |
| TC-01-07 | UC-01 | API | Ext 8a: login with an unknown username. | 401 with the same generic message as the wrong-password case (no user enumeration). | |
| TC-01-08 | UC-01 | API | Ext 8b: login with valid credentials but a role that differs from the account role (e.g. a litigant selecting JUDGE). | 401. No token. | |
| TC-01-09 | UC-01 | API | Login with valid credentials for an account whose is_active is false. | Denied (401). No token. (Status code to be confirmed against c2's implementation.) | |
| TC-01-10 | UC-01 | API | Ext 8c: make the database unavailable (stop it or force a repository failure) and call login. | 5xx ApiError JSON. No stack trace or SQL in the body. The user is told login cannot be completed. | |
| TC-01-11 | UC-01 | API | Inspect login, /me and error responses. | password_hash and the raw password never appear in any response. | |
| TC-01-12 | UC-01 | API | Call any protected endpoint with no token, a malformed token, and an expired token. | 401 each time. | |
| TC-01-13 | UC-01 | DB | Load the dev seed and read every user's password_hash. | Every hash is BCrypt. No plain-text passwords stored. | |
| TC-01-14 | UC-01 | UI | Logged in as one role, open a page that belongs to another role by typing its URL. | The route guard redirects or shows a not-allowed page. The other role's data is not shown. | |

## UC-02 Register New Case

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-02-01 | UC-02 | API | Main 1-12: as CLERK, POST /api/cases with caseType, title, description, filingDate and one PLAINTIFF and one DEFENDANT. | 201 with the case incl. server-generated caseNumber (CASE-YYYY-NNNN) and status FILED. | |
| TC-02-02 | UC-02 | API | After the registration above, read the case history. | Exactly one REGISTRATION entry with resulting_status FILED and performed_by the clerk, written in the same transaction. | |
| TC-02-03 | UC-02 | API | Main 7: register with a lawyerId on a party. | 201. A legal_representation row exists for that party. The lawyer is shown as counsel on the case. | |
| TC-02-04 | UC-02 | API | Main 7: register with no lawyer for any party (counsel is optional). | 201. No legal_representation rows are created. | |
| TC-02-05 | UC-02 | API | Ext 3a: omit caseType, then title, then filingDate. | 400 with ApiError details naming each missing field. Nothing is stored. | |
| TC-02-06 | UC-02 | API | Ext 3b: send an invalid filingDate format, a title over 200 characters, a description over 2000 characters, and an unknown caseType. | 400 each time. Nothing is stored. | |
| TC-02-07 | UC-02 | API | Ext 5a: send parties with no PLAINTIFF, then with no DEFENDANT, then with an empty parties list. | 400 each time. Nothing is stored. | |
| TC-02-08 | UC-02 | API | Ext 5a: send a litigantId that does not exist, and one that belongs to a non-litigant user. | 400 or 404 as implemented. Nothing is stored. | |
| TC-02-09 | UC-02 | API | Ext 5a: list the same litigant twice in one case. | Rejected (400 or 409). No duplicate case_party row (unique case_id + litigant_id). | |
| TC-02-10 | UC-02 | API | Ext 5a: send a lawyerId that is not a LAWYER account. | 400. Nothing is stored. | |
| TC-02-11 | UC-02 | API | Ext 9a: register two cases one after the other, then two at the same time from two threads. | Case numbers are unique and sequential (see number_sequence). No 500 and no duplicate case_number. | |
| TC-02-12 | UC-02 | API | Ext 9b: force a failure after the case row is saved (e.g. during the history write). | Rollback: no case, no parties and no history exist. An error is returned. | |
| TC-02-13 | UC-02 | API | Call POST /api/cases as ADMIN, JUDGE, LAWYER and LITIGANT, and with no token. | 403 for each of those roles, 401 without a token. | |
| TC-02-14 | UC-02 | UI | Main 1-9 and Ext 3a: fill the form step by step, trying to submit with missing fields. | Field-level errors are shown. A successful submit shows the generated case number. | |

## UC-03 Search / Retrieve Case

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-03-01 | UC-03 | API | Main 1-7: as CLERK, GET /api/cases?caseNumber=<existing>. | 200 with that case's summary row. | |
| TC-03-02 | UC-03 | API | Main 3: search by caseType, by status, by party, by from/to filing dates, and with several filters together. | Only matching cases returned. Combined filters act as AND. | |
| TC-03-03 | UC-03 | API | Main 8-9: GET /api/cases/{id} as CLERK and as ADMIN. | 200 with the full details of any case. | |
| TC-03-04 | UC-03 | API | Ext 3a: send from later than to, and an invalid status value. | 400 with ApiError. No results. | |
| TC-03-05 | UC-03 | API | Ext 5a: search with a case number that does not exist. | 200 with an empty list. The UI tells the user that no case was found. | |
| TC-03-06 | UC-03 | API | Scope (list): run the same unfiltered search as JUDGE, LAWYER and LITIGANT. | Judge sees only cases where they hold the current assignment. Lawyer sees only cases where they currently represent a party. Litigant sees only cases where they are a party. | |
| TC-03-07 | UC-03 | API | Ext 8a: as JUDGE, LAWYER and LITIGANT request GET /api/cases/{id} for a case outside their scope. | 403 each time. No case data in the body. | |
| TC-03-08 | UC-03 | API | Search by the case number of a case outside the caller's scope (as LITIGANT). | 200 with an empty list (filtered out). The case's existence is not revealed. | |
| TC-03-09 | UC-03 | API | Request GET /api/cases/{id} for an id that does not exist. | 404. | |
| TC-03-10 | UC-03 | API | Judge who held a case earlier (assignment ended_on set) searches and opens that case. | Not listed. 403 on the detail endpoint. | |
| TC-03-11 | UC-03 | API | Call search and detail with no token. | 401. | |
| TC-03-12 | UC-03 | UI | Main 1-9: search, open a result, try to open a case that is not allowed (direct URL). | Results shown. The unauthorized case shows an access-denied message. | |

## UC-04 Assign Judge and Lawyer

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-04-01 | UC-04 | API | Main 3-10: as ADMIN, POST /api/cases/{id}/assignments/judge with a valid judgeId on a case with no judge. | 201/200. A judge_assignment row with ended_on NULL exists. A JUDGE_ASSIGNED history entry is written. | |
| TC-04-02 | UC-04 | API | Assign a different judge to a case that already has one. | The previous assignment gets ended_on set. The new one has ended_on NULL. Only one current judge exists. History records the change. | |
| TC-04-03 | UC-04 | API | Main 5-10: POST /api/cases/{id}/assignments/counsel with casePartyId and lawyerId. | A legal_representation row is created for that party. A COUNSEL_ASSIGNED history entry is written. | |
| TC-04-04 | UC-04 | API | Assign new counsel to a party that already has counsel. | The previous representation gets ends_on set. Only one current counsel per party. | |
| TC-04-05 | UC-04 | API | Ext 3a: assign a user who is not a JUDGE, an inactive judge, and a judgeId that does not exist. | 400 for the first two, 404 for the unknown id. Nothing changes. | |
| TC-04-06 | UC-04 | API | Ext 5a: assign a user who is not a LAWYER, and a casePartyId that belongs to a different case. | 400. Nothing changes. | |
| TC-04-07 | UC-04 | API | Ext 7a: send the judge request without judgeId, and the counsel request without lawyerId or casePartyId. | 400 with ApiError details. Nothing changes. | |
| TC-04-08 | UC-04 | API | Ext 8a: force a failure while the new assignment is saved. | Rollback: the previous judge is still current. No history entry is written. | |
| TC-04-09 | UC-04 | API | Assign judge and counsel to a case id that does not exist. | 404. | |
| TC-04-10 | UC-04 | API | Assign the judge who is already the current judge again. | Rejected with 409 so there is never a duplicate open assignment. (Assumption, see the notes.) | |
| TC-04-11 | UC-04 | API | Call both assignment endpoints as CLERK, JUDGE, LAWYER, LITIGANT and with no token. | 403 for those roles, 401 without a token. | |
| TC-04-12 | UC-04 | API | GET /api/lookup/judges, /lawyers and /litigants as ADMIN and CLERK, then as JUDGE, LAWYER and LITIGANT. | 200 with id, name and number for ADMIN and CLERK. 403 for the others. | |
| TC-04-13 | UC-04 | API | After assigning a new judge and new counsel, run UC-11 as the old and new judge and lawyer. | Scope follows the current assignments immediately: old ones lose the case, new ones see it. | |

## UC-05 Update Case Status

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-05-01 | UC-05 | API | Main 1-2: GET /api/cases/{id}/allowed-transitions for a FILED case as CLERK. | 200 with [IN_PROGRESS]. | |
| TC-05-02 | UC-05 | UNIT | Ask CaseStatusRules for allowed targets of every status. | FILED: IN_PROGRESS. IN_PROGRESS: JUDGMENT_RESERVED, DISPOSED. JUDGMENT_RESERVED: DISPOSED. DISPOSED: CLOSED. CLOSED: none. | |
| TC-05-03 | UC-05 | API | Main 3-8: PATCH /api/cases/{id}/status FILED to IN_PROGRESS with a reason, as CLERK. | 200. current_status updated. One STATUS_UPDATE history entry with the reason and resulting_status, in the same transaction. | |
| TC-05-04 | UC-05 | API | Run each legal transition: FILED to IN_PROGRESS, IN_PROGRESS to JUDGMENT_RESERVED, IN_PROGRESS to DISPOSED, JUDGMENT_RESERVED to DISPOSED, DISPOSED to CLOSED. | 200 each time with a STATUS_UPDATE history entry. | |
| TC-05-05 | UC-05 | API | Ext 3a: try FILED to DISPOSED, FILED to CLOSED, DISPOSED to IN_PROGRESS, CLOSED to anything, and the same status again. | 409 each time. Status unchanged. No history entry. | |
| TC-05-06 | UC-05 | API | Ext 4: send a status value that does not exist, and a missing newStatus. | 400 with ApiError. | |
| TC-05-07 | UC-05 | API | Send a reason longer than 500 characters. | 400 (history description is limited to 500). | |
| TC-05-08 | UC-05 | API | As the JUDGE who holds the current assignment, update the status. | 200, same behaviour as the clerk. History shows the judge as performed_by. | |
| TC-05-09 | UC-05 | API | As a JUDGE who is not assigned to the case, update the status. | 403. | |
| TC-05-10 | UC-05 | API | As ADMIN, LAWYER, LITIGANT and with no token. | 403 for those roles, 401 without a token. | |
| TC-05-11 | UC-05 | API | Ext 6a: force a failure after the status is changed but before commit. | Rollback: the previous status is kept and no history entry exists. | |
| TC-05-12 | UC-05 | API | Update the status of a case id that does not exist. | 404. | |
| TC-05-13 | UC-05 | UI | Ext 5a: choose a new status, then cancel the confirmation. | No request is sent. The status is unchanged. | |

## UC-06 Schedule Hearing

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-06-01 | UC-06 | UNIT | SlotRules boundaries: 09:00 ok, 15:30 ok, 16:00 not ok, 09:15 not ok, Saturday and Sunday not ok, past time not ok. | Results match section 5 (see SlotRulesTest). | |
| TC-06-02 | UC-06 | API | Main 2-7: GET /api/hearings/available-slots?caseId=&from=&to= as CLERK for a case with a judge. | Only valid 30-minute slots, Monday to Friday, 09:00 to 15:30, not in the past, and not taken by that judge, earliest first. | |
| TC-06-03 | UC-06 | API | Main 5-10: POST /api/hearings with a valid free slot and a venue. | 201 with hearing_number (HRG-YYYY-NNNN), status PENDING, judge_id equal to the case's current judge. A HEARING_PROPOSED history entry is written. | |
| TC-06-04 | UC-06 | API | Main 11: GET /api/hearings/pending as the case's JUDGE. | The new hearing is listed with its case and date/time. Hearings of other judges' cases are not listed. | |
| TC-06-05 | UC-06 | API | Main 13: POST /api/hearings/{id}/approve as the case's JUDGE. | 200. Status SCHEDULED. A HEARING_SCHEDULED history entry is written. | |
| TC-06-06 | UC-06 | API | Ext 3a: propose a hearing for a case id that does not exist. | 404. No hearing created. | |
| TC-06-07 | UC-06 | API | Propose a hearing for a case that has no judge assigned. | 409. No hearing created. | |
| TC-06-08 | UC-06 | API | Ext 5a: propose a slot on Saturday, on Sunday, at 16:00, at 09:15, at 08:30, in the past, and with a malformed date. | 400 each time (the SlotRules violation is in the message). No hearing created. | |
| TC-06-09 | UC-06 | API | Ext 6a: propose a slot that the same judge already has as PENDING, then one the judge has as SCHEDULED. | 409 each time. Nothing is created. The clerk can pick another slot. | |
| TC-06-10 | UC-06 | API | Propose the same slot for two cases that belong to two different judges. | Both succeed (201). | |
| TC-06-11 | UC-06 | API | Ext 6a (race): send two proposals for the same judge and slot at the same time. | Exactly one 201 and one 409. No 500. The DB unique constraint is the final guard. | |
| TC-06-12 | UC-06 | API | Approve as a JUDGE who is not assigned to that case. | 403. Status stays PENDING. | |
| TC-06-13 | UC-06 | API | Approve a hearing that is already SCHEDULED, ADJOURNED or COMPLETED. | 409. No history entry. | |
| TC-06-14 | UC-06 | API | Approve a hearing id that does not exist. | 404. | |
| TC-06-15 | UC-06 | API | Ext 12a: the judge asks for a change. The clerk moves the PENDING hearing to another slot. | BLOCKED by open question OQ-1 (no rule or endpoint for changing a PENDING hearing). Expected after the decision: new slot validated, hearing stays PENDING, change recorded in history. | |
| TC-06-16 | UC-06 | API | Call POST /api/hearings as JUDGE, LAWYER, LITIGANT, ADMIN and with no token. Call approve as CLERK. | 403 for those roles (401 without a token). | |
| TC-06-17 | UC-06 | API | Force a failure while the history entry is written during proposal and during approval. | Rollback: no hearing is created and no status change is kept. | |
| TC-06-18 | UC-06 | API | Send available-slots with from later than to, and for a case without a judge. | 400 for the first. 409 for the second. | |
| TC-06-19 | UC-06 | API | Send a venue longer than 60 characters. | 400. | |
| TC-06-20 | UC-06 | UI | Main 1-8 and Ext 8a: select a case, pick a slot, submit, or cancel before submitting. | Free slots shown. Submit creates a pending hearing. Cancel creates nothing. | |

## UC-07 Reschedule / Adjourn Hearing

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-07-01 | UC-07 | UNIT | HearingStatusRules for reschedule and adjourn on every status. | Adjourn only from SCHEDULED. Reschedule from SCHEDULED or ADJOURNED. PENDING and COMPLETED allow neither (see HearingStatusRulesTest). | |
| TC-07-02 | UC-07 | API | Main 1-10: PATCH /api/hearings/{id}/reschedule with a new valid free slot and a reason, on a SCHEDULED hearing, as CLERK. | 200. Status stays SCHEDULED. scheduled_at is the new time. A HEARING_RESCHEDULED history entry records the old and the new date and the reason. | |
| TC-07-03 | UC-07 | API | Main 1-10: PATCH /api/hearings/{id}/adjourn with a reason on a SCHEDULED hearing. | 200. Status ADJOURNED. scheduled_at NULL. A HEARING_ADJOURNED entry keeps the old date and the reason. | |
| TC-07-04 | UC-07 | API | Reschedule an ADJOURNED hearing with a new valid slot. | 200. Status SCHEDULED with the new date. HEARING_RESCHEDULED entry written. | |
| TC-07-05 | UC-07 | API | After adjourning a hearing, propose a new hearing for the same judge at the old slot. | 201. The adjourned hearing no longer blocks the slot. | |
| TC-07-06 | UC-07 | API | Ext 5a: reschedule into a slot that the same judge already has as PENDING or SCHEDULED. | 409. The hearing is unchanged. No history entry. | |
| TC-07-07 | UC-07 | API | Ext 5b: reschedule to Saturday, 16:00, 09:15, a past time, and a malformed date. | 400 each time. The hearing is unchanged. | |
| TC-07-08 | UC-07 | API | Adjourn a PENDING hearing. | 409 (a PENDING hearing cannot be adjourned). | |
| TC-07-09 | UC-07 | API | Reschedule or adjourn a COMPLETED hearing, and adjourn an already ADJOURNED hearing. | 409 each time. | |
| TC-07-10 | UC-07 | API | Send reschedule or adjourn without a reason. | 400. (Assumption: a reason is required.) | |
| TC-07-11 | UC-07 | API | Reschedule or adjourn a hearing id that does not exist. | 404. | |
| TC-07-12 | UC-07 | API | Call both endpoints as JUDGE, LAWYER, LITIGANT, ADMIN and with no token. | 403 for those roles, 401 without a token. | |
| TC-07-13 | UC-07 | API | Ext 7a: the judge asks for a change. The clerk reschedules the SCHEDULED hearing again. | Allowed. New slot checked for availability. History holds every earlier date in order. | |
| TC-07-14 | UC-07 | API | Ext 8a: force a failure while the hearing or its history entry is saved. | Rollback: the hearing keeps its old status and date. No history entry. | |
| TC-07-15 | UC-07 | API | Two clerks reschedule two different hearings of the same judge into the same slot at the same time. | One 200 and one 409. No 500. | |
| TC-07-16 | UC-07 | API | Reschedule the same hearing three times, then read the case history. | Three HEARING_RESCHEDULED entries in time order. The earlier dates stay retrievable (traceability requirement). | |

## UC-08 Generate Cause List

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-08-01 | UC-08 | API | Main 1-6: POST /api/cause-lists {date} as CLERK for a date with several SCHEDULED hearings. | 201 with an unpublished preview, a list_number, and one entry per hearing ordered by scheduled time with sequence_number 1..n. | |
| TC-08-02 | UC-08 | API | Create hearings in every status (PENDING, SCHEDULED, ADJOURNED, COMPLETED) and on other dates, then generate the list for one date. | Only SCHEDULED hearings of that date appear. Hearings of all judges are included (complete). | |
| TC-08-03 | UC-08 | API | Ext 3a: generate for a date with no hearings. | 201 with an empty entries list. The UI shows a message. | |
| TC-08-04 | UC-08 | API | Ext 7a: generate for a second date after the first. | A separate list for the second date. The first is untouched. | |
| TC-08-05 | UC-08 | API | Main 8: POST /api/cause-lists/{id}/publish, then GET /api/cause-lists?date= as CLERK, JUDGE, LAWYER and LITIGANT. | published is true. Every role can read the published list. | |
| TC-08-06 | UC-08 | API | GET /api/cause-lists?date= for an unpublished list as JUDGE, LAWYER and LITIGANT. | Not returned (empty or 404). CLERK can still see it. | |
| TC-08-07 | UC-08 | API | Create and publish as JUDGE, LAWYER, LITIGANT, ADMIN and with no token. | 403 for those roles, 401 without a token. | |
| TC-08-08 | UC-08 | API | Two hearings at the same time for different judges. | Order is deterministic and stable (time first, then a fixed tie-break such as hearing_number). | |
| TC-08-09 | UC-08 | API | Send a missing date and a malformed date. | 400. | |
| TC-08-10 | UC-08 | API | Ext 4a: force a failure while the entries are saved. | Rollback: no partial list is stored. An error is returned. | |
| TC-08-11 | UC-08 | API | Generate twice for the same date. | BLOCKED by open question OQ-3 (duplicate lists). Expected after the decision: no two lists for one date. | |
| TC-08-12 | UC-08 | API | Publish a list id that does not exist. Publish the same list twice. | 404 for the first. The second call keeps the list published and creates nothing new. (Assumption.) | |
| TC-08-13 | UC-08 | DB | Read list_number values after several generations. | Unique, generated from the number sequence. | |
| TC-08-14 | UC-08 | UI | Main 1-8 and Ext 7a: pick a date, review, publish, then pick another date. | List shown in order. Empty-state message when there are no hearings. Publish makes it visible to other roles. | |

## UC-09 Record Hearing Outcome

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-09-01 | UC-09 | API | Main 1-8: POST /api/hearings/{id}/outcome as the assigned JUDGE for a SCHEDULED hearing, with outcomeType and details. | 201. A hearing_outcome row is stored. The hearing becomes COMPLETED. An OUTCOME_RECORDED history entry is written in the same transaction. | |
| TC-09-02 | UC-09 | API | Record outcomes of type NEXT_DATE_GIVEN, JUDGMENT_RESERVED and DISPOSED on three hearings. | 201 each time. Each is stored with its type. | |
| TC-09-03 | UC-09 | API | Ext 3a: omit outcomeType. | 400. No outcome stored. The hearing stays SCHEDULED. | |
| TC-09-04 | UC-09 | API | Ext 4a: send an unknown outcomeType and details longer than 2000 characters. | 400 each time. Nothing stored. | |
| TC-09-05 | UC-09 | API | Record a second outcome for the same hearing. | 409 (one outcome per hearing). The first outcome is untouched. | |
| TC-09-06 | UC-09 | API | Record an outcome for a PENDING, ADJOURNED and COMPLETED hearing. | 409 each time. | |
| TC-09-07 | UC-09 | API | As a JUDGE who is not assigned to the case. | 403. Nothing stored. | |
| TC-09-08 | UC-09 | API | As CLERK. | Contract says 403. UC-09 says an authorized clerk may also record outcomes. BLOCKED by OQ-2: confirm which one wins. | |
| TC-09-09 | UC-09 | API | As LAWYER, LITIGANT, ADMIN and with no token. | 403 for those roles, 401 without a token. | |
| TC-09-10 | UC-09 | API | Record an outcome for a hearing id that does not exist. | 404. | |
| TC-09-11 | UC-09 | API | Ext 6a: force a failure after the outcome row is saved. | Rollback: no outcome, the hearing stays SCHEDULED, no history entry. | |
| TC-09-12 | UC-09 | API | Try PUT, PATCH and DELETE on an outcome. | Not available (404 or 405). Outcomes cannot be modified or deleted. | |
| TC-09-13 | UC-09 | API | After recording, run UC-10 as the litigant of that case. | The outcome and the history entry are visible in the right chronological place. | |
| TC-09-14 | UC-09 | API | Record a JUDGMENT_RESERVED or DISPOSED outcome, then read the case status. | Case status is unchanged. Status changes only through UC-05. (Assumption, see OQ-4.) | |
| TC-09-15 | UC-09 | UI | Main 1-8 and Ext 5a: open a hearing, enter the outcome, submit, or cancel. | Outcome saved and shown. Cancel records nothing. | |

## UC-10 View Case Progress and History

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-10-01 | UC-10 | API | Main 1-2: GET /api/me/cases as a LITIGANT who is a party in two cases. | Only those two cases, each with caseNumber, parties, caseType, nextHearing and status. | |
| TC-10-02 | UC-10 | API | Main 1-2: GET /api/me/cases as a LAWYER who represents parties in cases. | Only cases where the lawyer currently represents a party. | |
| TC-10-03 | UC-10 | API | Main 3-9: GET /api/cases/{id}/progress as the LITIGANT and as the LAWYER of that case. | 200 with status, hearings (dates and status), outcomes, assigned judge, counsel, and the history in chronological order. | |
| TC-10-04 | UC-10 | API | Ext 2a: call /api/me/cases as a litigant with no cases. | 200 with an empty list. The UI says no accessible cases. | |
| TC-10-05 | UC-10 | API | Ext 4a: as LITIGANT and as LAWYER, request progress for a case where they are not involved. | 403. No case data. | |
| TC-10-06 | UC-10 | API | Ext 5a: request progress for a case id that does not exist. | 404 with an ApiError message. | |
| TC-10-07 | UC-10 | API | Main 9: send POST, PUT, PATCH and DELETE to the progress endpoint. | 405 or 404. Nothing can be changed through this use case. | |
| TC-10-08 | UC-10 | API | A lawyer whose representation has ended (ends_on set) requests that case. | 403 and the case is not listed. | |
| TC-10-09 | UC-10 | API | Request progress as JUDGE (assigned and not assigned), CLERK and ADMIN. | Assigned judge, CLERK and ADMIN get 200. Unassigned judge gets 403. | |
| TC-10-10 | UC-10 | API | Read the progress response as a litigant. | No password hash, contact number, national ID or address of any other user appears. | |
| TC-10-11 | UC-10 | API | Create a case with a registration, an assignment, a hearing, a reschedule, an outcome and a status change, then read the history. | Every event type is present, in time order. No entry changes between reads. | |
| TC-10-12 | UC-10 | API | Call progress and /api/me/cases with no token. | 401. | |
| TC-10-13 | UC-10 | UI | Main 1-9: log in as litigant, open a case, look for edit controls. | All sections are shown. No edit controls anywhere. | |

## UC-11 View Assigned Cases

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-11-01 | UC-11 | API | Main 1-5: GET /api/me/cases as JUDGE. | Only cases where the judge holds the current assignment. Each row has caseNumber, parties, caseType, nextHearing, status. | |
| TC-11-02 | UC-11 | API | Main 1-5: GET /api/me/cases as LAWYER. | Only cases of the lawyer's own clients. | |
| TC-11-03 | UC-11 | API | Main 1-5: GET /api/me/cases as CLERK and as ADMIN. | All cases. | |
| TC-11-04 | UC-11 | API | GET /api/me/cases as LITIGANT. | Only cases where the user is a party. | |
| TC-11-05 | UC-11 | API | Check the nextHearing value for a case with a past hearing, an upcoming SCHEDULED hearing and a PENDING hearing. | The earliest upcoming SCHEDULED hearing. null when there is none. (Assumption.) | |
| TC-11-06 | UC-11 | API | Ext 3a: call as a judge or lawyer with no cases. | 200 with an empty list. The UI shows a message. | |
| TC-11-07 | UC-11 | API | Main 6-7: GET /api/cases/{id} for a case in the list. | 200 with the authorized details. | |
| TC-11-08 | UC-11 | API | Ext 4a: GET /api/cases/{id} for a case outside the caller's scope. | 403. | |
| TC-11-09 | UC-11 | API | Ext 4b: force a repository failure. | 5xx ApiError JSON. No stack trace. | |
| TC-11-10 | UC-11 | API | Reassign the judge of a case (UC-04), then call the endpoint as the old and the new judge. | The old judge no longer sees the case. The new judge sees it. | |
| TC-11-11 | UC-11 | API | Call /api/me/cases with no token. | 401. | |
| TC-11-12 | UC-11 | UI | Main 1-7: open the assigned cases page for each role. | The right list is shown. Selecting a case shows its details. | |

## UC-12 Manage User Accounts and Roles

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| TC-12-01 | UC-12 | API | Main 3: GET /api/users and GET /api/users?role=JUDGE as ADMIN. | 200. The filter returns only that role. No password hashes. | |
| TC-12-02 | UC-12 | API | Main 3-11: POST /api/users for each role (ADMIN, CLERK, JUDGE, LAWYER, LITIGANT) with its profile fields. | 201 each time. user_account and the matching profile row exist. The password is stored as BCrypt. The new user can log in (UC-01). | |
| TC-12-03 | UC-12 | API | Ext 5a: create a lawyer without barNumber, a litigant without nationalId, a judge without judgeNumber, and a user without username. | 400 with the missing fields in details. Nothing stored. | |
| TC-12-04 | UC-12 | API | Ext 5b: send a username over 50 characters and a malformed or oversized nationalId. | 400. Nothing stored. | |
| TC-12-05 | UC-12 | API | Ext 6a: create a user with an existing username, then with an existing barNumber, nationalId or employeeId. | 409 each time. Nothing stored. | |
| TC-12-06 | UC-12 | API | Ext 7a: create a user with an invalid role, and PATCH a role to an invalid value. | 400. No change. | |
| TC-12-07 | UC-12 | API | Main 5: PUT /api/users/{id} to change displayName and contactNo. | 200 with the updated values. | |
| TC-12-08 | UC-12 | API | Main 7: PATCH /api/users/{id}/role to another valid role. | The new role is applied. The profile data follows the contract decision in OQ-5. BLOCKED until OQ-5 is decided. | |
| TC-12-09 | UC-12 | API | Main 3: PATCH /api/users/{id}/deactivate. | is_active becomes false. The user can no longer log in. | |
| TC-12-10 | UC-12 | API | Use a token that was issued before the user was deactivated. | Rejected on the next request (401 or 403). (Requires the JWT filter to check is_active.) | |
| TC-12-11 | UC-12 | API | Deactivate the administrator's own account. | Rejected (409). Prevents locking everyone out. (Assumption.) | |
| TC-12-12 | UC-12 | API | Ext 10a: force a failure while the profile row is saved during creation. | Rollback: no user_account row without its profile. | |
| TC-12-13 | UC-12 | API | Call every users endpoint as CLERK, JUDGE, LAWYER, LITIGANT and with no token. | 403 for those roles, 401 without a token. | |
| TC-12-14 | UC-12 | API | Update, change role or deactivate a user id that does not exist. | 404. | |
| TC-12-15 | UC-12 | API | Read every users response. | password_hash is never returned. | |
| TC-12-16 | UC-12 | UI | Main 1-11 and Ext 9a: create a user, edit them, change role, deactivate, and cancel one operation. | Forms validate. Cancel saves nothing. The list reflects the changes. | |

## Cross-cutting checks

| ID | UC | Type | Steps | Expected | Result |
|---|---|---|---|---|---|
| XC-01 | All | API | Perform each state change in the system (registration, status update, assignment, hearing proposal, approval, reschedule, adjourn, outcome) and read the case history. | One history entry per change, written in the same transaction. A forced failure leaves neither the change nor the entry. | |
| XC-02 | All | API | Look for any way to edit or delete a history entry (endpoint, repository method). | None exists. History is append-only. | |
| XC-03 | All | API | Trigger 400, 401, 403, 404 and 409. | Each response has timestamp, status, error, message and details in the ApiError shape. | |
| XC-04 | All | DB | Start from an empty database and run the Flyway migrations on H2 and on PostgreSQL. | All migrations apply without errors on both. | |
| XC-05 | All | DB | Insert two hearings for the same judge and the same scheduled_at directly in SQL. | The second insert fails on the unique constraint. | |
| XC-06 | All | DB | Start the app with the prod profile. | No demo users and no V30 seed data are loaded. | |
| XC-07 | All | API | Create a hearing at 10:00 and read it back through the API. | scheduled_at is returned as ISO-8601 local time (Asia/Karachi) with no shift. | |
| XC-08 | All | API | Search all responses and application logs for passwords, hashes and stack traces. | None found. | |
| XC-09 | All | UI | Point the frontend at the backend through the .env API URL and use each page once. | Calls succeed with no CORS errors. Failed calls show readable messages. | |
| XC-10 | All | API | End-to-end: register, assign judge and counsel, propose, approve, record outcome, generate and publish the cause list, then view as the litigant. | Every step succeeds. The litigant sees the status, hearings, outcome, judge, counsel and history. | |

## Open questions found while writing this plan

Each question affects at least one test case. Please decide them before Wave 2 code is reviewed.

| ID | Question | Suggested decision |
|---|---|---|
| OQ-1 | UC-06 ext 12a and UC-07 ext 7a say the judge can ask for a change and the clerk then updates the proposed date. The contract has no endpoint and HearingStatusRules does not allow rescheduling a PENDING hearing. | Allow reschedule on PENDING (it stays PENDING and is checked against SlotRules and double-booking). This needs a one-line change in HearingStatusRules and a line in section 5 of ARCHITECTURE.md. |
| OQ-2 | UC-09 says an authorized Court Clerk may also record outcomes. Section 4 of the contract allows only the JUDGE. | Decide once. If the clerk is allowed, add CLERK to the endpoint. Otherwise record the deviation from Deliverable 3 in the report. |
| OQ-3 | POST /api/cause-lists for the same date twice would create two lists. | Either one list per date (regenerate replaces an unpublished preview) or allow several and document it. A unique hearing_date for published lists is the simplest rule. |
| OQ-4 | An outcome of JUDGMENT_RESERVED or DISPOSED may or may not change the case status. | Keep them separate: status changes only through UC-05. |
| OQ-5 | PATCH /api/users/{id}/role: what happens to the old profile row and where do the new role's required fields come from? | The request should carry the new profile fields. The old profile row is removed if it is not referenced. |
| OQ-6 | Hearings for a DISPOSED or CLOSED case are not covered by the contract. | Reject with 409 for DISPOSED and CLOSED. |
| OQ-7 | UC-02 says the clerk enters the case number. The contract generates it on the server. | Keep the contract. The case number is not accepted from the client. Mention this in the report. |
| OQ-8 | Existing PENDING and SCHEDULED hearings keep the old judge_id when the case judge is reassigned (UC-04). | Decide: move those hearings to the new judge (after a double-booking check) or leave them and show a warning. |
| OQ-9 | Validation errors: section 4 says 422/400. | Use 400 everywhere. The cases above assume this. |
| OQ-10 | Deliverable 3 UC-06 main scenario repeats the step 'System records the hearing as scheduled/pending approval' three times (steps 9, 10 and 12). | Fix the wording in the SRS. The API follows the contract: propose gives PENDING, approve gives SCHEDULED. |

## Traceability summary

| UC | Title | Test cases | Blocked |
|---|---|---|---|
| UC-01 | Authenticate User | 14 | 0 |
| UC-02 | Register New Case | 14 | 0 |
| UC-03 | Search / Retrieve Case | 12 | 0 |
| UC-04 | Assign Judge and Lawyer | 13 | 0 |
| UC-05 | Update Case Status | 13 | 0 |
| UC-06 | Schedule Hearing | 20 | 1 |
| UC-07 | Reschedule / Adjourn Hearing | 16 | 0 |
| UC-08 | Generate Cause List | 14 | 1 |
| UC-09 | Record Hearing Outcome | 15 | 1 |
| UC-10 | View Case Progress and History | 13 | 0 |
| UC-11 | View Assigned Cases | 12 | 0 |
| UC-12 | Manage User Accounts and Roles | 16 | 1 |
| XC | Cross-cutting | 10 | 0 |
| | **Total** | **182** | **4** |

Every Extension in Deliverable 3 has at least one row above: 6a, 8a, 8b and 8c (UC-01); 3a, 3b, 5a, 9a and 9b (UC-02); 3a, 5a and 8a (UC-03); 3a, 5a, 7a and 8a (UC-04); 3a, 5a and 6a (UC-05); 3a, 5a, 6a, 8a and 12a (UC-06); 5a, 5b, 7a and 8a (UC-07); 3a, 4a and 7a (UC-08); 3a, 4a, 5a and 6a (UC-09); 2a, 4a and 5a (UC-10); 3a, 4a and 4b (UC-11); 5a, 5b, 6a, 7a, 9a and 10a (UC-12).
