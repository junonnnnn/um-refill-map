# Firestore rules tests

Tests [`firestore.rules`](../../firestore.rules) against the **local Firestore emulator** only.
They use the offline project `demo-um-refill` and never touch the live `um-borrow-buddy` project.

Requirements: Node 20+ and Java 11+.

```powershell
cd tools\firestore-rules-tests
npm install
npm test
```

`npm test` starts the emulator from [`firebase.m2-test.json`](../../firebase.m2-test.json)
(Firestore on port 8085), runs `rules.test.js`, then stops the emulator.

Coverage: verified/unverified/non-UM/signed-out reads; Module 3 report creation
(`IssueReportRepository`), including the optional photo in `maintenance_report_photos`;
Module 4 status/timeline updates (`MaintenanceRepository`), including the optional staff
photo in `maintenance_update_photos`;
Module 6 community confirmations (`report_confirmations`) and station check-ins
(`station_checkins`);
report deletion; and the Module 1 self-promotion guard.
Passing here does not mean the rules are deployed.
