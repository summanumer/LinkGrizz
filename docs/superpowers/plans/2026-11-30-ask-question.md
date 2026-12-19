# Ask a question implementation plan
Execute inline with executing-plans; no commits/pushes. Spec: ../specs/2026-11-30-ask-question.md.
Goal: durable question/answer steps with typed validation and personalized continuation.
Architecture: typed graph + PostgreSQL run state + existing outbox/Meta adapter; React editing only.

- [x] Write QuestionRulesTest; observe missing implementation failure; implement validation and custom-field compatibility.
- [x] V11 bot_runs and delivery association; extend FlowGraph.Question, JSON roundtrip and ordered variable validation. Synchronize master; test fresh/upgrade/master.
- [x] Add BotConversations progression inside worker receipt transactions; arm on accepted question, cancel stale/failed runs; add provider list adapter/payload test.
- [x] Integration tests for prompt, invalid, valid, custom-field save, skip, duplicates, multiple questions, restart, pause/expiry, channel and stale-choice isolation.
- [x] Add QuestionSettings and flow variable picker context; palette/preview/connections/validation. Browser-test options, custom-field selector, save/reload and activation.
- [x] OpenAPI/spec/functionality/status/checkpoint updates; full Java/frontend/browser checks and independent final review.
- [x] Back up local DB before V11, restart app, health/ngrok checks; record evidence and stop for review.

Final evidence: docs/checkpoints/ASK_A_QUESTION.md. No commit or push.
