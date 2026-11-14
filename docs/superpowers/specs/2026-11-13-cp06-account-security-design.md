# CP06 simplified account security
User approved simplified implementation on14November2026; supersedes the earlier
advanced proposal. Keep BCrypt cost12 and existing8-character/72UTF-8-byte limits.
Implement password-reset request/confirmation, verification request/confirmation,
current-password change and sign-out-all, with React UI and Java/PostgreSQL APIs.
Reuse verification_tokens and Spring Session tables. Random single-use tokens are
hashed in DB, reset30minutes/verification24hours, and never logged. Local capture
writes ignored local-data/mail/*.eml; no real mail account needed. No SMTP sending,
Argon2, new password rules, email-address change, outbox or rate-limit subsystem.
Keep existing CSRF/Origin checks and transactional session revocation. Existing
unverified users may log in and request verification from Security settings.
No automatic signup email or login requirement added. No commit/push authorized.