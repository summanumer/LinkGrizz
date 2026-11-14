# TODO — Enable real email before going live

Status: NOT IMPLEMENTED. User confirmed CP06 local email capture works and asked
that real delivery remain a documented deployment TODO. This file is a release
requirement, not a claim that setting SMTP credentials currently enables sending.

## What works now
Password reset and email verification generate local .eml files under
local-data/mail when the local/test profile is active. Nothing is sent to an inbox.
Other profiles refuse mail operations with503 instead of reporting false success.
Deploying the current application unchanged will not enable actual email delivery.
A separate self-hosted email server is not required: the deployed Java application
can send through an authenticated email provider's SMTP service.

## Required implementation/configuration
- [ ] Implement a real RecoveryMail adapter (e.g. SmtpRecoveryMail) using Spring
      JavaMailSender and its mail dependency. Keep the existing local adapter for
      development only; choose the adapter explicitly by configuration/profile.
- [ ] Configure provider SMTP hostname/port, authentication, TLS/STARTTLS and finite
      connection/read/write timeouts. Obtain credentials privately; keep them in
      deployment secrets/environment, never Git or frontend code.
- [ ] Configure the verified sender/from address and provider-required domain DNS
      records (SPF/DKIM and an appropriate DMARC policy).
- [ ] Configure wc.auth.frontend-origin as the real public HTTPS frontend origin,
      so generated reset/verification links point to the deployed application.
      Configure WC_BROWSER_ORIGINS with the exact permitted public origin(s).
- [ ] Serve pages and Java APIs through the same public HTTPS origin. For a TLS
      terminating proxy, set WC_AUTH_SECURE_COOKIES=true and check cookie behavior.
- [ ] Keep local capture disabled outside development/test. Do not expose local-data,
      captured email files or mail credentials through the web server.
- [ ] Map provider failure to an honest safe error. Do not log reset/verification
      tokens, passwords, SMTP credentials or sensitive message bodies. Keep the
      agreed simple direct-delivery design; an email queue is not required here.

## Required live verification
- [ ] Send an authorized test reset email through the chosen provider and verify
      inbox/spam delivery, sender identity and the full public link.
- [ ] Reset password: old password fails, new password works, other sessions expire.
- [ ] Verify email using an actual delivered message; check resend and expiry/replay.
- [ ] Test provider authentication failure/unavailability: UI must not falsely
      report delivery success. Retest CSRF/Origin and anonymous generic responses.
- [ ] Confirm no captured emails, SMTP credentials or tokens are tracked by Git.

Where to resume: auth/RecoveryMail.java, LocalRecoveryMail.java,
AuthConfiguration.java, RecoveryService.java, and docs/checkpoints/CP06.md.
Real SMTP implementation/configuration is separate authorized work; it is not
included in the accepted simplified CP06 implementation or the CP07 dashboard.