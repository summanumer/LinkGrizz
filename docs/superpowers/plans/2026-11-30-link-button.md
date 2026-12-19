# Link button implementation plan

> Execute inline with superpowers:executing-plans. Git commits/pushes need separate approval.

**Goal:** A saved and executable one-link WhatsApp reply with contact/custom footer values.
**Architecture:** Extend typed flow nodes and immutable ReplyAction snapshots; use the existing Java Meta adapter and React Flow editor.
**Stack:** Java25/Spring Boot, PostgreSQL/Flyway, React/TypeScript/Next.
**Spec:** docs/superpowers/specs/2026-11-30-link-button.md.

- [x] Add failing Meta payload test and observe unavailable adapter method.
- [x] Add V10 CHECK extension and synchronize master; extend Node, repository, activation and ReplyAction compatibly.
- [x] Implement Meta CTA URL payload and worker dispatch; integration-test custom footer and limits/missing variables.
- [x] Add reusable LinkButtonSettings, palette/preview/validation and searchable variable insertion. Browser-check saved graph and active locking.
- [x] Update OpenAPI and AUTOMATION_FUNCTIONALITY.md. Verify Java/PostgreSQL, frontend checks/build, review and schema synchronization.
- [x] Back up local new-project DB, restart Java to apply V10, restart frontend and verify health. Record evidence and stop for user review; no commit/push.

Final evidence: docs/checkpoints/LINK_BUTTON.md. No commit or push.
