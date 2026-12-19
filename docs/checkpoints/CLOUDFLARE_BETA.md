# Cloudflare beta preview - 18 December 2026
URL: https://unified-lcd-edges-annie.trycloudflare.com
Tunnel PID 41200; HTTP/2 to http://localhost:3001. Java restarted with WC_BROWSER_ORIGINS containing the exact public URL plus localhost/127.0.0.1:3001. This is process configuration; a normal backend restart must include the public origin again. No wildcard origin or product code change.
Verified local health UP; exact public origin passes CSRF/origin checks and invalid test login returns401. Public HTTPS health200/UP, login200 and CSRF200 through Cloudflare edge104.16.231.132. Both 1.1.1.1 and8.8.8.8 resolve the URL; local default DNS initially returns NXDOMAIN. No system DNS change made.
Keep computer awake, PostgreSQL, frontend, backend and cloudflared running. Quick URL changes on tunnel restart. Meta callback not changed; existing ngrok left running. Mail remains existing local development delivery; public email delivery not configured by this task.
Logs: .cache/cloudflare-beta.log, .cache/cloudflare-beta-backend.log. Current URL also .cache/cloudflare-beta-url.txt. No commits/pushes.
