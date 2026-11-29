# Demo data (dev profile only)

File: `backend/src/main/resources/db/dev/V30__seed_demo_data.sql`. It is loaded only when the backend runs with the
`dev` profile (H2 file database). It is never loaded in tests (except `SeedDataTest`) or in production.

**Password for every account: `Password123!`**
On the login screen pick the role first, then enter the username and password. The role must match the account.

## Accounts

| Role | Username | Name |
|---|---|---|
| ADMIN | `admin` | Imran Siddiqui |
| CLERK | `clerk.ayesha` | Ayesha Rehman |
| CLERK | `clerk.bilal` | Bilal Chaudhry |
| JUDGE | `judge.malik` | Justice Tariq Malik (Court 1) |
| JUDGE | `judge.hussain` | Justice Sana Hussain (Court 2) |
| JUDGE | `judge.qureshi` | Justice Farooq Qureshi (Court 3, family) |
| LAWYER | `lawyer.raza` | Adv. Hamza Raza |
| LAWYER | `lawyer.noor` | Adv. Mariam Noor |
| LAWYER | `lawyer.javed` | Adv. Usman Javed |
| LAWYER | `lawyer.shah` | Adv. Zainab Shah |
| LITIGANT | `lit.ali` | Ali Ahmed |
| LITIGANT | `lit.kamran` | Kamran Khan |
| LITIGANT | `lit.fatima` | Fatima Bashir |
| LITIGANT | `lit.hassan` | Hassan Mirza |
| LITIGANT | `lit.sara` | Sara Iqbal |
| LITIGANT | `lit.omar` | Omar Farooq |
| LITIGANT | `lit.nadia` | Nadia Akhtar |
| LITIGANT | `lit.zain` | Zain Abbas |

All names, ids and phone numbers are made up.

## Cases and what each one is for

| Case | Status | Judge | Parties (counsel) | Use it to demo |
|---|---|---|---|---|
| CASE-2026-0001 Ahmed v. Khan (civil) | FILED | none | Ali Ahmed (Raza) v. Kamran Khan | UC-04: admin assigns a judge. Then UC-06: clerk proposes a hearing |
| CASE-2026-0002 Bashir v. Mirza (family) | IN_PROGRESS | Qureshi | Fatima Bashir (Noor) v. Hassan Mirza (Javed) | Case history, one completed hearing, one scheduled hearing (7 Dec 10:00) |
| CASE-2026-0003 Iqbal Traders v. Farooq Supplies (commercial) | IN_PROGRESS | Hussain | Sara Iqbal (Shah) v. Omar Farooq | UC-06: **PENDING hearing (8 Dec 11:00) waiting for judge Hussain to approve** |
| CASE-2026-0004 Akhtar v. Abbas (civil) | JUDGMENT_RESERVED | Malik | Nadia Akhtar (Raza) v. Zain Abbas (Noor) | Two completed hearings with outcomes; UC-05 (status to DISPOSED) |
| CASE-2026-0005 Ahmed v. Mirza (civil) | DISPOSED | Hussain | Ali Ahmed (Javed) v. Hassan Mirza | A finished case; UC-05 (status to CLOSED); no new hearings allowed |
| CASE-2026-0006 Farooq v. Khan (commercial) | IN_PROGRESS | Malik | Omar Farooq (Shah) v. Kamran Khan (Javed) | **ADJOURNED hearing (no date)** to reschedule (UC-07), plus a scheduled hearing on 7 Dec 10:30 |

Useful combinations:
- `lit.ali` sees two cases (0001 and 0005). `lit.kamran` sees 0001 and 0006. `lawyer.javed` represents in 0002, 0005 and 0006.
- Cause list demo (UC-08): generate the list for **2026-12-07** as a clerk. It will hold two hearings, 10:00 (Qureshi) and 10:30 (Malik).
  Published lists already exist for 2026-11-23 and 2026-11-24.
- Double-booking demo (UC-06): try to propose a hearing for judge Malik on 2026-12-07 at 10:30, which is taken.
- Access scoping demo: `judge.hussain` must not be able to open CASE-2026-0004 (it belongs to judge Malik).
- Numbers: the next new case is `CASE-2026-0007`, the next hearing `HRG-2026-0009`, the next cause list `CL-2026-0003` (while the system year is 2026).

## Reset the dev database

Stop the backend, delete the folder `backend/data/`, start the backend again. Do this after pulling a new migration whose
number is lower than 30 (for example `V20`), because Flyway will otherwise refuse the out-of-order migration.

## Notes for developers

- The seed uses no fixed ids. Rows find each other by username, case number or hearing number, so the identity counters stay correct for rows created later.
- `number_sequence` is pre-set so new numbers continue after the seeded ones.
- `SeedDataTest` loads this file on H2 and checks the structure, the slot rules, the status-versus-history consistency and that all 18 accounts can log in.
- Dates are fixed (Nov and Dec 2026), so "future" hearings become past hearings after December 2026.
