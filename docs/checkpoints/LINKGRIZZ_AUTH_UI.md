# LinkGrizz auth UI - 21 December 2026

Local UI refresh in D:/whatsapp-connect-ai. Login and signup share a responsive navy/orange layout using assets/linkgrizz-logo.png, served from frontend/public/brand. Removed the authentication-checkpoint notice and Java connection control from login. Updated the workspace mark and page title to LinkGrizz. Added accessible page headings and form alerts, localized brand copy in en/es/ko/pt, and corrected the password minimum copy to eight characters.

Authentication requests, validation, password recovery links, invitation destinations, and account creation behavior are preserved. No Java, SQL, credential, or database changes. No commit, push, or Railway deployment.

Verification: production build and TypeScript passed; targeted ESLint passed; all 20 frontend unit tests and 6 transport browser tests passed. Local production browser QA passed at 1440px, 390px and 320px: no horizontal overflow, logo loaded, obsolete controls absent. Mocked form checks covered signup mismatch and success, login error and re-enabled submission, and invitation signup restrictions/link preservation. No real account created by QA. Desktop and mobile screenshots inspected in .cache/linkgrizz-{login,signup}-{1440,390,320}.png. QA script: .cache/linkgrizz-auth-qa.cjs.

Review locally: http://localhost:3001/login and http://localhost:3001/signup. Java uses port 8081. Keep the existing private local configuration and encryption key unchanged.
