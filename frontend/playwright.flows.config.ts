import { defineConfig } from "@playwright/test";
const java=process.env.FLOWS_TEST_JAVA_ORIGIN;
if(!java||!/^http:\/\/127\.0\.0\.1:\d+$/.test(java)||java.endsWith(":8081"))throw new Error("Run through FlowsBrowserCheck with a disposable database.");
export default defineConfig({testDir:"./tests/flows",workers:1,fullyParallel:false,timeout:90_000,expect:{timeout:20_000},outputDir:"../.cache/flows-browser-results",reporter:[["list"]],
  use:{baseURL:"http://127.0.0.1:3016",channel:"chrome",headless:true,screenshot:"only-on-failure"},
  webServer:{command:process.env.FLOWS_TEST_PRODUCTION==="1"?"node node_modules/next/dist/bin/next start --hostname 127.0.0.1 --port 3016":`node node_modules/next/dist/bin/next dev ${process.env.FLOWS_TEST_WEBPACK==="1"?"--webpack":""} --hostname 127.0.0.1 --port 3016`,url:"http://127.0.0.1:3016/signup",reuseExistingServer:false,timeout:120_000,env:{JAVA_BACKEND_ORIGIN:java,NEXT_TELEMETRY_DISABLED:"1"}},
});
