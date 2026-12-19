# Automation functionality and media/contact-variable specification

Updated: 29 November 2026. This is the maintained feature reference for the Java project.

## Existing implemented functionality

Automation lists workspace bots with search, channel/number assignments, active status and latest delivery outcome. New bot creation selects WhatsApp and one or more configured numbers. Drafts are saved with optimistic revisions. Activation validates the configured numbers, trigger and connected graph. Pause before editing an active bot.

The editor provides a dotted drag-and-drop canvas, Start / Send message / End cards, movable nodes, single outgoing connections, step inspector, channel selection, bot name and description. Toolbar controls include Save draft, Activate/Pause, Add/Edit description, step checks, Undo/Redo, Tidy up and inspector toggle. Zoom, fit and minimap are available. Undo/Redo is local to the current editing session and resets after saving. Emerald sidebar selection replaces the earlier olive color. Reference-only future step icons are explicitly disabled.

Triggers support keywords (word/phrase, exact or contains) and first incoming message. Manual drafts cannot activate. Inbound triggering is currently text-only; receiving media does not start a bot. The current runtime executes one acyclic connected path; it does not branch, collect answers or call external business APIs. Keyword bots take precedence over first-message bots; the oldest matching active bot answers. One workspace can configure multiple WhatsApp numbers and assign a bot to several numbers.

Signed webhook receipts are persisted before acknowledgement. Java routes by workspace/WABA/phone number, deduplicates provider message IDs and queues an immutable reply snapshot. A scheduled worker sends replies in order, within the incoming 24-hour reply window. Pause/disconnect/revision changes cancel pending work. Provider acceptance is not proof of delivery. Failed/ambiguous sends are not automatically retried; check WhatsApp before a manual resend. One already claimed reply can complete after pause.

## Current requested checkpoint: media, contact fields and variables

Status: implemented locally. Java/PostgreSQL, frontend and browser verification evidence is recorded in `docs/checkpoints/AUTOMATION_MEDIA_VARIABLES.md` and `docs/STATUS.md`.

### Send media

Add a Send media canvas node, titled **Send media**, subtitle **An image, video, audio or file**. Media type choices are Image, Video, Audio and Document. File URL accepts a public HTTPS URL or variable. **Upload** stores an account-owned file; **Gallery** selects an existing workspace upload. **Insert a value** opens a searchable list, grouped into Contact and Custom fields. Captions are optional for image/video/document; audio has no caption. Documents optionally specify a filename. Uploaded selection and URL are mutually exclusive. Changing media type clears an incompatible selected asset. The editor saves media configuration, connections and coordinates through the same flow API.

Local uploads are private filesystem objects with PostgreSQL metadata. At send time Java uploads the selected bytes to the destination number's Meta media endpoint, then sends its returned media ID. No localhost URL is sent to Meta. Re-upload per send avoids stale provider IDs and supports bots assigned to multiple numbers. Gallery metadata and downloads require a workspace session. Gallery uses 50-item cursor pages and Load more files, so older files remain selectable. URL media is fetched by Meta; our server does not fetch arbitrary contact URLs. External URLs must remain publicly reachable by Meta.

Use conservative supported file types and per-kind bounds: images 5 MB; audio/video 16 MB; documents 100 MB. MIME/extension and basic file-signature checks protect local uploads; Meta remains the final codec/format validator. Video must use supported codecs; there is no transcoding in this checkpoint. Gallery stores original filenames safely as metadata, never as filesystem paths. No public upload browsing, provider-token URLs, global galleries or automatic upload deletion.

### Contact variables

Supported built-ins: First name, Last name, Full name, Email, Phone number and Country. Their tokens are `{{contact.first_name}}`, `{{contact.last_name}}`, `{{contact.full_name}}`, `{{contact.email}}`, `{{contact.phone}}`, `{{contact.country}}`. Full name derives from the names, with the existing display name as fallback. Phone is the normalized incoming number. WhatsApp supplies a display name, not verified first/last/email/country: split display names only for initial defaults, preserve manually edited names and leave unknown email/country empty. No inferred country or marketing consent.

Inbound messages create/find a contact within the workspace by normalized phone. A basic Subscribers contact editor allows stored values to be entered and reviewed; this is not the full Inbox/import module. Contacts are shared across the workspace's numbers. Custom definitions belong to the workspace, while each contact owns its own custom values.

Custom tokens use `{{custom.field_id}}`. Variable replacement is a literal, single pass (no scripting, recursive evaluation or SQL). Unknown/invalid tokens block activation. Missing values render empty in message text/captions; a missing/invalid media URL fails that delivery safely. Rendered text/caption/URL lengths are checked before sending. Resolve and snapshot values when inbound work is queued, so later edits do not change a queued reply.

### Settings → Inbox → Contact fields

