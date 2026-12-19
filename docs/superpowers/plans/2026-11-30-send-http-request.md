# Send HTTP request implementation plan
> For agentic workers: use superpowers:subagent-driven-development and test-driven-development. User approved implementation; continue without another plan approval. No commit/push.
Goal: approved reference-style durable HTTP automation step.
Architecture: typed HTTP config, safe transport, encrypted config/signing/snapshots, durable HTTP queue and existing conversation barriers, React inspector/canvas.
Tech: Java25/Spring Boot/PostgreSQL, React19/Next16.4.6. New HTTP transport dependency only if needed for safe DNS pinning.
Spec: ../specs/2026-11-30-send-http-request-design.md
Global: D:/whatsapp-connect-ai only; V1–V12 immutable; no original DB/project writes; sequential heavyweight checks; exact CSRF/origin/role checks; 10s timeout, 256KiB cap; no live business endpoint test.
Review focus: credential handles cannot cross node/workspace; one branch mappings unavailable on failure/merge; late/cancelled results cannot save fields; interrupted side effects never auto-replay; subscriber picker reaches beyond100.

## Contracts
HttpConfig record in flows/http: method,url,List<Header(name,value)>,bodyType(contact|custom),body,retry,List<Mapping(path,target(variable|custom),name)>,successNodeKey,failureNodeKey.
Node type http_request, property httpRequest. Existing nextNodeKey retained empty for HTTP; FlowPaths handles both explicit edges.
HTTP session API base /api/workspace/flows/{flow}/http: POST /test body {nodeKey,expectedRevision,config,contactId?,variables:{}}, GET /calls?nodeKey=&cursor=, GET /calls/{id}, POST /reveal body {nodeKey,expectedRevision} returns {config}. Workspace signing /api/workspace/http-signing: GET metadata {canManage,hasSecret,previousUntil}, POST /reveal -> {secret}, POST /rotate -> metadata. GET /api/workspace/http-contacts?q=&cursor= -> {contacts:[{id,fullName,phone}],nextCursor}.
Recent call response {calls:[{id,nodeKey,status,method,address,test,attempts,durationMs,httpStatus,error,createdAt,mappings:[{path,target,name}]}],nextCursor}. Status pending|sending|success|failure|uncertain|cancelled. Test create returns call summary; GET call may add preview object visible only initiating actor for10min.

## Tasks
- [x] 1 Transport (isolated files flows/http/HttpConfig,HttpRules,HttpTransport,HttpSigning + unit tests): failing rules test; implement safe public HTTPS/DNS-pinned client, JSON template resolution, bounded scalar extraction, exact signing; run focused units red/green. HttpTransport.execute(Request(method,url,headers,body), Map signingHeaders) returns Response(status,body,durationMs,contentType); no retries inside transport. HttpRules.prepare(config,Map values,Map contact) -> Request; HttpRules.extract(config,byte[]) -> Map mapping name/target to scalar. Exact final signatures communicated before integration.
- [x] 2 Editor (frontend only): failing HTTP browser test first; add types/API helpers, HTTP icon/settings, canvas edges, inspector, validation, variable availability success-only, test/log/signing/contact UI. Read installed Next use-client guide. Run type/unit; preserve all existing UI.
- [x] 3 Durable backend root: failed-first graph/API/runtime tests; V13/master, config vault/signing/service/controller, paginated contacts, schema assertions, worker barrier/claim/execute/result, typed mappings/custom field atomicity, no-store APIs/roles. Run focused Java then PostgreSQL.
- [x] 4 Integration and review: inspect each task, fix contract mismatches, full Java/frontend sequential checks, controlled provider tests and five prior browser journeys plus new HTTP. Independent final review. OpenAPI/feature/checkpoint/status evidence.
- [x] 5 Local apply: verified local backup, normal V13 startup, local frontend build/restart, health/proxy/ngrok, no real test messages; stop for user review.

## Progress ledger
Plan created after design approval. Current branch remains existing feature/cp07-dashboard-foundation to preserve all prior local migration work; do not create a worktree or copy credentials. Runtime integration stays with root; transport and frontend edits have disjoint ownership.
Progress: transport/rules/signing/vault18 focused tests passed, then2 vault review regressions passed. Frontend20 unit tests, TypeScript and targeted lint pass. Initial real PostgreSQL run had3 expected regression failures (ghost node, null branch, deleted contact); fixes landed. Review additionally fixed bare-query protection, stable-header deletion and mapping diagnostics. Full Java suite running. Browser/build and localV13 backup/apply remain. No commits/pushes.

## Completed locally - 7 December 2026
- All six Chrome automation journeys passed (.cache/flows-browser.log, .cache/http-ui-final-browser.log). The existing buttons journey now tidies its canvas before saving so overlapping cards cannot intercept its reload click.
- Final production build passed (.cache/http-local-build-final.log), using Java8081. Schema sync and tracked whitespace checks passed after trimming STATUS EOF.
- Normal startup applied V13 once. Read-only verification: Flyway13, identity5/public49 tables including history, existing channel1 preserved. Next migration V14; V1-V13 immutable.
- Java8081, frontend3001/api/health and public https://unleash-patriarch-voicing.ngrok-free.dev/api/health report UP; /login HTTP200. Existing ngrok tunnel targets http://localhost:3001. Logs .cache/http-local-backend.log and .cache/http-local-frontend.log.
- Ready for local review at http://localhost:3001. No commit, push, merge, original-project/database changes or real customer messages.
