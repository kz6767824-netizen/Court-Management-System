# e-Judiciary Test Report

Companion to `docs/test-plan.md` (200 cases). Written after the backend was complete: `mvn test` on `main` gives **304 tests, 0 failures, 0 errors** (run by the team on Windows, Java 21, H2).

The report has four parts. **Part A** says which automated test covers each plan case. **Part B** is the manual checklist for everything the automated tests do not cover; the Actual and PASS/FAIL columns are empty on purpose and must be filled by running the app. **Part C** records checks that were run on a real PostgreSQL 16 database. **Part D** lists the screenshots to take for the SDA report.

Nothing in Part B has been run yet. Its rows are marked NOT RUN, so the report does not claim results that were not observed.

## Summary

| Result of the mapping | Cases |
|---|---|
| COVERED | 113 |
| PARTIAL | 56 |
| NOT AUTOMATED | 18 |
| MANUAL (UI) | 13 |
| **Total** | **200** |

- COVERED: an automated test checks the main expectation of the case.
- PARTIAL: an automated test checks part of it (the note says what is missing). Repeat the missing part by hand (Part B).
- NOT AUTOMATED: no test found for it. Run by hand (Part B).
- MANUAL (UI): a browser test by design.

The mapping is by test name and by what the test is known to assert. Where the note says something was not checked, that is a gap, not a pass.

### Per use case

| UC | COVERED | PARTIAL | NOT AUTOMATED | MANUAL (UI) | Total |
|---|---|---|---|---|---|
| TC-01 | 10 | 2 | 0 | 3 | 15 |
| TC-02 | 7 | 5 | 1 | 1 | 14 |
| TC-03 | 6 | 4 | 1 | 1 | 12 |
| TC-04 | 13 | 2 | 0 | 0 | 15 |
| TC-05 | 6 | 4 | 2 | 1 | 13 |
| TC-06 | 15 | 8 | 1 | 1 | 25 |
| TC-07 | 10 | 9 | 0 | 0 | 19 |
| TC-08 | 9 | 3 | 3 | 1 | 16 |
| TC-09 | 7 | 6 | 3 | 1 | 17 |
| TC-10 | 5 | 4 | 3 | 1 | 13 |
| TC-11 | 5 | 4 | 2 | 1 | 12 |
| TC-12 | 15 | 1 | 1 | 1 | 18 |
| XC | 5 | 4 | 1 | 1 | 11 |

### Automated tests on main

| Class | Tests | Class | Tests |
|---|---|---|---|
| AuthApiTest | 21 | HearingStatusRulesTest | 32 |
| UserApiTest | 19 | CaseHistoryServiceTest | 10 |
| CasesApiTest | 14 | CaseHistoryTransactionTest | 3 |
| AssignmentApiTest | 13 | NumberGeneratorTest | 6 |
| HearingsApiTest | 33 | NumberGeneratorConcurrencyTest | 1 |
| CauseListApiTest | 7 | CurrentUserProviderTest | 3 |
| FullFlowIntegrationTest | 4 | JwtServiceTest | 9 |
| LookupApiTest | 3 | SchemaMigrationTest | 10 |
| GlobalExceptionHandlerTest | 10 | DomainRepositoriesTest | 9 |
| SlotRulesTest | 49 | SeedDataTest | 12 |
| CaseStatusRulesTest | 34 | EJudiciaryApplicationTests | 2 |
| **Total** | **304** | | |

## Part A. Traceability: plan case to automated test

Class names are shortened: tests are in `backend/src/test/java/com/ejudiciary/`. `registerAssign...` means `FullFlowIntegrationTest#registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress`.

