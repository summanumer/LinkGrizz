import { defineConfig } from "@playwright/test";
const java = process.env.DASHBOARD_TEST_JAVA_ORIGIN;
if (
  !java ||
  !/^http:\/\/127\.0\.0\.1:\d+$/.test(java) ||
  java.endsWith(":8081")
)
  throw new Error(
    "Run the signup browser gate through the Java disposable-database harness.",
  );
export default defineConfig({
  testDir: "./tests/dashboard",
  workers: 1,
  fullyParallel: false,
  timeout: 60_000,
  expect: { timeout: 20_000 },
  outputDir: "../.cache/cp07-dashboard-browser-results",
  reporter: [["list"]],
  use: {
    baseURL: "http://127.0.0.1:3014",
    channel: "chrome",
    headless: true,
    screenshot: "only-on-failure",
  },
  webServer: {
    command:
      "node node_modules/next/dist/bin/next dev --hostname 127.0.0.1 --port 3014",
    url: "http://127.0.0.1:3014/signup",
    reuseExistingServer: false,
    timeout: 120_000,
    env: { JAVA_BACKEND_ORIGIN: java, NEXT_TELEMETRY_DISABLED: "1" },
  },
});
