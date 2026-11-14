# Migration status and resume instructions
Updated:14November2026.

## Git and scope
main and GitHub contain accepted CP03/CP04/CP05 at42459a2.
Current branch feature/cp06-account-security; User accepted CP06 locally and authorized its local commit; push/merge are not authorized.
ALWAYS ask before every future commit/push; routine implementation decisions are delegated.
Original project/omni_connect untouched. User approved simplified CP06, not the earlier
advanced proposal. Design and implementation plan are under docs/superpowers/.

## Current CP06
Implemented Java+React password reset, email verification, change password and
sign-out-all. Keep existing BCrypt/password rules. Only Security settings is enabled.
Email is local file capture only, under local-data/mail; SMTP is not implemented.
No database structure changes; V1 token/session tables reused; snapshot synchronized.

## Verification/resume
Full Java suite passed1 unit+46integration tests. Frontend14unit/type/build passed,
lint0errors/61warnings; six transport Chrome cases passed. Browser recovery gate passed: inspect .cache/cp06-browser-final.log and cp06-recovery-browser.log.
Read docs/checkpoints/CP06.md for exact behavior/manual email steps.
Final browser verification,12-path OpenAPI validation, SQL snapshot and local restart completed.
Do not start CP07, push or merge without user authorization. The current CP06 local commit is authorized.

CP06 is ready for manual review. Backend8081/frontend3001 running. Review /settings?tab=security and /forgot-password; local email instructions in checkpoints/CP06.md. User accepted local behavior and requested a CP06 commit. Next action: choose CP07 priorities; stop before implementation.

Live email remains an explicit TODO in docs/GO_LIVE_EMAIL_TODO.md. CP07 priority options are in docs/CP07_PRIORITIES.md. Current integration is a local CP06 commit only; no GitHub push or main merge requested.
