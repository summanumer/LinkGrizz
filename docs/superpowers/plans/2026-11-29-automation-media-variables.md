# Automation media and contact variables implementation plan

> Execute inline with superpowers:executing-plans. No subagents or Git commits/pushes without separate user authorization.

**Goal:** Working Send media flows, searchable contact variables and typed custom contact fields.
**Architecture:** Extend the existing Java modular application, RLS account scopes and durable worker. Private local media is sent through the existing Meta adapter. Retain React Flow and same-origin transport.
**Tech stack:** Java 25, Spring Boot, JDBC/PostgreSQL/Flyway, React/TypeScript/Next.js.
**Spec:** `docs/AUTOMATION_FUNCTIONALITY.md`.

- [x] Add failing contact-field/contact/media API tests; confirm unavailable endpoints fail.
- [x] V9: add contact attributes, field identifiers, tenant-safe custom values and media metadata; synchronize master SQL.
- [x] Implement contacts package (DTOs, repository, service, controller, errors) and literal ContactVariables resolver. Test types, immutable IDs, RLS and roles.
- [x] Implement media package (bounded private file storage, metadata API, gallery/download and validation). Test upload isolation and malformed media.
- [x] Extend FlowGraph/FlowRepository and MetaClient/MetaGraphClient; retain legacy constructors/messages and pending delivery snapshots.
- [x] Extend BotWorker: upsert inbound contacts, snapshot resolved messages/media, upload local assets then send, retain current outbox semantics. Test every media kind, missing variables and text regressions.
- [x] React: contact fields Settings section, basic Subscribers editor, reusable searchable variable picker and media inspector/gallery/upload. Extend canvas and typed DTOs without breaking drag history.
- [x] Update authenticated OpenAPI, feature document/status and deployment storage notes. Run Java PostgreSQL suites, browser journey, frontend checks/build, schema check and visual review.
- [x] Back up the local new-project database, apply V9 through Java restart, restart UI and verify health. No manual SQL, no original project/database changes. Stop for user review.
