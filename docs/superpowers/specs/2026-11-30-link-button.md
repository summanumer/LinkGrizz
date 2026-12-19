# Automation Link button specification

30 November 2026. User reference: `automations/link-button.png`. Implementation target: the Java project at D:/whatsapp-connect-ai.

## User-facing behavior

Add **Link button** to the canvas palette with a button/link icon. Inspector title **Link button**, subtitle **A message with one link button**. Fields: **Message** (required), **Button text** (required, defaults to Open link), **Link URL** (required, HTTPS), **Footer (optional)**. Message, URL and footer each offer the existing searchable **Insert a value** picker, including workspace custom contact fields. Footer placeholder: Small print below the button. URL helper: To send each contact their own link, use Insert a value.

Canvas preview shows the message, optional footer, button label and external-link icon; it does not navigate when clicked. Preview uses literal placeholders until execution. Preserve Then connections, deletion, drag/drop, position, Undo/Redo, saving/reloading and active-bot locking. Drafts may be incomplete. Step warnings identify missing message/button/URL and disconnected graph edges. The existing enabled palette slot replaces the prior disabled Send buttons icon; arbitrary reply buttons remain a later feature.

## Provider behavior and limits

Use `POST /v27.0/{phone-number-id}/messages` with `type: interactive`, `interactive.type: cta_url`, `body.text`, `action.name: cta_url`, `action.parameters.display_text` and `action.parameters.url`. Omit footer when empty; otherwise send `footer.text`. This checkpoint has one URL button and no header, template, phone-call action or click tracking.

Resolved message: 1–1024 characters. Button text: 1–20 characters. Resolved footer: at most60 characters. URL: a public HTTPS domain URL up to2048 characters; no credentials/local addresses. Navigation anchors and valid HTTPS ports are allowed; the application does not fetch the destination. Literal URLs are checked at activation. Variable-based URLs and all expanded lengths are checked when queuing a reply, before any Meta request. Long variable placeholders may be stored in drafts even when the resolved footer must fit60 characters. Missing values become empty; an empty message or URL fails safely. Footer may resolve empty and is then omitted. Button label is plain text.

The existing literal single-pass resolver supports `{{contact.first_name}}`, other built-ins and `{{custom.field_id}}`. Unknown fields block activation. Values are captured in the durable reply snapshot. The existing trigger/channel/workspace authorization,24-hour reply window, queue ordering, deduplication, pause behavior and uncertain-send handling remain authoritative. Clicking the link does not count as a reply, run a branch or resume a waiting bot; subsequent graph steps send in normal order.

## Persistence and compatibility

Node type `send_link_button`; existing node.text stores message body. Optional `linkButton:{buttonText,url,footer}` DTO maps to node config `link_button`. Preserve legacy text/media constructors and durable pending snapshots. The runtime snapshot adds optional buttonText/footer to the existing ReplyAction and routes type cta_url to the Meta adapter.

V10 changes only the flow-node type CHECK constraint. Keep V1–V9 immutable and regenerate database/schema.sql. No new table/column is required; existing definitions and data are retained. Java/Flyway applies V10 once, after a local backup. Do not replay the master SQL manually.

## Review and acceptance

Prove exact Meta JSON, optional-footer omission, lengths and URL rejection, variable resolution, tenant/role isolation, revision checks, graph persistence, activated runtime dispatch and failure-without-send on missing URL/oversized footer. Browser-check the palette, editor texts, custom footer insertion, preview, connections, save/reload, active lock and mobile overflow. Run affected backend suites and full build checks; update the maintained feature document, OpenAPI and STATUS. No real customer messages, commits or pushes during verification.

Provider source reviewed30November2026: [Meta CTA URL messages](https://developers.facebook.com/documentation/business-messaging/whatsapp/messages/interactive-cta-url-messages).
