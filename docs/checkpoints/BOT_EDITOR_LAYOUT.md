# Bot editor reference layout

Updated 29 November 2026. Reference: canvas-and-ui.png.

The editor now uses the workspace height, compact build/save/status toolbars, a WhatsApp channel summary, a vertical draggable message palette, dotted canvas, richer message cards and a toggled step inspector. Mobile retains workspace navigation and stacks the inspector. Existing graph connections, channel assignments, saving, activation and reply delivery remain unchanged. No database migration is required. Stats, AI building and sharing are not implemented.

Changes remain local; no commit or push authorized.

Verification: FlowsBrowserCheck passed (create, connect, drag, save/reload, activate/pause, inspector toggle and mobile overflow); TypeScript passed; 16 unit tests passed; lint reported 0 errors and 60 existing warnings. Desktop and mobile screenshots inspected. Production build passed. Tidy up spaces the current graph horizontally without changing connections.


## UI refinement — 29 November 2026

References: send-message.png, icons.png, toolbar.png. Replaced olive with emerald (#047857 with white active icons). Added reference-style message icons and blue/purple/amber step palette, compact Add/Edit description dialog, clickable step validation summary, local Undo/Redo and an illustrated Tidy up button. Removed Build. Message settings use the reference heading/subtitle, warning texts, Write it action, message editor, typing-delay presentation, Next steps and Delete step. Unsupported palette items, personalized values and typing indicators remain explicitly unavailable; no new provider behavior is implied.

Undo/Redo covers text, keywords, settings, connections, node movements and layout during the current editing session, with up to 80 snapshots and grouped typing/dragging. Saving clears history to avoid replaying stale saved revisions. Server validation remains authoritative. No database changes. No commit or push.

Refinement verification: DashboardBrowserCheck passed for emerald selection and navigation; FlowsBrowserCheck passed for description editing, keyword and message undo/redo, validation warnings, Tidy up undo/redo, graph connections and movement, save/reload, activation/pause, and mobile overflow. Production build passed. Frontend unit checks: 16 passed. Lint: 0 errors, 60 pre-existing warnings. Desktop/message-settings/mobile screenshots inspected. No SQL changes. Local frontend remains port 3001.