Show built-ins as locked rows plus searchable custom fields with Name, Field ID, Description, Type and Date added. **Add custom field** opens the reference-style dialog. Name is required; Field ID auto-suggests a lowercase identifier and is editable before creation. Field ID and type are immutable after creation. Description is optional. Types:

| Type | Stored value and validation |
| --- | --- |
| Text | Plain text, bounded length |
| Number | Finite decimal; no currency/locale conversion |
| Date | ISO date `YYYY-MM-DD` |
| Dropdown | One exact value from a nonempty, unique option list |

Owners/admins create definitions; agents edit contact values; viewers can read. Duplicate/reserved field identifiers are rejected. Built-ins cannot be removed/redefined. This checkpoint adds creation/listing, not destructive field deletion or schema changes to existing definitions.

## Database and API ownership

V9 is additive: contact name/country columns, immutable custom-field identifiers/descriptions, tenant-safe custom value references, and private media metadata. Keep V1–V8 unchanged. Regenerate `database/schema.sql`. Java/Flyway applies V9; do not replay the master schema against an existing database.

Java owns `/api/workspace/contact-fields`, `/api/workspace/contacts`, `/api/workspace/variables` and `/api/workspace/media`, plus media-enabled existing flow operations. Session, role, CSRF/Origin and tenant isolation apply. Next.js only renders/proxies. See the implementation plan for tests and exact files. No public API keys are introduced here.

## Verification and manual review

Test typed values, duplicate keys, tenant/role isolation, private upload access, size/type errors, variable expansion, media payloads, legacy text delivery, pause/dedup/uncertainty, and graph persistence. Browser-check contact-field creation, variable search/insertion, all four media types, Upload/Gallery and save/reload. Live delivery requires the operator's configured Meta number/token and an eligible test recipient; automated tests use a fake provider.

## Explicitly later

Questions/answer collection, changing existing custom-field definitions, setting variables inside flows, branching, HTTP/API nodes, AI, templates, full Inbox, typing delays, media transcoding, media deletion/retention controls and public developer API endpoints remain future checkpoints.

## Provider references (reviewed 29 November 2026)

