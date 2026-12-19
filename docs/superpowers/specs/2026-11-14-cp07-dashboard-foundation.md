# CP07 dashboard foundation — approved scope
User explicitly replaced the copied dashboard/old CP07 metrics proposal. Implement
Home, Inbox, Subscribers, Broadcast, Automation and AI Agent side menus. Bottom:
Theme (light/dark), Language and Settings. Default light; preserve an explicit saved
preference. Home only Hello <logged-in user name> and current date; other modules
are clear placeholders. Keep existing CP06 Security settings usable. No charts,
metrics, fake activity, business integrations, auth redesign or SQL structure change.
Java owns authenticated Home DTO and date calculation; React renders/controls UI.
Use the current pinned stable Spring Boot/Java25, feature-oriented packages,
constructor injection, records and a testable Clock, without unused repository layers.
Work from accepted CP06 commit ee77189 on feature/cp07-dashboard-foundation; no
commit, merge or push authorized. Routine design choices delegated by user.