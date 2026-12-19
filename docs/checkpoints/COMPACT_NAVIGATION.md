# Compact navigation rail — 29 November 2026

Reference: D:/whatchimp-migration-screenshoots/automations/dashboard-design.png.
Replaces the264px desktop sidebar with64px black icon rail;44px targets and20px
icons, olive active button (#8e9f47), hover/focus tooltips and aria-current links.
Home, Inbox, Subscribers, Broadcast, Automation and AI Agent retained. Theme,
language and settings stay near the bottom. Logged-in initials/account menu is at
the bottom; menu shows name/email, settings and sign-out. Top header no longer
duplicates the account menu. Mobile uses an80px icon drawer opened from the header;
outside click/Escape closes it, navigation closes it after selecting a destination.

Files: frontend/src/components/layout/sidebar.tsx, protected-shell.tsx, header.tsx.
Existing Tooltip/DropdownMenu primitives reused; explicit tooltip role provided.
No new packages, Java business logic, database structure or migration changes.

Verification: real Chrome with disposable Java/PostgreSQL covers64px width, olive
active color, link labels/tooltips, bottom account placement, Automation route,
theme persistence, language switching, mobile navigation/overflow and sign-out.
TypeScript, lint (0errors/60 inherited warnings),16 frontend unit tests and production
build pass. Screenshots inspected: .cache/compact-rail-home.png, compact-rail-bots.png,
compact-rail-mobile.png. Logs: .cache/compact-rail-browser.log,
.cache/cp07-dashboard-browser.log, compact-rail-typecheck.log, compact-rail-lint.log,
compact-rail-unit.log and compact-rail-build.log. Signup browser selector updated
to use the account menu's new location. No extra runtime/schema tests for this UI edit.

All changes remain on feature/cp07-dashboard-foundation, uncommitted/unpushed.
No branch switch, merge or subagents. Original project tracked files unchanged.
Before this UI task, user confirmed an actual WhatsApp automatic reply arrived.
Ngrok was corrected from port3000 to3001; callback challenge succeeded. Java
backend and ngrok are left running; only frontend was restarted for browser/build
checks. Keep the working HTTPS callback and app subscriptions for further bot tests.