- [Meta media endpoints, limits and expiry](https://developers.facebook.com/documentation/business-messaging/whatsapp/business-phone-numbers/media)
- [Image payloads and captions](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/image-messages)
- [Audio messages](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/audio-messages)
- [Document payloads and filename](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/document-messages)

Meta API: upload `POST /v27.0/{phone-number-id}/media`; send `POST /v27.0/{phone-number-id}/messages` using exactly one `id` or `link`. Never expose the account access token to the browser.

## Link button — implemented 30 November 2026

Add **Link button** from the palette or drag it onto the canvas. Its inspector contains Message, Button text (default Open link), Link URL, and Footer (optional). Message, URL and footer support **Insert a value**, with the existing searchable Contact and Custom fields list. The canvas previews the message, footer and a single link button. Link clicks open the destination in WhatsApp; they do not branch or resume a flow. Connect the next step normally.

Limits after variable resolution: message 1–1,024 characters, button text 1–20, optional footer up to 60, URL up to 2,048. Button text is plain text. Drafts may be incomplete; activation checks required fields, literal URLs and known variables. Missing footer values become empty; missing/invalid URLs or oversized expanded content fail safely before sending. URLs require a public HTTPS domain without credentials/local addresses; navigation fragments and valid HTTPS ports are allowed. The app does not fetch the URL.

Java snapshots personalized values at queue time and sends POST /v27.0/{phone-number-id}/messages with type interactive, interactive.type cta_url, body.text, action.name cta_url and action.parameters.display_text/url. A nonempty footer uses footer.text; an empty footer is omitted. Existing workspace isolation, signed webhook routing, deduplication, ordered delivery, pause cancellation and 24-hour reply window apply. There is no template, header, multiple-button or click-tracking implementation in this step.

V10__automation_link_button.sql extends the existing flow_nodes node-type CHECK; no new tables. Flyway applies it once on Java startup; database/schema.sql is synchronized. Do not manually replay the master SQL. See [review specification](superpowers/specs/2026-11-30-link-button.md), [implementation plan](superpowers/plans/2026-11-30-link-button.md), and [checkpoint](checkpoints/LINK_BUTTON.md).

Provider reference: [Meta interactive CTA URL messages](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/interactive-cta-url-messages), reviewed 30 November 2026.

## Ask a question — 30 November 2026
Add Ask a question from the purple palette icon. Inspector: Waits for a typed answer and saves it. Question to ask supports Insert a value. Expected answer: Any text, Email address, Phone number, Number and Multiple choice. Multiple choice has Option1, Add option/removal, up to10 unique labels of24 characters. WhatsApp displays an interactive list; exact typed labels also work.

Save the answer to a variable defaults answer: lowercase identifier, starting with a letter, letters/numbers/underscores, max50. Later messages use {{flow.answer}} from Insert a value → Flow variables. Only prior collected answers are offered and accepted at activation. Values belong to this customer/channel/run; repeated names overwrite their earlier run value. Also save to a custom field (optional) provides search and compatible fields: Text accepts all, Number requires Number, Dropdown requires Multiple choice with matching options. Date is not supported. Definitions: Settings → Inbox → Contact fields. Saved values: Subscribers. Contact updates happen before continuation rendering, so {{custom.field_id}} is immediately current.

Let the customer skip this option appends Type skip to skip this question. Typing skip stores an empty run variable, preserves the custom field and continues. Reply if the answer is invalid is required, defaults Please enter a valid answer, supports prior values and keeps waiting. An empty/oversized resolved invalid reply fails this run without blocking the webhook queue.

Any text: nonblank, max4096. Email: syntax only. Phone: country code required, normalized7–15 digits, common separators accepted. Number: signed plain decimal, no exponent/locale separators. Choice: exact label or matching list ID/context. Question and invalid reply resolve within1024 characters, including skip hint. Nontext input is invalid except matching list replies. Old quoted/list context cannot answer a newer question.

Execution stops at each question. PostgreSQL bot_runs persists one live run per workspace/channel/customer. Waiting takes precedence over new keyword matching. Meta acceptance arms the wait; an in-flight answer is deferred durably. Valid answers continue through Answered to the next question or End. Restart and duplicate webhooks do not lose or repeat progress. Pause/revision/disconnect/24-hour expiry cancels waits. Each answer opens the next reply window. Failed/uncertain prompts never arm and are not automatically retried; accepted does not mean delivered.

V11 adds bot_runs and nullable bot_deliveries.run_id, tenant-safe FKs/RLS/indexes and ask_question node CHECK support. Master SQL synchronized; normal Java startup migrates once. Never replay the master on an existing database. No branching, HTTP node, timeout actions, templates, answer-history UI or long-term run-retention controls in this checkpoint. Java owns all business execution; Next owns editing/transport only.

See specs in superpowers/specs/2026-11-30-ask-question.md, implementation plan in superpowers/plans/2026-11-30-ask-question.md and checkpoint in checkpoints/ASK_A_QUESTION.md. Meta sends POST /v27.0/{phone-number-id}/messages, interactive/list for choices; reply uses interactive.list_reply.id and matching context. Provider reference: https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/interactive-list-messages


## Ask with buttons — 30 November 2026

Add **Ask with buttons** (purple stacked-buttons icon). Inspector subtitle **Up to 3 reply buttons**. **Prompt** is required and **Footer (optional)** supports small print; both offer searchable **Insert a value** for contact/custom fields and definitely available prior run variables. Prompt resolves within1024 characters, footer60. Button labels are plain text,1–20 characters,1–3 unique labels. **Add button** and remove preserve stable option IDs across renames and reloads.

**Add a picture, video or document on top** adds one optional header. Reuses Upload/Gallery/public HTTPS File URL and Insert a value; audio/caption controls are omitted. Existing upload limits/validation/workspace ownership apply. Java uploads local assets to the destination Meta number, then sends the returned media ID. Hosted URLs must be public; our server does not fetch arbitrary URL values. Header is removable. Files are sent as part of the interactive message, not as a separate earlier message.

The canvas previews header summary, prompt/footer and separate option rows. Each button has its own output handle and destination in **Next steps**. **No match / other** has a separate path. Connect all paths before activation. Graphs may branch and merge but must be acyclic, exactly one Start/End, all nodes reachable and all paths connected to End; max50 reply steps. Move nodes, drag-connect, Undo/Redo, deletion, save/reload and active locking apply. Deleting a node clears every incoming option/default edge. Variable picker/Java activation use the intersection of prior answers across merged paths, avoiding references to answers collected only on a different branch.

By default this step waits after Meta accepts the prompt. A real button tap routes by its opaque reply ID and matching message context, never by the display title. The selected path runs once. A typed label, other text or media takes **No match / other**. Old, forged, wrong-customer/channel, duplicate or already-consumed taps are ignored. This step does not save an answer variable/custom field; use Ask a question for that.

**Carry on without waiting** sends the default path right after this message. Its accepted buttons remain available up to24 hours: a later valid tap takes the option path using the flow variables captured at that prompt and current contact values. This cancels other open prompts and the current live run for this customer/channel, skips its pending continuation, then starts the chosen route. A claimed reply may still finish. A new matched keyword bot, including text-only bots, supersedes earlier prompts. Pause/revision/disconnect/expiry invalidates them. Failed/uncertain prompt sends never open and are not automatically retried. Taps arriving during acceptance stay queued until acceptance is recorded. Each accepted incoming tap opens a fresh reply window for its route.

Typing delay is displayed as disabled Off, consistent with earlier message steps; it is not implemented. No URL-opening buttons here (use Link button), general conditions, HTTP nodes, templates, click analytics or long-term prompt retention cleanup.

Java owns FlowPaths/FlowActivation graph rules, ButtonPrompts durable snapshots and consumption, BotConversations run progression and MetaGraphClient provider JSON. Next owns editor/transport only. V12 adds bot_button_prompts with tenant FKs/RLS and node CHECK value; no changes to existing applied migrations. Master synchronized; Flyway upgrades existing DB once at normal startup. Never replay the master SQL. See [spec](superpowers/specs/2026-11-30-ask-with-buttons.md), [plan](superpowers/plans/2026-11-30-ask-with-buttons.md) and [checkpoint](checkpoints/ASK_WITH_BUTTONS.md).

Meta uses POST /v27.0/{phone-number-id}/messages, type interactive, interactive.type button, optional header/footer and action.buttons[reply.id/title]. Inbound uses interactive.button_reply.id plus context.id. Provider reference: [Meta interactive reply buttons](https://developers.facebook.com/docs/whatsapp/guides/interactive-messages?locale=es_LA), reviewed30November2026.


## Send HTTP request — implemented checkpoint, verification in progress

Use the pink browser/code/outgoing-arrow icon in the canvas palette. Select GET, POST, PUT, PATCH, DELETE, HEAD or OPTIONS. Address and header values support Insert a value. Add/remove headers as needed. GET/HEAD omit the body; other methods offer The contact or Custom JSON. Custom JSON substitutions are escaped JSON string values, not executable code. The contact example explains the single-contact payload, custom fields and prior answers.

Save from the reply supports up to20 paths, such as coupon.code or items[0].id. Save each to a run variable or existing typed custom field. All mappings must resolve to non-null scalars and pass field validation; otherwise no values are saved and Failure is taken. New variables are available only down Success and only at merges reached with those variables on every path. Connect both Success and Failure before activation. HTTP waits for earlier messages, and later steps wait for its durable result.

Success requires a2xx response within10seconds and successful mappings. Optional retry defaults off; when enabled one retry after1second is allowed for transient transport errors or429/502/503/504, with identical request bytes and Idempotency-Key. The receiving system must honor that key to avoid duplicate effects. Interrupted sends become Uncertain and take Failure instead of being replayed automatically. Pausing/revising/disconnecting/superseding a run prevents late results from saving values or sending successors.

Save the new step before its first test. Test it can use current unsaved configuration changes on that existing step, a pretend contact or any subscriber reached through search/pagination. Test calls perform a real external request; they preview mappings and never update that subscriber or run successor steps. Supply test values for earlier flow variables when needed. Recent calls shows test/live, status, timing, attempt outcomes and mapping outcomes without raw request/response bodies or secrets. Only the initiating test user can see the temporary encrypted mapping-value preview, for10minutes. Metadata expires after30days.

Signed requests use a separate workspace whsec_ key. Owners/admins can Show, Copy and replace it; the previous key signs alongside the new key for24hours. A further replacement waits for that grace period. Literal header and URL-query credentials are encrypted in PostgreSQL; normal editor reads preserve masked handles. Reveal protected request values explicitly before renaming protected header names or changing protected query values. Removing other headers preserves their credentials. Signing-key reveal/rotate are owner/admin-only; bot editors may reveal their owned HTTP step configuration.

Receiver verification: read X-WhatsApp-Connect-Id and X-WhatsApp-Connect-Timestamp. Compute HMAC-SHA256 using the exact UTF-8 whsec_ string as key over timestamp + '.' + callId + '.' + the exact raw body bytes. Compare constant-time against each v1=<hex> entry in X-WhatsApp-Connect-Signature. Reject old timestamps (for example outside5minutes) and persist Idempotency-Key/callId to suppress duplicate external actions. GET/HEAD sign an empty body. During rotation either signature may verify. Do not confuse this key with Meta credentials.

The Java transport permits public HTTPS only, pins DNS to the actual connection, verifies TLS hostname, rejects private/metadata addresses and redirects, and caps each request/response at256KiB. No JavaScript evaluation, multipart/files, OAuth credential manager or other new palette steps are added in this checkpoint. Java owns execution/APIs/jobs; React/Next only renders and transports.

V13 adds encrypted HTTP calls and workspace signing-key tables plus HTTP node support and segmented message delivery uniqueness. The maintained master schema is reference-only; apply V13 through normal Java/Flyway startup after backup. V1–V12 remain unchanged. See superpowers/specs/2026-11-30-send-http-request-design.md and superpowers/plans/2026-11-30-send-http-request.md. Final verification evidence belongs in checkpoints/SEND_HTTP_REQUEST.md.
