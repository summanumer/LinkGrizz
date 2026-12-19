> Superseded by the user-selected navigation/minimal Home scope. See checkpoints/CP07.md. The options below are historical, not current implementation requirements.

# CP07 — Dashboard and navigation priorities (proposal)

Status: priority selection pending. No CP07 implementation authorized or started.
This inventory comes from the actual copied dashboard page/components/queries.
Every selected part includes its Java backend, PostgreSQL queries and React wiring.

## A — Navigation and usable landing page (recommended first)
- Open a real dashboard landing page after login instead of the migration gate.
- Keep sidebar/header, account/user name, current role, logout and active menu item.
- Make enabled versus pending modules clear; do not imply Settings, Flows, Contacts
  or WhatsApp are fully working simply because their menu links are visible.
- Ensure Security settings is reachable directly. Review menu order/labels to suit
  the user's priorities; the source menu/design does not have to be copied exactly.
- Check mobile drawer open/close, navigation after login/logout, theme and locale.
  Existing auth/sidebar/theme work is retained and tested; it is not rebuilt.
- Pending unread/notification badges must not claim live numbers before those APIs exist.
Acceptance: usable desktop/mobile navigation, no broken/dead actions or hidden auth bypass.

## B — Four summary cards (recommended first)
The current source dashboard contains:
1. Active conversations, with the existing today/yesterday comparison clarified.
2. New contacts today, compared with yesterday.
3. Open deals: total value, deal count and the account's currency.
4. Messages sent today, compared with yesterday.
Implement real account-scoped Java/PostgreSQL aggregates and clear loading/error/retry
states. Define timezone/day boundaries consistently for the displayed comparisons.
A fresh account must show true zeros or an explicit no-data state. Do not seed fake
customer data to make the dashboard look busy. Error responses must not become zeros.
Acceptance: SQL/browser fixtures change the expected totals; another account's data
never affects them. Supported roles only see permitted account information.

## C — Message history chart (optional next)
The existing chart shows incoming versus outgoing message volume over7/30/90days,
with30days initially selected. Incoming means customer messages; agent/bot messages
count as outgoing. Clarify labels: this is message volume, despite some source
components being named ConversationsChart. Aggregate/time-bucket in Java, return
small chart DTOs, and let React display them. Test day boundaries and empty ranges.
Do not download entire message histories into the browser for business calculations.

## D — Sales/pipeline summary (optional)
The existing donut shows deals distributed across pipeline stages, including stage
colors, counts and values. Java calculates the account-scoped summary; the UI displays
it in account currency. No pipelines/deals exist by default. Creation/editing/moving
stages and deals belongs to their own later module, not this dashboard read slice.

## E — Response time and recent activity (lower priority initially)
- Existing response-time widget: weekday averages for first responses, plus weekly
  comparisons. Confirm which replies count and handle unanswered conversations as
  no sample, not zero-minute responses. Original source looks at the last14days.
- Existing recent-activity feed: messages, new contacts, deals, broadcasts and
  automation events;5/10/20/50-row display choices. Bound backend queries, order
  consistently and show an empty state. Links into pending modules remain clear.
These become useful after the underlying messaging/CRM modules generate real data.

## F — Quick actions and menu customization (select desired behavior)
The source quick actions are New contact, New deal, New broadcast and New automation.
Do not present pending actions as usable. Options include hiding them until their
module exists or showing them as unavailable. Settings/Flows shortcuts can be
prioritized visually, but adding a shortcut does not implement those modules.
Any actual creation forms/APIs remain in the corresponding module checkpoint.

## Recommendation and selection
Prioritize A+B: navigation/landing plus the four real summary cards, including
empty/error/loading states and account isolation. Revisit C+D+E when message/contact/
deal modules produce data. F can be decided alongside A. User may instead choose
full source-dashboard parity or a different card/menu arrangement.

Counts can be implemented now because tables exist, but production data will remain
empty until the associated modules are migrated or data is explicitly imported.
Automated checks use disposable fixtures only. CP07 does not migrate WhatsApp
connection/sending, contact CRUD, flow execution, broadcasts or pipeline management.

Technical path: add a focused Java dashboard controller/service/repository, return
bounded aggregated DTOs, adapt frontend/src/lib/dashboard/queries.ts, retain source
components where useful and update OpenAPI. No database structure change expected;
if needed, use a new Flyway migration and update database/schema.sql together.
Stop for review after the chosen scope passes SQL/API/browser/regression checks.