| ID | Type | Coverage | Automated test(s) and notes |
|---|---|---|---|
| TC-01-01 | API | COVERED | AuthApiTest#validLoginReturnsTokenAndProfile; SeedDataTest#everyDemoAccountCanLogInWithItsOwnRole |
| TC-01-02 | API | COVERED | AuthApiTest#meReturnsTheCurrentUserAndRole |
| TC-01-03 | UI | MANUAL (UI) | - |
| TC-01-04 | API | COVERED | AuthApiTest#missingFieldsAre422 |
| TC-01-05 | UI | MANUAL (UI) | - |
| TC-01-06 | API | COVERED | AuthApiTest#wrongPasswordIs401 |
| TC-01-07 | API | COVERED | AuthApiTest#unknownUserIs401WithTheSameMessage |
| TC-01-08 | API | COVERED | AuthApiTest#wrongRoleForTheAccountIs401; FullFlowIntegrationTest#loginRefusesTheWrongRoleAndTheWrongPassword |
| TC-01-09 | API | COVERED | AuthApiTest#inactiveAccountIs401WithTheSameMessage |
| TC-01-10 | API | PARTIAL | GlobalExceptionHandlerTest#unexpectedErrorIs500AndHidesTheInternalMessage (no test stops the database) |
| TC-01-11 | API | PARTIAL | UserApiTest#listsAllUsersOrByRole_withoutPasswordHash; UserApiTest#createdPasswordIsBcryptedNeverReturned_andTheAccountCanLogIn; GlobalExceptionHandlerTest#databaseConstraintViolationIs409AndLeaksNoSql |
| TC-01-12 | API | COVERED | AuthApiTest#missingTokenIs401InTheApiErrorShape; invalidTokenIs401; expiredTokenIs401; everythingExceptLoginNeedsAToken |
| TC-01-13 | DB | COVERED | SeedDataTest#everyPasswordIsABcryptHashOfThePasswordInTheDocs; also checked on real PostgreSQL (Part C) |
| TC-01-14 | UI | MANUAL (UI) | - |
| TC-01-15 | API | COVERED | AuthApiTest#unknownRoleValueIs400; GlobalExceptionHandlerTest#unreadableJsonIs400 |
| TC-02-01 | API | COVERED | CasesApiTest#clerkRegistersCase_createsNumberHistoryAndCounsel |
| TC-02-02 | API | COVERED | CasesApiTest#clerkRegistersCase_createsNumberHistoryAndCounsel |
| TC-02-03 | API | COVERED | CasesApiTest#clerkRegistersCase_createsNumberHistoryAndCounsel |
| TC-02-04 | API | PARTIAL | CasesApiTest#register_secondCaseGetsNextNumber (counsel is optional there); confirm no representation rows by hand |
| TC-02-05 | API | PARTIAL | CasesApiTest#register_rejectsUnknownLitigantAndDuplicateAndMissingTitle (missing title only) |
| TC-02-06 | API | PARTIAL | CasesApiTest#register_rejectsFutureFilingDate (date only; length limits and unknown caseType not checked) |
| TC-02-07 | API | COVERED | CasesApiTest#register_requiresPlaintiffAndDefendant |
| TC-02-08 | API | PARTIAL | CasesApiTest#register_rejectsUnknownLitigantAndDuplicateAndMissingTitle (unknown litigant; non-litigant user not checked) |
| TC-02-09 | API | COVERED | CasesApiTest#register_rejectsUnknownLitigantAndDuplicateAndMissingTitle; SchemaMigrationTest#sameLitigantCannotJoinACaseTwice |
| TC-02-10 | API | NOT AUTOMATED | - |
| TC-02-11 | API | COVERED | CasesApiTest#register_secondCaseGetsNextNumber; NumberGeneratorConcurrencyTest#concurrentCallsGetDistinctGaplessNumbers; NumberGeneratorTest |
| TC-02-12 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether (rollback proven at history level, not by forcing a failure inside registration) |
| TC-02-13 | API | COVERED | CasesApiTest#register_onlyClerkAndNeedsLogin; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-02-14 | UI | MANUAL (UI) | - |
| TC-03-01 | API | COVERED | CasesApiTest#search_filtersByCaseNumberStatusPartyAndType |
| TC-03-02 | API | COVERED | CasesApiTest#search_filtersByCaseNumberStatusPartyAndType (date range filter not checked) |
| TC-03-03 | API | PARTIAL | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing; FullFlowIntegrationTest#registerAssignSchedule... |
| TC-03-04 | API | NOT AUTOMATED | - |
| TC-03-05 | API | PARTIAL | CasesApiTest#search_filtersByCaseNumberStatusPartyAndType (empty result not asserted separately) |
| TC-03-06 | API | COVERED | CasesApiTest#search_isScopedByRole |
| TC-03-07 | API | COVERED | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing |
| TC-03-08 | API | PARTIAL | CasesApiTest#search_isScopedByRole |
| TC-03-09 | API | COVERED | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing |
| TC-03-10 | API | PARTIAL | AssignmentApiTest#reassign_endsPreviousAndMovesOnlyOpenFutureHearings; AssignmentApiTest#assignedJudgeNowSeesTheCase |
| TC-03-11 | API | COVERED | AuthApiTest#everythingExceptLoginNeedsAToken |
| TC-03-12 | UI | MANUAL (UI) | - |
| TC-04-01 | API | COVERED | AssignmentApiTest#firstJudgeAssignment_createsCurrentAssignmentAndHistory |
| TC-04-02 | API | COVERED | AssignmentApiTest#reassign_endsPreviousAndMovesOnlyOpenFutureHearings |
| TC-04-03 | API | COVERED | AssignmentApiTest#assignCounsel_createsRepresentationAndHistory |
| TC-04-04 | API | COVERED | AssignmentApiTest#assignCounsel_replacesPreviousCounsel |
| TC-04-05 | API | COVERED | AssignmentApiTest#assignJudge_validation |
| TC-04-06 | API | COVERED | AssignmentApiTest#assignCounsel_validation |
| TC-04-07 | API | COVERED | AssignmentApiTest#assignJudge_validation; AssignmentApiTest#assignCounsel_validation |
| TC-04-08 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether |
| TC-04-09 | API | COVERED | AssignmentApiTest#assignJudge_unknownCaseIs404; AssignmentApiTest#assignCounsel_unknownCaseIs404_andAdminOnly |
| TC-04-10 | API | COVERED | AssignmentApiTest#reassign_toTheCurrentJudge_isA409; AssignmentApiTest#assignCounsel_sameLawyerAgainIs409 |
| TC-04-11 | API | COVERED | AssignmentApiTest#assignJudge_adminOnly; AssignmentApiTest#assignCounsel_unknownCaseIs404_andAdminOnly |
| TC-04-12 | API | COVERED | LookupApiTest (3 tests) |
| TC-04-13 | API | COVERED | AssignmentApiTest#reassign_endsPreviousAndMovesOnlyOpenFutureHearings |
| TC-04-14 | API | COVERED | AssignmentApiTest#reassign_failsWith409AndChangesNothing_whenNewJudgeIsBooked |
| TC-04-15 | API | PARTIAL | FullFlowIntegrationTest#reassigningTheJudgeMovesOpenHearings_andJudge2CanThenApproveThem; AssignmentApiTest#assignedJudgeNowSeesTheCase |
| TC-05-01 | API | PARTIAL | CaseStatusRulesTest#allowedFrom_listsExactlyTheLegalTargets (rule only; endpoint not called) |
| TC-05-02 | UNIT | COVERED | CaseStatusRulesTest#allowedFrom_listsExactlyTheLegalTargets; onlyClosedIsTerminal |
| TC-05-03 | API | COVERED | CasesApiTest#clerkChangesStatus_validTransitionWritesHistory_invalidIs409 |
| TC-05-04 | API | PARTIAL | CaseStatusRulesTest#shortcutFromInProgressToDisposedIsLegal and others (all legal pairs); CasesApiTest#clerkChangesStatus_validTransitionWritesHistory_invalidIs409 (one API path) |
| TC-05-05 | API | COVERED | CaseStatusRulesTest#cannotSkipStatusesFromFiled; cannotGoBackwards; sameStatusIsNotATransition; CasesApiTest#clerkChangesStatus_validTransitionWritesHistory_invalidIs409 |
| TC-05-06 | API | PARTIAL | CasesApiTest#status_requiresReasonAndAllowedRole |
| TC-05-07 | API | NOT AUTOMATED | - |
| TC-05-08 | API | COVERED | CasesApiTest#judgeChangesStatusOnlyOnAssignedCase |
| TC-05-09 | API | COVERED | CasesApiTest#judgeChangesStatusOnlyOnAssignedCase |
| TC-05-10 | API | COVERED | CasesApiTest#status_requiresReasonAndAllowedRole; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-05-11 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether |
| TC-05-12 | API | NOT AUTOMATED | - |
| TC-05-13 | UI | MANUAL (UI) | - |
| TC-06-01 | UNIT | COVERED | SlotRulesTest (49 tests) |
| TC-06-02 | API | COVERED | HearingsApiTest#availableSlots_excludeTheJudgesBookedSlots |
| TC-06-03 | API | COVERED | HearingsApiTest#clerkProposesHearing_createsPendingWithNumberHistoryAndDefaultVenue |
| TC-06-04 | API | PARTIAL | HearingsApiTest#pending_aClerkSeesAllPendingHearings; HearingsApiTest#list_clerkSeesEverythingJudgeSeesOwnCasesOnly |
| TC-06-05 | API | COVERED | HearingsApiTest#judgeApproves_pendingBecomesScheduledAndHistoryIsWritten |
| TC-06-06 | API | COVERED | HearingsApiTest#propose_unknownCaseIs404 |
| TC-06-07 | API | COVERED | HearingsApiTest#propose_caseWithoutJudgeIs409 |
| TC-06-08 | API | COVERED | HearingsApiTest#propose_slotRulesReturn422; HearingsApiTest#propose_lastSlotOfTheDayIs1530 |
| TC-06-09 | API | COVERED | HearingsApiTest#propose_sameJudgeSameTimeIs409 |
| TC-06-10 | API | COVERED | HearingsApiTest#propose_differentJudgesCanShareATime; SchemaMigrationTest#differentJudgesMayShareTheSameSlot |
| TC-06-11 | API | PARTIAL | SchemaMigrationTest#judgeCannotHaveTwoHearingsAtTheSameTime (DB guarantees it; no two-thread test) |
| TC-06-12 | API | COVERED | HearingsApiTest#approve_onlyTheCasesJudge |
| TC-06-13 | API | PARTIAL | HearingsApiTest#approve_twiceIs409_andUnknownIs404 (SCHEDULED only; ADJOURNED and COMPLETED covered by HearingStatusRulesTest) |
| TC-06-14 | API | COVERED | HearingsApiTest#approve_twiceIs409_andUnknownIs404 |
| TC-06-15 | API | COVERED | HearingsApiTest#reschedule_pendingHearingStaysPending_D1 |
| TC-06-16 | API | PARTIAL | HearingsApiTest#propose_onDisposedCaseIs409 (DISPOSED only, CLOSED not run) |
| TC-06-17 | API | PARTIAL | HearingsApiTest#approve_onDisposedCaseIs409 (DISPOSED only) |
| TC-06-18 | API | COVERED | HearingsApiTest#approve_pendingHearingInThePastIs409 |
| TC-06-19 | API | COVERED | HearingsApiTest#list_clerkSeesEverythingJudgeSeesOwnCasesOnly; list_filtersByCaseStatusAndDate; list_andGet_accessRules |
| TC-06-20 | API | COVERED | HearingsApiTest#propose_onlyAClerkMayPropose; approve_onlyTheCasesJudge; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-06-21 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether |
| TC-06-22 | API | PARTIAL | HearingsApiTest#availableSlots_rules |
| TC-06-23 | API | NOT AUTOMATED | - |
| TC-06-24 | UI | MANUAL (UI) | - |
| TC-06-25 | API | PARTIAL | FullFlowIntegrationTest#registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress (the scenario that exposed D10); no dedicated test |
| TC-07-01 | UNIT | COVERED | HearingStatusRulesTest (32 tests) |
| TC-07-02 | API | COVERED | HearingsApiTest#reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate |
| TC-07-03 | API | COVERED | HearingsApiTest#adjourn_clearsTheDate_thenRescheduleBringsItBackToScheduled |
| TC-07-04 | API | COVERED | HearingsApiTest#adjourn_clearsTheDate_thenRescheduleBringsItBackToScheduled |
| TC-07-05 | API | PARTIAL | SchemaMigrationTest#adjournedHearingsWithoutADateNeverConflict; HearingsApiTest#adjourn_clearsTheDate_thenRescheduleBringsItBackToScheduled |
| TC-07-06 | API | COVERED | HearingsApiTest#reschedule_rules |
| TC-07-07 | API | COVERED | HearingsApiTest#reschedule_rules |
| TC-07-08 | API | COVERED | HearingsApiTest#reschedule_pendingHearingStaysPending_D1 |
| TC-07-09 | API | COVERED | HearingsApiTest#adjourn_rules |
| TC-07-10 | API | PARTIAL | HearingsApiTest#reschedule_onDisposedCaseIs409_D4 (DISPOSED only) |
| TC-07-11 | API | PARTIAL | HearingsApiTest#adjourn_isStillAllowedOnADisposedCase_D8 (DISPOSED only) |
| TC-07-12 | API | COVERED | HearingsApiTest#reschedule_completedHearingIs409; HearingsApiTest#adjourn_rules |
| TC-07-13 | API | PARTIAL | HearingsApiTest#reschedule_rules; HearingsApiTest#adjourn_rules |
| TC-07-14 | API | PARTIAL | HearingsApiTest#approve_twiceIs409_andUnknownIs404 (approve only; reschedule/adjourn 404 not shown by name) |
| TC-07-15 | API | COVERED | HearingsApiTest#reschedule_rules; adjourn_rules; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-07-16 | API | PARTIAL | HearingsApiTest#reschedule_pendingHearingStaysPending_D1; HearingsApiTest#reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate |
| TC-07-17 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether |
| TC-07-18 | API | PARTIAL | SchemaMigrationTest#judgeCannotHaveTwoHearingsAtTheSameTime (DB level only) |
| TC-07-19 | API | PARTIAL | HearingsApiTest#reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate (one reschedule, not three) |
| TC-08-01 | API | COVERED | CauseListApiTest#generate_listsOnlyScheduledHearingsOfThatDateInTimeOrder |
| TC-08-02 | API | COVERED | CauseListApiTest#generate_listsOnlyScheduledHearingsOfThatDateInTimeOrder |
| TC-08-03 | API | COVERED | CauseListApiTest#generate_emptyDayGivesAnEmptyList |
| TC-08-04 | API | NOT AUTOMATED | - |
| TC-08-05 | API | COVERED | CauseListApiTest#read_clerkSeesUnpublishedOthersSeeOnlyPublished |
| TC-08-06 | API | COVERED | CauseListApiTest#read_clerkSeesUnpublishedOthersSeeOnlyPublished |
| TC-08-07 | API | COVERED | CauseListApiTest#accessRules |
| TC-08-08 | API | PARTIAL | CauseListApiTest#generate_listsOnlyScheduledHearingsOfThatDateInTimeOrder (time order only) |
| TC-08-09 | API | NOT AUTOMATED | - |
| TC-08-10 | API | NOT AUTOMATED | - |
| TC-08-11 | API | COVERED | CauseListApiTest#generate_twiceBeforePublishingKeepsTheSameListAndRefreshesTheEntries; publish_rebuildsTheEntriesSoAnAdjournedHearingDropsOut |
| TC-08-12 | API | COVERED | CauseListApiTest#publish_thenGenerateOrPublishAgainIs409 |
| TC-08-13 | DB | COVERED | Real PostgreSQL 16 run (Part C): duplicate date rejected by uk_cause_list_hearing_date |
| TC-08-14 | API | PARTIAL | CauseListApiTest#publish_thenGenerateOrPublishAgainIs409 (publish twice; unknown id not asserted by name) |
| TC-08-15 | DB | PARTIAL | CauseListApiTest#generate_twiceBeforePublishingKeepsTheSameListAndRefreshesTheEntries (same list number on regeneration) |
| TC-08-16 | UI | MANUAL (UI) | - |
| TC-09-01 | API | COVERED | HearingsApiTest#judgeRecordsOutcome_hearingCompletedHistoryAndProgressShowIt |
| TC-09-02 | API | PARTIAL | HearingsApiTest#outcome_rules; judgeRecordsOutcome_hearingCompletedHistoryAndProgressShowIt (three types not each asserted) |
| TC-09-03 | API | PARTIAL | HearingsApiTest#outcome_rules |
| TC-09-04 | API | PARTIAL | HearingsApiTest#outcome_rules |
| TC-09-05 | API | COVERED | HearingsApiTest#outcome_rules; SchemaMigrationTest#onlyOneOutcomePerHearing |
| TC-09-06 | API | PARTIAL | HearingsApiTest#outcome_rules; HearingStatusRulesTest |
| TC-09-07 | API | PARTIAL | HearingsApiTest#outcome_rules; list_andGet_accessRules |
| TC-09-08 | API | COVERED | HearingsApiTest#clerkMayAlsoRecordAnOutcome_D2 |
| TC-09-09 | API | COVERED | HearingsApiTest#clerkMayAlsoRecordAnOutcome_D2 |
| TC-09-10 | API | COVERED | HearingsApiTest#outcome_stillAllowedWhenTheCaseWasDisposedMeanwhile_D4 |
| TC-09-11 | API | COVERED | HearingsApiTest#outcome_rules; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-09-12 | API | NOT AUTOMATED | - |
| TC-09-13 | API | PARTIAL | CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether |
| TC-09-14 | API | NOT AUTOMATED | - |
| TC-09-15 | API | COVERED | HearingsApiTest#judgeRecordsOutcome_hearingCompletedHistoryAndProgressShowIt; FullFlowIntegrationTest#registerAssign... |
| TC-09-16 | API | NOT AUTOMATED | - |
| TC-09-17 | UI | MANUAL (UI) | - |
| TC-10-01 | API | COVERED | CasesApiTest#myCases_forJudgeLawyerAndLitigant |
| TC-10-02 | API | COVERED | CasesApiTest#myCases_forJudgeLawyerAndLitigant |
| TC-10-03 | API | COVERED | CasesApiTest#progress_showsJudgeAfterAssignment; FullFlowIntegrationTest#registerAssign... |
| TC-10-04 | API | NOT AUTOMATED | - |
| TC-10-05 | API | PARTIAL | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-10-06 | API | NOT AUTOMATED | - |
| TC-10-07 | API | PARTIAL | FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers (no PUT/PATCH/DELETE on progress exists: confirmed by 405 handler test GlobalExceptionHandlerTest#wrongHttpMethodIs405InTheSameShape) |
| TC-10-08 | API | NOT AUTOMATED | - |
| TC-10-09 | API | PARTIAL | CasesApiTest#progress_showsJudgeAfterAssignment; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers |
| TC-10-10 | API | PARTIAL | FullFlowIntegrationTest#registerAssign... (litigant reads progress) |
| TC-10-11 | API | COVERED | FullFlowIntegrationTest#registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress |
| TC-10-12 | API | COVERED | AuthApiTest#everythingExceptLoginNeedsAToken |
| TC-10-13 | UI | MANUAL (UI) | - |
| TC-11-01 | API | COVERED | CasesApiTest#myCases_forJudgeLawyerAndLitigant |
| TC-11-02 | API | COVERED | CasesApiTest#myCases_forJudgeLawyerAndLitigant |
| TC-11-03 | API | PARTIAL | CasesApiTest#search_isScopedByRole (clerk and admin see all) |
| TC-11-04 | API | PARTIAL | CasesApiTest#myCases_forJudgeLawyerAndLitigant (litigant list) |
| TC-11-05 | API | PARTIAL | CaseSummaryResponse.nextHearing is set in CaseService.nextHearing; no dedicated test |
| TC-11-06 | API | NOT AUTOMATED | - |
| TC-11-07 | API | PARTIAL | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing |
| TC-11-08 | API | COVERED | CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing |
| TC-11-09 | API | NOT AUTOMATED | - |
| TC-11-10 | API | COVERED | FullFlowIntegrationTest#reassigningTheJudgeMovesOpenHearings_andJudge2CanThenApproveThem; AssignmentApiTest#assignedJudgeNowSeesTheCase |
| TC-11-11 | API | COVERED | AuthApiTest#everythingExceptLoginNeedsAToken |
| TC-11-12 | UI | MANUAL (UI) | - |
| TC-12-01 | API | COVERED | UserApiTest#listsAllUsersOrByRole_withoutPasswordHash |
| TC-12-02 | API | COVERED | UserApiTest#createsEachRoleWithItsProfile |
| TC-12-03 | API | COVERED | UserApiTest#createValidation_is422_andCreatesNothing |
| TC-12-04 | API | PARTIAL | UserApiTest#createValidation_is422_andCreatesNothing |
| TC-12-05 | API | COVERED | UserApiTest#duplicateUsernameAndDuplicateProfileNumbersAre409 |
| TC-12-06 | API | COVERED | UserApiTest#createValidation_is422_andCreatesNothing; changeRole_missingProfileFieldsIs422_unknownRole422_unknownUser404 |
| TC-12-07 | API | COVERED | UserApiTest#updateChangesOnlyTheSentFields; updateCanResetPassword_blankPasswordIsIgnored; updateValidationAndConflicts |
| TC-12-08 | API | COVERED | UserApiTest#changeRole_keepsOldProfile_createsNewOne_andReusesItOnTheWayBack; changeRole_missingProfileFieldsIs422...; changeRole_duplicateNewProfileNumberIs409 |
| TC-12-09 | API | COVERED | UserApiTest#deactivate_blocksLoginAndTheExistingToken |
| TC-12-10 | API | COVERED | UserApiTest#deactivate_blocksLoginAndTheExistingToken; AuthApiTest#tokenStopsWorkingWhenTheAccountIsDeactivated |
| TC-12-11 | API | COVERED | UserApiTest#deactivate_ownAccountIs409_unknownUserIs404 |
| TC-12-12 | API | NOT AUTOMATED | - |
| TC-12-13 | API | COVERED | UserApiTest#nonAdminsAreForbidden_andAnonymousIsUnauthorized |
| TC-12-14 | API | COVERED | UserApiTest#changeRole_missingProfileFieldsIs422_unknownRole422_unknownUser404; deactivate_ownAccountIs409_unknownUserIs404 |
| TC-12-15 | API | COVERED | UserApiTest#listsAllUsersOrByRole_withoutPasswordHash; createdPasswordIsBcryptedNeverReturned_andTheAccountCanLogIn |
| TC-12-16 | UI | MANUAL (UI) | - |
| TC-12-17 | API | COVERED | UserApiTest#changeRole_409_ownRole_sameRole; changeRole_409_judgeWithCurrentAssignment; changeRole_409_lawyerWithCurrentCounsel; changeRole_409_litigantWhoIsAParty |
| TC-12-18 | API | COVERED | UserApiTest#changeRole_oldTokenStopsWorking; AuthApiTest#tokenStopsWorkingWhenTheRoleChangedAfterIssue; UserApiTest#updateChangesOnlyTheSentFields |
| XC-01 | API | PARTIAL | History asserted in CasesApiTest, AssignmentApiTest, HearingsApiTest and FullFlowIntegrationTest#registerAssign... (every change type is covered by one of them) |
| XC-02 | API | COVERED | CaseHistoryServiceTest#theServiceOffersNoWayToChangeOrRemoveHistory; DomainRepositoriesTest#historyRepositoryOffersNoUpdateOrDeleteApi |
| XC-03 | API | COVERED | GlobalExceptionHandlerTest (10 tests: 401, 403, 404, 409, 422, 400, 405, 500) |
| XC-04 | DB | COVERED | H2: every integration test starts from empty and runs Flyway; SchemaMigrationTest#allContractTablesExist. PostgreSQL 16: V1, V2, V20, V30 applied cleanly (Part C) |
| XC-05 | DB | COVERED | SchemaMigrationTest#judgeCannotHaveTwoHearingsAtTheSameTime; DomainRepositoriesTest#doubleBookingIsDetectedByServiceQueryAndByTheDatabase; PostgreSQL run (Part C) |
| XC-06 | DB | PARTIAL | Checked by reading application-prod.yml: only classpath:db/migration, so no demo seed. Not started with the prod profile against a database |
| XC-07 | API | PARTIAL | SeedDataTest#everyDatedHearingIsAValidSlot; SlotRulesTest#nowIsReadFromTheClockInItsOwnZone (no browser/API time-zone check) |
| XC-08 | API | PARTIAL | Responses checked in UserApiTest and AuthApiTest; logs not scanned |
| XC-09 | UI | MANUAL (UI) | - |
| XC-10 | API | COVERED | FullFlowIntegrationTest#registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress |
| XC-11 | API | NOT AUTOMATED | - |

## Part B. Manual checklist

Before you start: backend on the dev profile (`mvn spring-boot:run` in `backend`), frontend with `npm run dev`. Every demo account uses the password `Password123!` (list in `docs/demo-data.md`): `admin`, `clerk.ayesha`, `judge.malik`, `lawyer.raza`, `lit.ali`. Mark each row PASS or FAIL with date and initials. If a row fails, write the case ID in the bug note.

API rows can be run with the browser (network tab) or any HTTP client with the token from `/api/auth/login`.

### B1. Browser (UI) cases

| ID | Suggested account | What to do (from the plan) | Actual | Result |
|---|---|---|---|---|
| TC-01-03 | any, then each role | Main 1-9: open the app, pick a role, enter credentials, submit. | | NOT RUN |
| TC-01-05 | any, then each role | Ext 6a: leave required fields empty and submit. | | NOT RUN |
| TC-01-14 | any, then each role | Logged in as one role, open a page that belongs to another role by typing its URL. | | NOT RUN |
| TC-02-14 | clerk.ayesha | Main 1-9 and Ext 3a: fill the form step by step, trying to submit with missing fields. | | NOT RUN |
| TC-03-12 | clerk.ayesha, then lit.ali | Main 1-9: search, open a result, try to open a case that is not allowed (direct URL). | | NOT RUN |
| TC-05-13 | clerk.ayesha | Ext 5a: choose a new status, then cancel the confirmation. | | NOT RUN |
| TC-06-24 | clerk.ayesha | Main 1-8 and Ext 8a: select a case, pick a slot, submit, or cancel before submitting. | | NOT RUN |
| TC-08-16 | clerk.ayesha | Main 1-8 and Ext 7a: pick a date, review, publish, then pick another date. | | NOT RUN |
| TC-09-17 | judge.malik | Main 1-8 and Ext 5a: open a hearing, enter the outcome, submit, or cancel. | | NOT RUN |
| TC-10-13 | lit.ali | Main 1-9: log in as litigant, open a case, look for edit controls. | | NOT RUN |
| TC-11-12 | each role | Main 1-7: open the assigned cases page for each role. | | NOT RUN |
| TC-12-16 | admin | Main 1-11 and Ext 9a: create a user, edit them, change role, deactivate, and cancel one operation. | | NOT RUN |
| XC-09 | all five | Point the frontend at the backend through the .env API URL and use each page once. | | NOT RUN |

### B2. API cases with no automated test or only a partial one

| ID | Gap to check by hand | Actual | Result |
|---|---|---|---|
| TC-01-10 | Ext 8c: make the database unavailable (stop it or force a repository failure) and call login. Already automated: GlobalExceptionHandlerTest#unexpectedErrorIs500AndHidesTheInternalMessage (no test stops the database) | | NOT RUN |
| TC-01-11 | Inspect login, /me and error responses. Already automated: UserApiTest#listsAllUsersOrByRole_withoutPasswordHash; UserApiTest#createdPasswordIsBcryptedNeverReturned_andTheAccountCanLogIn; GlobalExceptionHandlerTest#databaseConstraintViolationIs409AndLeaksNoSql | | NOT RUN |
| TC-02-04 | Main 7: register with no lawyer for any party (counsel is optional). Already automated: CasesApiTest#register_secondCaseGetsNextNumber (counsel is optional there); confirm no representation rows by hand | | NOT RUN |
| TC-02-05 | Ext 3a: omit caseType, then title, then filingDate. Already automated: CasesApiTest#register_rejectsUnknownLitigantAndDuplicateAndMissingTitle (missing title only) | | NOT RUN |
| TC-02-06 | Ext 3b: send an invalid filingDate format, a title over 200 characters, a description over 2000 characters, and an unknown caseType. Already automated: CasesApiTest#register_rejectsFutureFilingDate (date only; length limits and unknown caseType not checked) | | NOT RUN |
| TC-02-08 | Ext 5a: send a litigantId that does not exist, and one that belongs to a non-litigant user. Already automated: CasesApiTest#register_rejectsUnknownLitigantAndDuplicateAndMissingTitle (unknown litigant; non-litigant user not checked) | | NOT RUN |
| TC-02-10 | Ext 5a: send a lawyerId that is not a LAWYER account. | | NOT RUN |
| TC-02-12 | Ext 9b: force a failure after the case row is saved (e.g. during the history write). Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether (rollback proven at history level, not by forcing a failure inside registration) | | NOT RUN |
| TC-03-03 | Main 8-9: GET /api/cases/{id} as CLERK and as ADMIN. Already automated: CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing; FullFlowIntegrationTest#registerAssignSchedule... | | NOT RUN |
| TC-03-04 | Ext 3a: send from later than to, and an invalid status value. | | NOT RUN |
| TC-03-05 | Ext 5a: search with a case number that does not exist. Already automated: CasesApiTest#search_filtersByCaseNumberStatusPartyAndType (empty result not asserted separately) | | NOT RUN |
| TC-03-08 | Search by the case number of a case outside the caller's scope (as LITIGANT). Already automated: CasesApiTest#search_isScopedByRole | | NOT RUN |
| TC-03-10 | Judge who held a case earlier (assignment ended_on set) searches and opens that case. Already automated: AssignmentApiTest#reassign_endsPreviousAndMovesOnlyOpenFutureHearings; AssignmentApiTest#assignedJudgeNowSeesTheCase | | NOT RUN |
| TC-04-08 | Ext 8a: force a failure while the new assignment is saved. Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether | | NOT RUN |
| TC-04-15 | After assigning a new judge and new counsel, run UC-11 as the old and new judge and lawyer. Already automated: FullFlowIntegrationTest#reassigningTheJudgeMovesOpenHearings_andJudge2CanThenApproveThem; AssignmentApiTest#assignedJudgeNowSeesTheCase | | NOT RUN |
| TC-05-01 | Main 1-2: GET /api/cases/{id}/allowed-transitions for a FILED case as CLERK. Already automated: CaseStatusRulesTest#allowedFrom_listsExactlyTheLegalTargets (rule only; endpoint not called) | | NOT RUN |
| TC-05-04 | Run each legal transition: FILED to IN_PROGRESS, IN_PROGRESS to JUDGMENT_RESERVED, IN_PROGRESS to DISPOSED, JUDGMENT_RESERVED to DISPOSED, DISPOSED to CLOSED. Already automated: CaseStatusRulesTest#shortcutFromInProgressToDisposedIsLegal and others (all legal pairs); CasesApiTest#clerkChangesStatus_validTransitionWritesHistory_invalidIs409 (one API path) | | NOT RUN |
| TC-05-06 | Ext 4: send a status value that does not exist, and a missing newStatus. Already automated: CasesApiTest#status_requiresReasonAndAllowedRole | | NOT RUN |
| TC-05-07 | Send a reason longer than 500 characters. | | NOT RUN |
| TC-05-11 | Ext 6a: force a failure after the status is changed but before commit. Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether | | NOT RUN |
| TC-05-12 | Update the status of a case id that does not exist. | | NOT RUN |
| TC-06-04 | Main 11: GET /api/hearings/pending as the case's JUDGE. Already automated: HearingsApiTest#pending_aClerkSeesAllPendingHearings; HearingsApiTest#list_clerkSeesEverythingJudgeSeesOwnCasesOnly | | NOT RUN |
| TC-06-11 | Ext 6a (race): send two proposals for the same judge and slot at the same time. Already automated: SchemaMigrationTest#judgeCannotHaveTwoHearingsAtTheSameTime (DB guarantees it; no two-thread test) | | NOT RUN |
| TC-06-13 | Approve a hearing that is already SCHEDULED, ADJOURNED or COMPLETED. Already automated: HearingsApiTest#approve_twiceIs409_andUnknownIs404 (SCHEDULED only; ADJOURNED and COMPLETED covered by HearingStatusRulesTest) | | NOT RUN |
| TC-06-16 | Decision D4: propose a hearing for a DISPOSED case and for a CLOSED case. Already automated: HearingsApiTest#propose_onDisposedCaseIs409 (DISPOSED only, CLOSED not run) | | NOT RUN |
| TC-06-17 | Decision D4: approve a PENDING hearing whose case has become DISPOSED or CLOSED. Already automated: HearingsApiTest#approve_onDisposedCaseIs409 (DISPOSED only) | | NOT RUN |
| TC-06-21 | Force a failure while the history entry is written during proposal and during approval. Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether | | NOT RUN |
| TC-06-22 | Send available-slots with from later than to, and for a case without a judge. Already automated: HearingsApiTest#availableSlots_rules | | NOT RUN |
| TC-06-23 | Send a venue longer than 60 characters. | | NOT RUN |
| TC-06-25 | Decision D10: a hearing at 10:00 is COMPLETED. For the same judge, ask for available slots and propose 10:00 again. Already automated: FullFlowIntegrationTest#registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress (the scenario that exposed D10); no dedicated test | | NOT RUN |
| TC-07-05 | After adjourning a hearing, propose a new hearing for the same judge at the old slot. Already automated: SchemaMigrationTest#adjournedHearingsWithoutADateNeverConflict; HearingsApiTest#adjourn_clearsTheDate_thenRescheduleBringsItBackToScheduled | | NOT RUN |
| TC-07-10 | Decision D4: reschedule a hearing whose case is DISPOSED or CLOSED. Already automated: HearingsApiTest#reschedule_onDisposedCaseIs409_D4 (DISPOSED only) | | NOT RUN |
| TC-07-11 | Adjourn a SCHEDULED hearing whose case is DISPOSED or CLOSED. (Assumption: adjourn stays allowed so a date can still be cancelled.) Already automated: HearingsApiTest#adjourn_isStillAllowedOnADisposedCase_D8 (DISPOSED only) | | NOT RUN |
| TC-07-13 | Send reschedule or adjourn without a reason. Already automated: HearingsApiTest#reschedule_rules; HearingsApiTest#adjourn_rules | | NOT RUN |
| TC-07-14 | Reschedule or adjourn a hearing id that does not exist. Already automated: HearingsApiTest#approve_twiceIs409_andUnknownIs404 (approve only; reschedule/adjourn 404 not shown by name) | | NOT RUN |
| TC-07-16 | Ext 7a: the judge asks for a change. The clerk reschedules the PENDING or SCHEDULED hearing again. Already automated: HearingsApiTest#reschedule_pendingHearingStaysPending_D1; HearingsApiTest#reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate | | NOT RUN |
| TC-07-17 | Ext 8a: force a failure while the hearing or its history entry is saved. Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether | | NOT RUN |
| TC-07-18 | Two clerks reschedule two different hearings of the same judge into the same slot at the same time. Already automated: SchemaMigrationTest#judgeCannotHaveTwoHearingsAtTheSameTime (DB level only) | | NOT RUN |
| TC-07-19 | Reschedule the same hearing three times, then read the case history. Already automated: HearingsApiTest#reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate (one reschedule, not three) | | NOT RUN |
| TC-08-04 | Ext 7a: generate for a second date after the first. | | NOT RUN |
| TC-08-08 | Two hearings at the same time for different judges. Already automated: CauseListApiTest#generate_listsOnlyScheduledHearingsOfThatDateInTimeOrder (time order only) | | NOT RUN |
| TC-08-09 | Send a missing date and a malformed date. | | NOT RUN |
| TC-08-10 | Ext 4a: force a failure while the entries are saved. | | NOT RUN |
| TC-08-14 | Publish a list id that does not exist. Publish the same list twice. Already automated: CauseListApiTest#publish_thenGenerateOrPublishAgainIs409 (publish twice; unknown id not asserted by name) | | NOT RUN |
| TC-08-15 | Read list_number values after several generations. Already automated: CauseListApiTest#generate_twiceBeforePublishingKeepsTheSameListAndRefreshesTheEntries (same list number on regeneration) | | NOT RUN |
| TC-09-02 | Record outcomes of type NEXT_DATE_GIVEN, JUDGMENT_RESERVED and DISPOSED on three hearings. Already automated: HearingsApiTest#outcome_rules; judgeRecordsOutcome_hearingCompletedHistoryAndProgressShowIt (three types not each asserted) | | NOT RUN |
| TC-09-03 | Ext 3a: omit outcomeType. Already automated: HearingsApiTest#outcome_rules | | NOT RUN |
| TC-09-04 | Ext 4a: send an unknown outcomeType and details longer than 2000 characters. Already automated: HearingsApiTest#outcome_rules | | NOT RUN |
| TC-09-06 | Record an outcome for a PENDING, ADJOURNED and COMPLETED hearing. Already automated: HearingsApiTest#outcome_rules; HearingStatusRulesTest | | NOT RUN |
| TC-09-07 | As a JUDGE who is not assigned to the case (CaseAccessService). Already automated: HearingsApiTest#outcome_rules; list_andGet_accessRules | | NOT RUN |
| TC-09-12 | Record an outcome for a hearing id that does not exist. | | NOT RUN |
| TC-09-13 | Ext 6a: force a failure after the outcome row is saved. Already automated: CaseHistoryTransactionTest#theChangeAndItsHistoryRollBackTogether | | NOT RUN |
| TC-09-14 | Try PUT, PATCH and DELETE on an outcome. | | NOT RUN |
| TC-09-16 | Record a JUDGMENT_RESERVED or DISPOSED outcome, then read the case status. | | NOT RUN |
| TC-10-04 | Ext 2a: call /api/me/cases as a litigant with no cases. | | NOT RUN |
| TC-10-05 | Ext 4a: as LITIGANT and as LAWYER, request progress for a case where they are not involved. Already automated: CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers | | NOT RUN |
| TC-10-06 | Ext 5a: request progress for a case id that does not exist. | | NOT RUN |
| TC-10-07 | Main 9: send POST, PUT, PATCH and DELETE to the progress endpoint. Already automated: FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers (no PUT/PATCH/DELETE on progress exists: confirmed by 405 handler test GlobalExceptionHandlerTest#wrongHttpMethodIs405InTheSameShape) | | NOT RUN |
| TC-10-08 | A lawyer whose representation has ended (ends_on set) requests that case. | | NOT RUN |
| TC-10-09 | Request progress as JUDGE (assigned and not assigned), CLERK and ADMIN. Already automated: CasesApiTest#progress_showsJudgeAfterAssignment; FullFlowIntegrationTest#everyEndpointRefusesTheWrongRolesAndAnonymousCallers | | NOT RUN |
| TC-10-10 | Read the progress response as a litigant. Already automated: FullFlowIntegrationTest#registerAssign... (litigant reads progress) | | NOT RUN |
| TC-11-03 | Main 1-5: GET /api/me/cases as CLERK and as ADMIN. Already automated: CasesApiTest#search_isScopedByRole (clerk and admin see all) | | NOT RUN |
| TC-11-04 | GET /api/me/cases as LITIGANT. Already automated: CasesApiTest#myCases_forJudgeLawyerAndLitigant (litigant list) | | NOT RUN |
| TC-11-05 | Check the nextHearing value for a case with a past hearing, an upcoming SCHEDULED hearing and a PENDING hearing. Already automated: CaseSummaryResponse.nextHearing is set in CaseService.nextHearing; no dedicated test | | NOT RUN |
| TC-11-06 | Ext 3a: call as a judge or lawyer with no cases. | | NOT RUN |
| TC-11-07 | Main 6-7: GET /api/cases/{id} for a case in the list. Already automated: CasesApiTest#caseDetail_forbiddenOutsideScope_notFoundWhenMissing | | NOT RUN |
| TC-11-09 | Ext 4b: force a repository failure. | | NOT RUN |
| TC-12-04 | Ext 5b: send a username over 50 characters and a malformed or oversized nationalId. Already automated: UserApiTest#createValidation_is422_andCreatesNothing | | NOT RUN |
| TC-12-12 | Ext 10a: force a failure while the profile row is saved during creation. | | NOT RUN |
| XC-01 | Perform each state change in the system (registration, status update, assignment, hearing proposal, approval, reschedule, adjourn, outcome) and read the case history. Already automated: History asserted in CasesApiTest, AssignmentApiTest, HearingsApiTest and FullFlowIntegrationTest#registerAssign... (every change type is covered by one of them) | | NOT RUN |
| XC-06 | Start the app with the prod profile. Already automated: Checked by reading application-prod.yml: only classpath:db/migration, so no demo seed. Not started with the prod profile against a database | | NOT RUN |
| XC-07 | Create a hearing at 10:00 and read it back through the API. Already automated: SeedDataTest#everyDatedHearingIsAValidSlot; SlotRulesTest#nowIsReadFromTheClockInItsOwnZone (no browser/API time-zone check) | | NOT RUN |
| XC-08 | Search all responses and application logs for passwords, hashes and stack traces. Already automated: Responses checked in UserApiTest and AuthApiTest; logs not scanned | | NOT RUN |
| XC-11 | Decision D11 (known limitation): as a wrong-role user (e.g. LITIGANT) POST /api/cases with an invalid body, then with a valid body. | | NOT RUN |

## Part C. Checks run on real PostgreSQL 16

The tests above run on H2. Production uses PostgreSQL, so the migrations and the key constraints were also run on a PostgreSQL 16 server (temporary local cluster, deleted afterwards).

| Case | What was run | Result |
|---|---|---|
| XC-04 | Empty database, then V1, V2, V20 (`db/migration`) and V30 (`db/dev` demo seed) applied in order. | PASS: every script applied with no error. |
| Seed load | Row counts after V30. | PASS: 18 users, 6 cases, 8 hearings, 2 cause lists (same as SeedDataTest on H2). |
| TC-01-13 | Read `password_hash` of all users. | PASS: 18 of 18 are BCrypt hashes. |
| TC-08-13 | Insert a second `cause_list` row with an existing `hearing_date`. | PASS: rejected, `duplicate key value violates unique constraint "uk_cause_list_hearing_date"`. |
| XC-05 | Insert a second hearing for the same judge and the same `scheduled_at`. | PASS: rejected by the unique constraint `hearing_judge_id_scheduled_at_key`. |
| XC-06 | Read `application-prod.yml`. | PASS: Flyway locations contain only `classpath:db/migration`, so the demo seed is never loaded in production. The application itself was not started with the prod profile. |

Not run: the Spring Boot application against PostgreSQL (the sandbox cannot download Maven dependencies), Docker image build, and the deployed site. Do these once on your laptop or on the hosting service with `docs/deployment.md`.

## Part D. Screenshots to take for the SDA report

1. Terminal showing `mvn test` ending with `Tests run: 304, Failures: 0, Errors: 0` and BUILD SUCCESS.
2. Login page, and the dashboard of each of the five roles.
3. Clerk: register-case form with a field error (TC-02-14), then the success message with the generated case number.
4. Case search results, and the access-denied message when a litigant opens a case that is not theirs (TC-03-12).
5. Admin: assign judge and counsel (UC-04), and the user list with the role change (TC-12-16).
6. Clerk: free-slot picker (TC-06-24), and the pending hearing in the clerk's list.
7. Judge: pending hearings with the approve button, and the same hearing as SCHEDULED after approval.
8. Clerk: cause list for a date before and after publishing (TC-08-16).
9. Judge: record-outcome form and the confirmation (TC-09-17).
10. Litigant: case progress page with status, hearings, outcome, judge, counsel and history, and no edit controls (TC-10-13).
11. A 403 or 409 error shown in the UI, for example booking a judge's slot twice.
12. The PostgreSQL constraint errors from Part C (optional, for the database section).

## Known limitations and assumptions to state in the report

- D11: a wrong-role user who sends an invalid body gets 422 instead of 403. Nothing is stored and nothing leaks.
- Unreadable JSON or an unknown enum value (for example an unknown role at login) returns 400, not 422 (TC-01-15).
- OQ-4 is an assumption: recording JUDGMENT_RESERVED or DISPOSED does not change the case status. Only UC-05 does (TC-09-16).
- TC-05-01 (the `allowed-transitions` endpoint), TC-11-05 (`nextHearing`) and the two-thread race cases (TC-06-11, TC-07-18) are covered only by rules tests or by database constraints.
- Nothing in the browser has been tested by automated tests. The frontend is checked by `npm run build` and by the manual cases above.
